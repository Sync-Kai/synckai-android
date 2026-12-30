package app.synckai.android.service

import app.synckai.android.data.parseYear
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.data.toCustomLists
import app.synckai.android.data.parseOwnLists
import app.synckai.android.core.list.listsFor
import app.synckai.android.core.list.AnimeList
import app.synckai.android.core.list.OwnEntry
import app.synckai.android.core.list.fits
import kotlinx.coroutines.sync.withLock
import app.synckai.android.data.parseByMal
import app.synckai.android.core.list.on10
import app.synckai.android.core.list.ListCopy
import app.synckai.android.core.list.ListSide
import app.synckai.android.data.CopyResult
import app.synckai.android.core.list.toCopy
import app.synckai.android.core.list.ListDiff
import app.synckai.android.core.list.Comparison
import app.synckai.android.core.list.compareLists
import app.synckai.android.data.parseCompared
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.encode
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.ListUpdate
import app.synckai.android.core.sync.onMal
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.ListOptions
import app.synckai.android.data.MalList
import app.synckai.android.data.Reading
import app.synckai.android.data.Viewer
import app.synckai.android.data.malScoreForm
import app.synckai.android.data.parseListMedia
import app.synckai.android.data.parseOwn
import app.synckai.android.data.parseRemoved
import app.synckai.android.data.parseSaved
import app.synckai.android.data.parseViewer
import app.synckai.android.data.parseWatching
import app.synckai.android.data.toMalForm
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.JsonObject

/** Ce qui change d'un service à l'autre pour envoyer un épisode. Une série est toujours désignée par son numéro d'AniList. */
interface EpisodeService {
    val name: String
    val account: StateFlow<Account?>
    val writing: Mutex

    /** L'épisode, vu de l'envoi vers ce service. */
    fun view(watched: Watched): Watched
    fun withResult(watched: Watched, sync: ListSync): Watched
    suspend fun read(session: Account, mediaId: Int): Reading

    /** `false` : à réessayer. */
    suspend fun save(session: Account, mediaId: Int, update: ListUpdate.Write): Boolean
}

/** Ce que « Mes séries » lit et change en plus. Partout, `null` ou `false` : échec. */
interface ListService : EpisodeService {
    /** Reconnaît une connexion parmi les autres. */
    fun key(session: Account): Long
    suspend fun viewer(session: Account): Viewer?
    suspend fun watching(session: Account, viewer: Viewer): List<Series>?

    /** `score` : sur 10. */
    suspend fun rate(session: Account, mediaId: Int, score: Double, format: ScoreFormat): Boolean

    /** Le formulaire de la fiche : `update`, et la note et les dates qui diffèrent entre `before` et `after`. */
    suspend fun edit(session: Account, mediaId: Int, update: ListUpdate.Write?, before: OwnEntry, after: OwnEntry, format: ScoreFormat): Boolean

    /** Commentaire de la personne, vide s'il n'y en a pas. */
    suspend fun notes(session: Account, mediaId: Int): String?
    suspend fun comment(session: Account, mediaId: Int, notes: String): Boolean

    /** Une série déjà absente est un succès. */
    suspend fun remove(session: Account, mediaId: Int): Boolean
}

class AniListService(private val session: AniListAccount, private val list: AniListList, private val journal: Journal) : ListService {
    override val name = "AniList"
    override val account = session.account
    override val writing = list.writing
    override fun view(watched: Watched) = watched
    override fun withResult(watched: Watched, sync: ListSync) = watched.copy(sync = sync)
    override fun key(session: Account) = session.expiresAt

    override suspend fun read(session: Account, mediaId: Int): Reading =
        call(session) { list.read(it, mediaId) }?.let(::parseListMedia)?.let(Reading::Found) ?: Reading.Failed

    override suspend fun save(session: Account, mediaId: Int, update: ListUpdate.Write) = call(session) { list.save(it, mediaId, update) } != null
    override suspend fun viewer(session: Account) = call(session, list::viewer)?.let(::parseViewer)
    override suspend fun watching(session: Account, viewer: Viewer) = call(session) { list.watching(it, viewer.id) }?.let(::parseWatching)
    override suspend fun rate(session: Account, mediaId: Int, score: Double, format: ScoreFormat) = call(session) { list.saveScore(it, mediaId, format.encode(score)) }?.let(::parseSaved) != null
    override suspend fun edit(session: Account, mediaId: Int, update: ListUpdate.Write?, before: OwnEntry, after: OwnEntry, format: ScoreFormat): Boolean {
        val score = if (after.score == before.score) null else after.score?.let(format::encode) ?: 0.0
        // Relues : AniList remplace toute la sélection
        val lists = if (after.lists == before.lists) null else after.listsFor(before, (own(session, mediaId)?.entry ?: return false).customLists.toCustomLists())
        return call(session) { list.edit(it, mediaId, update, before, after, score, lists) }?.let(::parseSaved) != null
    }

    override suspend fun notes(session: Account, mediaId: Int) = own(session, mediaId)?.let { it.entry?.notes.orEmpty() }
    override suspend fun comment(session: Account, mediaId: Int, notes: String) = call(session) { list.saveNotes(it, mediaId, notes) }?.let(::parseSaved) != null

    /** Si l'entrée est toujours celle de la comparaison, et si la fiche convient. */
    suspend fun copy(session: Account, mediaId: Int, diff: ListDiff, copy: ListCopy, format: ScoreFormat): CopyResult = writing.withLock {
        val media = (read(session, mediaId) as? Reading.Found ?: return CopyResult.FAILED).media
        val entry = media.mediaListEntry?.let { it.copy(score = format.on10(it.score)) }
        if (entry != diff.aniList || !diff.fits(ListSide.MAL, media.episodes)) return CopyResult.CHANGED
        val saved = call(session) { list.copy(it, mediaId, copy, copy.score?.let(format::encode)) }?.let(::parseSaved)
        if (saved == null) CopyResult.FAILED else CopyResult.DONE
    }

    suspend fun lists(session: Account): List<AnimeList>? {
        val viewer = viewer(session) ?: return null
        return call(session) { list.lists(it, viewer.id) }?.let(::parseOwnLists)
    }

    suspend fun year(session: Account): List<YearEntry>? {
        val viewer = viewer(session) ?: return null
        return call(session) { list.year(it, viewer.id) }?.let(::parseYear)
    }

    suspend fun compared(session: Account, viewer: Viewer) = call(session) { list.compared(it, viewer.id) }?.let(::parseCompared)

    override suspend fun remove(session: Account, mediaId: Int): Boolean {
        val media = own(session, mediaId) ?: return false
        val entry = media.entry ?: return true
        return call(session) { list.remove(it, entry.id) }?.let(::parseRemoved) == true
    }

    private suspend fun own(session: Account, mediaId: Int) = call(session) { list.own(it, mediaId) }?.let(::parseOwn)

    private suspend fun call(now: Account, request: suspend (String) -> ApiReply): JsonObject? {
        val reply = session.open(now)?.let { request(it) } ?: ApiReply.InvalidToken
        if (reply == ApiReply.InvalidToken) {
            journal.log("compte", "AniList ne reconnaît plus la connexion")
            session.reject(now)
        }
        return (reply as? ApiReply.Data)?.data
    }
}

class MalService(override val account: StateFlow<Account?>, private val list: MalList) : ListService {
    override val name = "MyAnimeList"
    override val writing = list.writing
    override fun view(watched: Watched) = watched.onMal()
    override fun withResult(watched: Watched, sync: ListSync) = watched.copy(mal = sync)

    // L'échéance change à chaque renouvellement
    override fun key(session: Account) = session.since
    override suspend fun read(session: Account, mediaId: Int) = list.read(session, mediaId)
    override suspend fun save(session: Account, mediaId: Int, update: ListUpdate.Write) = list.save(session, mediaId, update.toMalForm())

    /** MyAnimeList n'a qu'un format de notes, et sa liste se lit sans numéro de profil. */
    override suspend fun viewer(session: Account) = Viewer(0, ListOptions(ScoreFormat.POINT_10))
    override suspend fun watching(session: Account, viewer: Viewer) = list.watching(session)
    override suspend fun rate(session: Account, mediaId: Int, score: Double, format: ScoreFormat) = list.save(session, mediaId, malScoreForm(score))
    override suspend fun edit(session: Account, mediaId: Int, update: ListUpdate.Write?, before: OwnEntry, after: OwnEntry, format: ScoreFormat) = list.edit(session, mediaId, update, before, after)
    override suspend fun notes(session: Account, mediaId: Int) = list.notes(session, mediaId)
    override suspend fun comment(session: Account, mediaId: Int, notes: String) = list.save(session, mediaId, mapOf("comments" to notes))
    override suspend fun remove(session: Account, mediaId: Int) = list.remove(session, mediaId)
}

/** Les deux listes complètes. Chacune peut être alignée sur l'autre, au choix de la personne. `onWritten` : une entrée a changé. */
class BothLists(private val aniList: AniListService, private val mal: MalList, private val catalog: AniListList, private val onWritten: () -> Unit) : ListsToCompare {
    private var format = ScoreFormat.POINT_10_DECIMAL

    override suspend fun compare(): Comparison? {
        val session = aniList.account.value?.takeIf { it.connected } ?: return null
        val malSession = mal.session ?: return null
        val viewer = aniList.viewer(session) ?: return null
        val listed = aniList.compared(session, viewer) ?: return null
        format = viewer.mediaListOptions.scoreFormat
        return compareLists(listed, mal.all(malSession) ?: return null, format)
    }

    override suspend fun copy(diff: ListDiff, source: ListSide): CopyResult {
        val copy = diff.toCopy(source) ?: return CopyResult.CHANGED
        val result = if (source == ListSide.ANILIST) mal.session?.let { mal.copy(it, diff, copy) } else toAniList(diff, copy)
        if (result == CopyResult.DONE) onWritten()
        return result ?: CopyResult.FAILED
    }

    private suspend fun toAniList(diff: ListDiff, copy: ListCopy): CopyResult? {
        val session = aniList.account.value?.takeIf { it.connected } ?: return null
        // Absente d'AniList : sa fiche se cherche par son numéro MyAnimeList. Sans fiche, il n'y a rien à écrire
        val mediaId = diff.mediaId ?: ((catalog.byMal(listOf(diff.malId)) as? ApiReply.Data)?.let { parseByMal(it.data) } ?: return null).firstOrNull()?.id ?: return CopyResult.CHANGED
        return aniList.copy(session, mediaId, diff, copy, format)
    }
}
