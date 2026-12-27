package app.synckai.android.service

import androidx.datastore.core.DataStore
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.of
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.ListUpdate
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.sync.asksForScore
import app.synckai.android.core.sync.confirmedSince
import app.synckai.android.core.sync.decideListUpdate
import app.synckai.android.core.sync.isSameSeason
import app.synckai.android.core.sync.nextToSend
import app.synckai.android.core.sync.onMal
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.MalList
import app.synckai.android.data.Reading
import app.synckai.android.data.Settings
import app.synckai.android.data.parseListMedia
import app.synckai.android.data.toMalForm
import app.synckai.android.data.verdictOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** Après un échec (pas de réseau, service saturé). */
private const val RETRY_MS = 5 * 60_000L

private data class Sent(val result: SyncResult, val toRate: Boolean = false)

/** Ce qui change d'un service à l'autre pour envoyer un épisode. */
interface ListService {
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

class AniListService(private val session: AniListAccount, private val list: AniListList, private val journal: Journal) : ListService {
    override val name = "AniList"
    override val account = session.account
    override val writing = list.writing
    override fun view(watched: Watched) = watched
    override fun withResult(watched: Watched, sync: ListSync) = watched.copy(sync = sync)

    override suspend fun read(session: Account, mediaId: Int): Reading =
        call(session) { list.read(it, mediaId) }?.let(::parseListMedia)?.let(Reading::Found) ?: Reading.Failed

    override suspend fun save(session: Account, mediaId: Int, update: ListUpdate.Write) = call(session) { list.save(it, mediaId, update) } != null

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
    override suspend fun read(session: Account, mediaId: Int) = list.read(session, mediaId)
    override suspend fun save(session: Account, mediaId: Int, update: ListUpdate.Write) = list.save(session, mediaId, update.toMalForm())
}

/**
 * Envoie les épisodes terminés vers les listes de la personne, un par un, chaque service à son rythme. Ce qui reste à envoyer se déduit de l'historique :
 * rien n'est perdu si l'application s'arrête.
 */
class ListSyncer(
    private val scope: CoroutineScope,
    private val history: DataStore<List<Watched>>,
    private val entries: StateFlow<EntryAnswers?>,
    private val anime: StateFlow<AnimeAnswers?>,
    private val settings: StateFlow<Settings?>,
    private val aniList: ListService,
    private val mal: ListService,
    private val journal: Journal,
    /** Épisode ajouté à une liste. `toRate` : la série est terminée et n'a pas de note. */
    private val onSaved: suspend (service: ListService, session: Account, watched: Watched, entry: EntryChoice, toRate: Boolean) -> Unit,
) {
    private val retries = MutableStateFlow(0)

    fun start() {
        for (service in listOf(aniList, mal)) scope.launch {
            combine(history.data, entries, anime, service.account, retries) { _, _, _, _, _ -> }.collectLatest {
                while (sendAll(service)) delay(RETRY_MS)
            }
        }
    }

    /** La personne demande l'envoi d'un épisode que SyncKai n'envoie pas seul. */
    fun confirm(watched: Watched) {
        scope.launch { history.updateData { all -> all.map { if (it.isSame(watched)) it.copy(confirmedAt = System.currentTimeMillis(), ignored = false) else it } } }
    }

    /** « Ignorer » : plus rien n'est demandé pour cet épisode ni pour les précédents de la saison. */
    fun ignore(watched: Watched) {
        scope.launch { history.updateData { all -> all.map { if (it.isSame(watched) || (it.isSameSeason(watched) && it.at <= watched.at && it.sync == null)) it.copy(ignored = true) else it } } }
    }

    /** « Abandonner » : cet épisode ne partira pas. */
    fun abandon(watched: Watched) {
        scope.launch { history.updateData { all -> all.map { if (it.isSame(watched)) it.copy(ignored = true) else it } } }
    }

    /** Épisodes de ces titres (`animeKey`) vus pendant qu'ils étaient exclus : ils ne partiront pas. */
    suspend fun skip(titles: Set<String>) {
        history.updateData { all -> all.map { if (it.sync == null && it.series != null && animeKey(it.platform, it.series.orEmpty()) in titles) it.copy(ignored = true) else it } }
    }

    fun retry() = retries.update { it + 1 }

    /** `true` s'il faut réessayer plus tard. Un épisode en échec n'empêche pas l'envoi des autres. */
    private suspend fun sendAll(service: ListService): Boolean {
        val failed = HashSet<Long>()
        while (true) {
            val session = service.account.value?.takeIf { it.connected } ?: return false
            val known = entries.value ?: return false
            val animes = anime.value ?: return false
            // `animes` peut avoir un temps de retard sur une fiche qui vient d'être trouvée
            val excluded = settings.value?.excluded?.keys ?: return false
            val shown = history.data.first().filter { it.at !in failed && animes.verdictOf(it.platform, it.series) == AnimeVerdict.ANIME && known.of(it.platform, it.series, it.episode)?.entry?.id !in excluded }
            val (watched, entry) = shown.map(service::view).nextToSend(known, session.since) ?: return failed.isNotEmpty()
            // Un changement ailleurs n'interrompt pas un envoi : son résultat serait perdu
            withContext(NonCancellable) {
                val sent = service.writing.withLock { send(service, session, watched, entry) }
                if (sent == null) {
                    failed.add(watched.at)
                } else {
                    journal.log("liste", "${service.name} · ${watched.platform.label} · ${watched.series}, épisode ${watched.episode.number} : fiche ${entry.id}, épisode ${entry.progress}, ${sent.result}")
                    history.updateData { all -> all.map { if (it.isSame(watched)) service.withResult(it, ListSync(entry.id, sent.result, entry.progress, entry.title)) else it } }
                    if (sent.result == SyncResult.SAVED) onSaved(service, session, watched, entry, sent.toRate)
                }
            }
        }
    }

    /** `null` : à réessayer. */
    private suspend fun send(service: ListService, session: Account, watched: Watched, entry: EntryChoice): Sent? {
        val media = when (val reading = service.read(session, entry.id)) {
            is Reading.Found -> reading.media
            Reading.Absent -> return Sent(SyncResult.NOT_LISTED)
            Reading.Failed -> return null
        }
        val update = when (val decision = decideListUpdate(media.mediaListEntry, entry.progress ?: return null, media.episodes, watched.confirmedSince(session.since))) {
            is ListUpdate.Write -> decision
            ListUpdate.AlreadyThere -> return Sent(SyncResult.ALREADY_THERE)
            ListUpdate.Ask -> return Sent(SyncResult.ASK)
        }
        // Déconnexion pendant la lecture : rien n'est écrit
        if (service.account.value?.connected != true || service.account.value?.since != session.since) return null
        return if (service.save(session, entry.id, update)) Sent(SyncResult.SAVED, update.asksForScore(media.mediaListEntry)) else null
    }

    private fun Watched.isSame(other: Watched) = platform == other.platform && at == other.at
}
