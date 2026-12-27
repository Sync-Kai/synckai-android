package app.synckai.android.service

import androidx.datastore.core.DataStore
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.decide
import app.synckai.android.core.list.isOutdated
import app.synckai.android.core.list.encode
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.ListMedia
import app.synckai.android.data.MalList
import app.synckai.android.data.Viewer
import app.synckai.android.data.malScoreForm
import app.synckai.android.data.parseListMedia
import app.synckai.android.data.parseOwn
import app.synckai.android.data.parseRemoved
import app.synckai.android.data.parseSaved
import app.synckai.android.data.parseViewer
import app.synckai.android.data.parseWatching
import app.synckai.android.data.toMalForm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Une liste plus récente n'est pas relue à l'ouverture de l'écran. */
private const val FRESH_MS = 90_000L

/** Série terminée que la personne n'a pas encore notée. */
@Serializable
data class ToRate(val id: Int, val title: String, val cover: String? = null)

/** Dernière liste lue, affichée sans attendre le réseau. `session` : la connexion à laquelle elle appartient. */
@Serializable
data class SeriesCache(val session: Long = 0, val viewer: Viewer? = null, val series: List<Series> = emptyList(), val at: Long = 0, val toRate: List<ToRate> = emptyList()) {
    /** Rien d'une autre connexion ne reste. */
    fun of(account: Account) = if (session == account.expiresAt) this else SeriesCache(account.expiresAt)
}

/** Résultat d'une action, à dire à la personne. */
data class SeriesNotice(val title: String, val result: Result) {
    enum class Result { SAVED, COMPLETED, PAUSED, DROPPED, RATED, UNCHANGED, NOTED, REMOVED, FAILED, MAL_FAILED }
}

/** Commentaire ouvert dans l'éditeur. `text` : `null` pendant la lecture. */
data class SeriesNotes(val series: Series, val text: String? = null, val failed: Boolean = false)

/** `series` : `null` tant que rien n'a été lu avec ce compte. `busy` : séries dont un changement est en route. */
data class SeriesState(
    val series: List<Series>? = null,
    val format: ScoreFormat = ScoreFormat.POINT_10_DECIMAL,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val busy: Set<Int> = emptySet(),
    val notice: SeriesNotice? = null,
    val toRate: List<ToRate> = emptyList(),
    /** Le format des notes du profil est connu : sans lui, une note serait mal écrite. */
    val canRate: Boolean = false,
    val notes: SeriesNotes? = null,
)

/** « Mes séries » : lit la liste AniList de la personne et y écrit ce qu'elle change elle-même. */
class SeriesList(
    private val scope: CoroutineScope,
    private val store: DataStore<SeriesCache>,
    private val account: AniListAccount,
    private val list: AniListList,
    private val mal: MalList,
    private val journal: Journal,
) {
    private val shown = MutableStateFlow(SeriesState())

    val state = combine(store.data, account.account, shown) { cache, session, now ->
        val mine = session?.connected == true && cache.session == session.expiresAt
        now.copy(
            series = cache.series.takeIf { mine && cache.at > 0 },
            format = cache.viewer?.mediaListOptions?.scoreFormat ?: now.format,
            toRate = if (mine) cache.toRate else emptyList(),
            canRate = mine && cache.viewer != null,
        )
    }.stateIn(scope, SharingStarted.Eagerly, SeriesState())

    init {
        // Déconnexion : la liste de la personne ne reste pas sur le téléphone
        scope.launch { account.account.collect { if (it != null && !it.connected && !it.expired) store.updateData { SeriesCache() } } }
    }

    fun refresh(force: Boolean = false) {
        val session = account.account.value?.takeIf { it.connected } ?: return
        if (shown.value.loading) return
        shown.update { it.copy(loading = true, failed = false) }
        scope.launch {
            val cache = store.data.first().of(session)
            val done = (!force && System.currentTimeMillis() - cache.at in 0 until FRESH_MS) || load(session, cache)
            shown.update { it.copy(loading = false, failed = !done) }
        }
    }

    /** Séries en cours, relues si la dernière lecture a plus de `maxAge` ms ; `null` sans compte ou en cas d'échec. */
    suspend fun current(maxAge: Long): List<Series>? {
        val session = account.account.value?.takeIf { it.connected } ?: return null
        val cache = store.data.first().of(session)
        if (System.currentTimeMillis() - cache.at in 0 until maxAge) return cache.series
        return if (load(session, cache)) store.data.first().of(session).series else null
    }

    /** Un épisode terminé vient de partir : la liste affichée n'est plus à jour. */
    fun expire() {
        scope.launch { store.updateData { if (it.at > 0) it.copy(at = 1) else it } }
    }

    private suspend fun load(session: Account, cache: SeriesCache): Boolean {
        val token = account.open(session)
        if (token == null) {
            reject(session)
            return false
        }
        val viewer = cache.viewer ?: list.viewer(token).dataOr(session)?.let(::parseViewer) ?: return false
        val series = list.watching(token, viewer.id).dataOr(session)?.let(::parseWatching) ?: return false
        if (account.account.value != session) return false
        store.updateData { it.of(session).copy(viewer = viewer, series = series, at = System.currentTimeMillis()) }
        journal.log("liste", "Mes séries : ${series.size} lue(s)")
        return true
    }

    private suspend fun ApiReply.dataOr(session: Account): JsonObject? {
        if (this == ApiReply.InvalidToken) reject(session)
        return (this as? ApiReply.Data)?.data
    }

    fun edit(series: Series, edit: ListEdit) = change(series, onMal = { media -> media.mediaListEntry?.let { edit.decide(it, media.episodes) }?.toMalForm() }) { token, media, entry ->
        if (series.isOutdated(entry)) null else edit.decide(entry, media.episodes)?.let { list.save(token, series.id, it) }
    }

    /** « À noter » : la série vient de se terminer. */
    suspend fun askScore(session: Account, series: ToRate) {
        if (account.account.value == session) store.updateData { cache -> cache.of(session).let { it.copy(toRate = (listOf(series) + it.toRate).distinctBy(ToRate::id)) } }
    }

    fun ignoreScore(series: ToRate) {
        scope.launch { store.updateData { it.copy(toRate = it.toRate - series) } }
    }

    fun rate(series: ToRate, score: Double) = rate(Series(series.id, series.title, series.cover), score)

    /** `score` : sur 10. */
    fun rate(series: Series, score: Double) {
        if (!state.value.canRate) return refresh()
        val raw = state.value.format.encode(score)
        change(series.copy(score = raw), rated = true, onMal = { media -> media.mediaListEntry?.let { malScoreForm(score) } }) { token, _, _ -> list.saveScore(token, series.id, raw) }
    }

    /** Ouvre l'éditeur, puis y met le commentaire d'AniList, sinon celui de MyAnimeList. */
    fun openNotes(series: Series) {
        val session = account.account.value?.takeIf { it.connected } ?: return
        val opened = SeriesNotes(series)
        shown.update { it.copy(notes = opened) }
        scope.launch {
            val token = account.open(session) ?: return@launch reject(session)
            val media = list.own(token, series.id).dataOr(session)?.let(::parseOwn)
            val text = media?.let { it.entry?.notes?.takeIf(String::isNotBlank) ?: mal.notes(series.id).orEmpty() }
            // Fermé ou ouvert sur une autre série entre-temps
            shown.update { if (it.notes == opened) it.copy(notes = opened.copy(text = text, failed = text == null)) else it }
        }
    }

    fun closeNotes() = shown.update { it.copy(notes = null) }

    /** `text` vide : le commentaire est effacé. */
    fun saveNotes(series: Series, text: String) {
        closeNotes()
        val notes = text.replace("\r\n", "\n").trim()
        act(series, onMal = { mal.edit(series.id) { media -> media.mediaListEntry?.let { mapOf("comments" to notes) } } }) { session, token ->
            // Seule une série encore dans la liste est commentée : l'écriture l'y ajouterait
            val media = list.read(token, series.id).dataOr(session)?.let(::parseListMedia)
            if (media?.mediaListEntry == null) null else list.saveNotes(token, series.id, notes).dataOr(session)?.let(::parseSaved)?.let { SeriesNotice.Result.NOTED }
        }
    }

    /** « Retirer de la liste », de chaque compte connecté. */
    fun remove(series: Series) = act(series, onMal = { mal.remove(series.id) }) { session, token ->
        val media = list.own(token, series.id).dataOr(session)?.let(::parseOwn)
        val entry = media?.entry
        val done = media != null && (entry == null || list.remove(token, entry.id).dataOr(session)?.let(::parseRemoved) == true)
        if (done) store.updateData { cache -> cache.copy(series = cache.series.filterNot { it.id == series.id }) }
        if (done) SeriesNotice.Result.REMOVED else null
    }

    /** `send` rend `null` quand il n'y a rien à changer. `onMal` : ce qui est reporté sur MyAnimeList, d'après sa propre entrée ; la série n'y est jamais ajoutée. */
    private fun change(series: Series, rated: Boolean = false, onMal: (ListMedia) -> Map<String, String>?, send: suspend (String, ListMedia, ListEntry) -> ApiReply?) =
        act(series, { mal.edit(series.id, onMal) }) { session, token -> write(session, token, series, rated, send) }

    /** Une action de la personne sur une série. `work` rend `null` en cas d'échec ; `onMal` rend `false` si MyAnimeList n'a pas suivi. */
    private fun act(series: Series, onMal: suspend () -> Boolean, work: suspend (Account, String) -> SeriesNotice.Result?) {
        val session = account.account.value?.takeIf { it.connected } ?: return
        if (series.id in shown.value.busy) return
        shown.update { it.copy(busy = it.busy + series.id, notice = null) }
        scope.launch {
            val token = account.open(session)
            val result = if (token == null) null.also { reject(session) } else list.writing.withLock { work(session, token) }
            if (result == SeriesNotice.Result.COMPLETED && series.score == null) askScore(session, ToRate(series.id, series.title, series.cover))
            if (result == SeriesNotice.Result.RATED) store.updateData { cache -> cache.copy(toRate = cache.toRate.filterNot { it.id == series.id }) }
            journal.log("liste", "Mes séries · fiche ${series.id} : ${result ?: SeriesNotice.Result.FAILED}")
            // Après AniList seulement : un nouvel essai après un échec ne compte pas deux fois
            val mirrored = result == null || result == SeriesNotice.Result.UNCHANGED || onMal()
            if (!mirrored) journal.log("liste", "Mes séries · fiche ${series.id} : MyAnimeList n'est pas à jour")
            // Un « + » se voit déjà à la progression
            val notice = if (!mirrored) SeriesNotice(series.title, SeriesNotice.Result.MAL_FAILED) else SeriesNotice(series.title, result ?: SeriesNotice.Result.FAILED).takeUnless { result == SeriesNotice.Result.SAVED }
            shown.update { it.copy(busy = it.busy - series.id, notice = notice) }
        }
    }

    /** `null` en cas d'échec. */
    private suspend fun write(session: Account, token: String, series: Series, rated: Boolean, send: suspend (String, ListMedia, ListEntry) -> ApiReply?): SeriesNotice.Result? {
        // Relue juste avant d'écrire : la liste a pu changer sur un autre appareil
        val media = list.read(token, series.id).dataOr(session)?.let(::parseListMedia) ?: return null
        val entry = media.mediaListEntry ?: return null
        val reply = send(token, media, entry) ?: return SeriesNotice.Result.UNCHANGED.also { keep(series, entry) }
        val saved = reply.dataOr(session)?.let(::parseSaved) ?: return null
        keep(series, saved)
        return when {
            rated -> SeriesNotice.Result.RATED
            saved.status == ListStatus.COMPLETED -> SeriesNotice.Result.COMPLETED
            saved.status == ListStatus.PAUSED -> SeriesNotice.Result.PAUSED
            saved.status == ListStatus.DROPPED -> SeriesNotice.Result.DROPPED
            else -> SeriesNotice.Result.SAVED
        }
    }

    /** Affiche l'entrée telle qu'AniList l'a rendue ; une série qui n'est plus en cours quitte la liste. */
    private suspend fun keep(series: Series, saved: ListEntry) {
        val listed = saved.status == ListStatus.CURRENT || saved.status == ListStatus.REPEATING
        val updated = series.copy(progress = saved.progress, status = saved.status, updatedAt = System.currentTimeMillis())
        store.updateData { cache -> cache.copy(series = if (listed) cache.series.map { if (it.id == series.id) updated else it } else cache.series.filterNot { it.id == series.id }) }
    }

    private suspend fun reject(session: Account) {
        journal.log("compte", "AniList ne reconnaît plus la connexion")
        account.reject(session)
    }
}
