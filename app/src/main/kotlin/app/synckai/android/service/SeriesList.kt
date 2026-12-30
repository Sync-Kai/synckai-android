package app.synckai.android.service

import app.synckai.android.core.list.PartialDate
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import app.synckai.android.core.list.update
import app.synckai.android.core.list.OwnEntry
import androidx.datastore.core.DataStore
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.preferring
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.decide
import app.synckai.android.core.list.isOutdated
import app.synckai.android.core.list.encode
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.asksForScore
import app.synckai.android.data.Account
import app.synckai.android.data.Journal
import app.synckai.android.data.Reading
import app.synckai.android.data.Settings
import app.synckai.android.data.Viewer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/** Une liste plus récente n'est pas relue à l'ouverture de l'écran. */
private const val FRESH_MS = 90_000L

/** Le temps d'annuler un épisode ajouté en glissant. */
private const val HOLD_MS = 5_000L

/** Série terminée que la personne n'a pas encore notée. */
@Serializable
data class ToRate(val id: Int, val title: String, val cover: String? = null)

/** Appuis sur − et + faits sans réseau, réunis. `series` : telle qu'affichée avant le premier ; `at` : date du dernier ; `held` : heure jusqu'à laquelle on peut encore annuler, 0 sinon. */
@Serializable
data class WaitingStep(val series: Series, val delta: Int, val at: Long, val held: Long = 0) {
    /** Une heure trop lointaine vient d'une horloge changée : elle ne retient rien. */
    fun isHeld(now: Long) = held - now in 1..HOLD_MS
}

/** Épisode ajouté en glissant ou retiré, encore annulable. `episode` : l'épisode ajouté, ou celui où l'on revient. */
class SeriesUndo(val series: Series, val episode: Int, val removed: Boolean = false)

/** Dernière liste lue, affichée sans attendre le réseau. `session` : la connexion à laquelle elle appartient. */
@Serializable
data class SeriesCache(val session: Long = 0, val viewer: Viewer? = null, val series: List<Series> = emptyList(), val at: Long = 0, val toRate: List<ToRate> = emptyList(), val waiting: List<WaitingStep> = emptyList()) {
    /** Rien d'une autre connexion ne reste. */
    fun of(key: Long) = if (session == key) this else SeriesCache(key)
}

/** Résultat d'une action, à dire à la personne. `done` et `missed` : le service à jour et celui qui n'a pas suivi (`OTHER_FAILED`), ou dont le commentaire, différent, est gardé (`OTHER_KEPT`). */
data class SeriesNotice(val title: String, val result: Result, val done: String = "", val missed: String = "") {
    enum class Result { SAVED, COMPLETED, PAUSED, DROPPED, RATED, UNCHANGED, EDITED, NOTED, REMOVED, FAILED, OTHER_FAILED, OTHER_KEPT }

    /** Tout s'est bien passé : il n'y a rien à faire ni à relire. */
    val isDone get() = result !in setOf(Result.UNCHANGED, Result.FAILED, Result.OTHER_FAILED, Result.OTHER_KEPT)
}

/** Commentaire ouvert dans l'éditeur. `text` : `null` pendant la lecture ; `draft` : ce que la personne avait écrit, si l'envoi a échoué ; `onAniList` : celui d'AniList, quel que soit le compte par défaut. */
data class SeriesNotes(val series: Series, val text: String? = null, val failed: Boolean = false, val draft: String? = null, val onAniList: Boolean = false)

/** Entrée ouverte dans le formulaire de sa fiche. `onAniList` : l'entrée montrée est celle d'AniList ; `lists` : toutes ses listes personnalisées. */
data class SeriesForm(val series: Series, val before: OwnEntry, val episodes: Int? = null, val onAniList: Boolean = false, val lists: List<String> = emptyList(), val after: OwnEntry = before, val format: ScoreFormat = ScoreFormat.POINT_10_DECIMAL)

/** `series` : `null` tant que rien n'a été lu avec ce compte. `busy` : séries dont un changement est en route. */
data class SeriesState(
    val series: List<Series>? = null,
    val format: ScoreFormat = ScoreFormat.POINT_10_DECIMAL,
    /** Celui des fiches et des séries terminées : AniList dès que son compte est connecté. */
    val pageFormat: ScoreFormat = ScoreFormat.POINT_10_DECIMAL,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val busy: Set<Int> = emptySet(),
    val notice: SeriesNotice? = null,
    val toRate: List<ToRate> = emptyList(),
    /** Le format des notes du profil est connu : sans lui, une note serait mal écrite. */
    val canRate: Boolean = false,
    val notes: SeriesNotes? = null,
    val form: SeriesForm? = null,
    /** Épisodes ajoutés ou retirés sans réseau, par série. */
    val waiting: Map<Int, Int> = emptyMap(),
    /** Parmi eux, ceux qui partiront dans un instant. */
    val held: Set<Int> = emptySet(),
    val undo: SeriesUndo? = null,
)

/** Un service, avec la dernière liste lue chez lui. */
private class Shelf(val service: ListService, val store: DataStore<SeriesCache>) {
    val session: Account? get() = service.account.value?.takeIf { it.connected }

    /** Déconnexion : la liste de la personne ne reste pas sur le téléphone. */
    suspend fun forgetOnSignOut() {
        service.account.collect { if (it != null && !it.connected && !it.expired) store.updateData { SeriesCache() } }
    }

    suspend fun cache(session: Account): SeriesCache = store.data.first().of(service.key(session))

    suspend fun update(session: Account, change: (SeriesCache) -> SeriesCache) {
        store.updateData { change(it.of(service.key(session))) }
    }

    /** `fresh` : le format des notes a pu changer dans le profil. */
    suspend fun viewer(session: Account, fresh: Boolean = false): Viewer? =
        cache(session).viewer?.takeUnless { fresh } ?: service.viewer(session)?.also { viewer -> update(session) { it.copy(viewer = viewer) } }
}

/**
 * « Mes séries » : la liste du service choisi dans Réglages › Comptes, ou du seul connecté. Ce que la personne y change
 * est reporté sur l'autre compte, d'après sa propre entrée ; la série n'y est jamais ajoutée.
 */
class SeriesList(
    private val scope: CoroutineScope,
    aniListStore: DataStore<SeriesCache>,
    malStore: DataStore<SeriesCache>,
    private val settings: StateFlow<Settings?>,
    aniListService: ListService,
    malService: ListService,
    private val journal: Journal,
    private val online: StateFlow<Boolean> = MutableStateFlow(true),
    private val hold: Long = HOLD_MS,
    /** Durée d'un « enregistré ». Un échec, lui, reste jusqu'à la prochaine action. */
    private val shownFor: Long = 2 * HOLD_MS,
) {
    private val aniList = Shelf(aniListService, aniListStore)
    private val mal = Shelf(malService, malStore)
    private val shown = MutableStateFlow(SeriesState())

    val state = combine(aniList.store.data, mal.store.data, combine(aniListService.account, malService.account, settings) { _, _, _ -> }, shown) { onAniList, onMal, _, now ->
        val shelf = chosen()
        val cache = shelf.session?.let { (if (shelf === mal) onMal else onAniList).of(shelf.service.key(it)) }
        val format = cache?.viewer?.mediaListOptions?.scoreFormat ?: now.format
        now.copy(
            series = cache?.takeIf { it.at > 0 }?.listed(),
            format = format,
            pageFormat = aniList.session?.let { onAniList.of(aniListService.key(it)).viewer?.mediaListOptions?.scoreFormat ?: now.pageFormat } ?: format,
            // Une série terminée est à noter sur AniList, d'où vient sa fiche
            toRate = aniList.session?.let { onAniList.of(aniListService.key(it)).toRate }.orEmpty(),
            canRate = cache?.viewer != null,
            waiting = cache?.waiting.orEmpty().associate { it.series.id to it.delta },
            held = cache?.waiting.orEmpty().filter { it.held > 0 }.map { it.series.id }.toSet(),
        )
    }.stateIn(scope, SharingStarted.Eagerly, SeriesState())

    init {
        for (shelf in listOf(aniList, mal)) scope.launch { shelf.forgetOnSignOut() }
    }

    /** Ce que la personne a ajouté sans réseau se voit déjà. */
    private fun SeriesCache.listed() = series.map { series ->
        waiting.find { it.series.id == series.id }?.let { series.copy(progress = it.series.progress + it.delta, updatedAt = it.at) } ?: series
    }.preferred()

    private fun List<Series>.preferred() = settings.value?.preferred?.let { first -> map { it.copy(links = it.links.preferring(first)) } } ?: this

    private fun chosen(): Shelf = if (mal.session != null && (settings.value?.malFirst == true || aniList.session == null)) mal else aniList

    /** `maxAge` : une liste plus récente n'est pas relue. */
    fun refresh(force: Boolean = false, maxAge: Long = FRESH_MS) {
        val shelf = chosen()
        val session = shelf.session ?: return
        // Le bandeau le dit déjà ; la liste sera relue au retour du réseau
        if (!online.value) return shown.update { it.copy(failed = state.value.series == null) }
        if (shown.value.loading) return
        shown.update { it.copy(loading = true, failed = false) }
        scope.launch {
            // D'abord : la liste lue avant l'envoi montrerait l'ancienne progression
            sendWaiting()
            val done = (!force && System.currentTimeMillis() - shelf.cache(session).at in 0 until maxAge) || load(shelf, session, force)
            shown.update { it.copy(loading = false, failed = !done) }
        }
    }

    /** Séries en cours, relues si la dernière lecture a plus de `maxAge` ms ; `null` sans compte ou en cas d'échec. */
    suspend fun current(maxAge: Long): List<Series>? {
        val shelf = chosen()
        val session = shelf.session ?: return null
        val cache = shelf.cache(session)
        if (System.currentTimeMillis() - cache.at in 0 until maxAge) return cache.listed()
        return if (load(shelf, session)) shelf.cache(session).listed() else null
    }

    /** Un épisode terminé vient de partir : les listes lues ne sont plus à jour. */
    fun expire(): Job = scope.launch { for (shelf in listOf(aniList, mal)) shelf.store.updateData { if (it.at > 0) it.copy(at = 1) else it } }

    private suspend fun load(shelf: Shelf, session: Account, fresh: Boolean = false): Boolean {
        val service = shelf.service
        val viewer = shelf.viewer(session, fresh) ?: return false
        val series = service.watching(session, viewer) ?: return false
        if (shelf.session?.let(service::key) != service.key(session)) return false
        shelf.update(session) { cache ->
            // Retirée de la liste ailleurs : ce qui l'attendait ne partira jamais
            cache.copy(viewer = viewer, series = series, at = System.currentTimeMillis(), waiting = cache.waiting.filter { step -> series.any { it.id == step.series.id } })
        }
        journal.log("liste", "Mes séries · ${service.name} : ${series.size} lue(s)")
        return true
    }

    /** « À noter » : la série vient de se terminer. */
    suspend fun askScore(session: Account, series: ToRate) {
        if (aniList.session == session && settings.value?.ratingPrompt != false) aniList.update(session) { cache -> cache.copy(toRate = (listOf(series) + cache.toRate).distinctBy(ToRate::id)) }
    }

    fun ignoreScore(series: ToRate) {
        scope.launch { aniList.store.updateData { it.copy(toRate = it.toRate - series) } }
    }

    fun edit(series: Series, edit: ListEdit) {
        if (edit is ListEdit.Step && edit.delta < 0 && online.value) later(series, edit.delta)
        else if (edit is ListEdit.Step && (!online.value || series.id in state.value.waiting)) keepStep(series, edit.delta)
        else {
            val shelf = chosen()
            scope.launch {
                // D'abord l'épisode encore annulable : la liste relue ne serait pas celle de l'écran
                if (series.id in state.value.held) shelf.session?.let { release(shelf, it, series.id) }
                write(series, edit, shelf)
            }
        }
    }

    /** Où attend l'épisode annulable : le compte principal peut changer entre-temps. */
    private var undoable: Shelf? = null

    /** Un épisode de plus, montré aussitôt et envoyé après `hold` ms. Gardé sur le téléphone : l'application fermée entre-temps, il partira à la prochaine lecture. */
    fun addOne(series: Series) = later(series, 1)

    private fun later(series: Series, delta: Int) {
        val shelf = chosen()
        val session = shelf.session ?: return
        if (series.id in shown.value.busy) return
        scope.launch {
            val held = System.currentTimeMillis() + hold
            if (!keep(shelf, session, series, delta, held)) return@launch
            val undo = SeriesUndo(series, series.progress + delta, delta < 0)
            undoable = shelf
            shown.update { it.copy(undo = undo, notice = null) }
            delay(hold)
            shown.update { if (it.undo === undo) it.copy(undo = null) else it }
            release(shelf, session, series.id, held)
        }
    }

    /** Annule le dernier épisode ajouté en glissant, ou retiré. */
    fun undo() {
        shown.getAndUpdate { it.copy(undo = null) }.undo?.let { keepStep(it.series, if (it.removed) 1 else -1, undoable ?: chosen()) }
    }

    /** L'attente est finie. `held` : seulement si rien n'a été ajouté depuis. */
    private suspend fun release(shelf: Shelf, session: Account, id: Int, held: Long? = null) {
        shown.update { if (held == null && it.undo?.series?.id == id) it.copy(undo = null) else it }
        shelf.update(session) { cache -> cache.copy(waiting = cache.waiting.map { if (it.series.id == id && (held == null || it.held == held)) it.copy(held = 0) else it }) }
        sendWaiting()
    }

    /** Sans réseau, ou à la suite d'appuis pas encore partis. */
    private fun keepStep(series: Series, delta: Int, shelf: Shelf = chosen()) {
        val session = shelf.session ?: return
        // En train de partir : l'appui se perdrait
        if (series.id in shown.value.busy) return
        shown.update { if (it.undo?.series?.id == series.id) it.copy(undo = null) else it }
        scope.launch {
            keep(shelf, session, series, delta)
            sendWaiting()
        }
    }

    /** `false` : avant le premier épisode ou après le dernier, rien ne change. */
    private suspend fun keep(shelf: Shelf, session: Account, series: Series, delta: Int, held: Long = 0): Boolean {
        var kept = false
        shelf.update(session) { cache ->
            val before = cache.waiting.find { it.series.id == series.id } ?: WaitingStep(series, 0, 0)
            val step = before.copy(delta = before.delta + delta, at = System.currentTimeMillis(), held = held)
            val progress = step.series.progress + step.delta
            kept = progress >= 0 && series.episodes?.let { progress > it } != true
            if (kept) cache.copy(waiting = cache.waiting.filterNot { it.series.id == series.id } + listOfNotNull(step.takeIf { it.delta != 0 })) else cache
        }
        return kept
    }

    /** Un par un, avec les mêmes règles qu'un appui : rien n'est écrit si la liste a changé ailleurs depuis. Un échec reste en attente. */
    private suspend fun sendWaiting() {
        for (shelf in listOf(aniList, mal)) {
            val session = shelf.session ?: continue
            for (step in shelf.cache(session).waiting) {
                if (!online.value) return
                if (step.isHeld(System.currentTimeMillis())) continue
                if (write(step.series, ListEdit.Step(step.delta), shelf) != null) shelf.update(session) { cache -> cache.copy(waiting = cache.waiting - step) }
            }
        }
    }

    private suspend fun write(series: Series, edit: ListEdit, first: Shelf): SeriesNotice.Result? {
        var reopens = false
        return perform(series, first) { shelf, session, main -> onEntry(shelf, session, series, main) { entry, episodes ->
            if (main) reopens = entry.status == ListStatus.COMPLETED
            // Terminée sur l'autre compte seulement : la personne ne la voit pas, elle ne demande pas de la rouvrir
            if (!main && entry.status == ListStatus.COMPLETED && !reopens) return@onEntry SeriesNotice.Result.UNCHANGED
            // Relue juste avant d'écrire : la liste a pu changer sur un autre appareil
            val update = if (main && series.isOutdated(entry)) null else edit.decide(entry, episodes)
            when {
                update == null -> SeriesNotice.Result.UNCHANGED.also { keep(shelf, series, entry.progress, entry.status) }
                !shelf.service.save(session, series.id, update) -> null
                else -> {
                    keep(shelf, series, update.progress, update.status)
                    if (shelf === aniList && update.asksForScore(entry)) askScore(session, ToRate(series.id, series.title, series.cover))
                    when (update.status) {
                        ListStatus.COMPLETED -> SeriesNotice.Result.COMPLETED
                        ListStatus.PAUSED -> SeriesNotice.Result.PAUSED
                        ListStatus.DROPPED -> SeriesNotice.Result.DROPPED
                        else -> SeriesNotice.Result.SAVED
                    }
                }
            }
        } }
    }

    /** D'une série terminée : AniList d'abord, c'est lui qui l'a proposée. */
    fun rate(series: ToRate, score: Double) = rate(Series(series.id, series.title, series.cover), score, aniList)

    /** `score` : sur 10. */
    fun rate(series: Series, score: Double) = rate(series, score, chosen())

    /** « À compléter » : la note d'une ancienne série. Une note déjà là, sur ce compte ou sur l'autre, est gardée. `false` : rien n'a été écrit. */
    suspend fun fillScore(series: ToRate, score: Double): Boolean = fill(series) { shelf, session, entry, _ ->
        if (entry.score > 0) return@fill SeriesNotice.Result.UNCHANGED
        val format = shelf.viewer(session, fresh = true)?.mediaListOptions?.scoreFormat ?: return@fill null
        if (!shelf.service.rate(session, series.id, score, format)) return@fill null
        if (shelf === aniList) shelf.update(session) { cache -> cache.copy(toRate = cache.toRate.filterNot { it.id == series.id }) }
        SeriesNotice.Result.RATED
    }

    /** L'année où elle a été terminée. Sur ce compte seulement : l'autre a peut-être le jour exact. */
    suspend fun fillYear(series: ToRate, year: Int): Boolean = fill(series) { shelf, session, entry, main ->
        if (!main) return@fill SeriesNotice.Result.UNCHANGED
        val format = shelf.viewer(session)?.mediaListOptions?.scoreFormat ?: return@fill null
        val before = OwnEntry(entry.status, entry.progress)
        if (shelf.service.edit(session, series.id, null, before, before.copy(finished = PartialDate(year)), format)) SeriesNotice.Result.EDITED else null
    }

    private suspend fun fill(series: ToRate, write: suspend (Shelf, Account, ListEntry, Boolean) -> SeriesNotice.Result?): Boolean = Series(series.id, series.title, series.cover).let { one ->
        // La liste montrée est celle d'AniList dès que son compte est connecté
        perform(one, if (aniList.session != null) aniList else chosen()) { shelf, session, main -> onEntry(shelf, session, one, main) { entry, _ -> write(shelf, session, entry, main) } } != null
    }

    private fun rate(series: Series, score: Double, first: Shelf) = act(series, first) { shelf, session, main ->
        onEntry(shelf, session, series, main) { _, _ ->
            // Dans un ancien format, 8,5 deviendrait 8 sur 100
            val format = shelf.viewer(session, fresh = true)?.mediaListOptions?.scoreFormat
            if (format == null || !shelf.service.rate(session, series.id, score, format)) return@onEntry null
            shelf.change(session, series.id) { it.copy(score = format.encode(score), updatedAt = System.currentTimeMillis()) }
            if (shelf === aniList) shelf.update(session) { cache -> cache.copy(toRate = cache.toRate.filterNot { it.id == series.id }) }
            SeriesNotice.Result.RATED
        }
    }

    /** Ouvre l'éditeur, puis y met le commentaire du service affiché. Celui de l'autre n'y est pas mêlé : il serait recopié. */
    fun openNotes(series: Series, onAniList: Boolean = false) {
        val first = if (onAniList) aniList else chosen()
        val session = first.session ?: return
        val opened = SeriesNotes(series, onAniList = onAniList)
        shown.update { it.copy(notes = opened) }
        scope.launch {
            val text = first.service.notes(session, series.id)
            // Fermé ou ouvert sur une autre série entre-temps
            shown.update { if (it.notes == opened) it.copy(notes = opened.copy(text = text, failed = text == null)) else it }
        }
    }

    fun closeNotes() = shown.update { it.copy(notes = null) }

    /** `text` vide : le commentaire est effacé. Seule une série encore dans la liste est commentée : l'écriture l'y ajouterait. */
    fun saveNotes(series: Series, text: String) {
        val opened = shown.value.notes ?: return
        closeNotes()
        val notes = text.plain()
        act(series, if (opened.onAniList) aniList else chosen()) { shelf, session, main ->
            onEntry(shelf, session, series, main) { _, _ ->
                // Un autre commentaire sur l'autre compte n'a pas été montré : il est gardé
                if (!main) {
                    val there = shelf.service.notes(session, series.id) ?: return@onEntry null
                    if (there.plain() != opened.text.orEmpty().plain()) return@onEntry SeriesNotice.Result.OTHER_KEPT
                }
                if (shelf.service.comment(session, series.id, notes)) return@onEntry SeriesNotice.Result.NOTED
                if (main) shown.update { if (it.notes == null) it.copy(notes = opened.copy(draft = text)) else it }
                null
            }
        }
    }

    fun openForm(form: SeriesForm) = shown.update { it.copy(form = form, notice = null) }

    fun changeForm(after: OwnEntry) = shown.update { it.copy(form = it.form?.copy(after = after)) }

    fun closeForm() = shown.update { it.copy(form = null) }

    /** Le formulaire revient tel quel si l'envoi échoue. */
    fun saveForm() {
        val form = shown.value.form ?: return
        val (series, before) = form
        val after = form.after
        closeForm()
        act(series, if (form.onAniList) aniList else chosen()) { shelf, session, main ->
            val result = onEntry(shelf, session, series, main) { entry, episodes ->
                if (main && before.isOutdated(entry)) return@onEntry SeriesNotice.Result.UNCHANGED
                val update = after.update(before, entry, episodes)
                val format = shelf.viewer(session, fresh = after.score != before.score)?.mediaListOptions?.scoreFormat
                if (format == null || !shelf.service.edit(session, series.id, update, before, after, format)) return@onEntry null
                keep(shelf, series, update?.progress ?: entry.progress, update?.status ?: entry.status)
                // Relue à la prochaine occasion : la série a pu entrer dans « En cours », ou changer de note
                shelf.update(session) { cache -> cache.copy(at = minOf(cache.at, 1L), toRate = if (after.score == null) cache.toRate else cache.toRate.filterNot { it.id == series.id }) }
                SeriesNotice.Result.EDITED
            }
            if (result == null && main) shown.update { if (it.form == null) it.copy(form = form) else it }
            result
        }
    }

    private fun String.plain() = replace("\r\n", "\n").trim()

    /** « Retirer de la liste », de chaque compte connecté. */
    fun remove(series: Series) = act(series) { shelf, session, _ ->
        if (!shelf.service.remove(session, series.id)) return@act null
        shelf.change(session, series.id) { null }
        SeriesNotice.Result.REMOVED
    }

    /** L'autre compte, s'il peut connaître cette série : AniList n'a pas de fiche pour un numéro négatif. */
    private fun other(first: Shelf, series: Series): Shelf? =
        (if (first === mal) aniList else mal).takeIf { it.session != null && (it === mal || series.id > 0) }

    /** Une action de la personne sur une série, chez `first` puis sur l'autre compte. `work` rend `null` en cas d'échec. */
    private fun act(series: Series, first: Shelf = chosen(), work: suspend (shelf: Shelf, session: Account, main: Boolean) -> SeriesNotice.Result?) {
        scope.launch { perform(series, first, work) }
    }

    /** `null` : rien n'a été écrit, l'action est à refaire. */
    private suspend fun perform(series: Series, first: Shelf, work: suspend (shelf: Shelf, session: Account, main: Boolean) -> SeriesNotice.Result?): SeriesNotice.Result? {
        val session = first.session ?: return null
        if (series.id in shown.value.busy) return null
        shown.update { it.copy(busy = it.busy + series.id, notice = null) }
        val result = first.service.writing.withLock { work(first, session, true) }
        journal.log("liste", "Mes séries · fiche ${series.id}, ${first.service.name} : ${result ?: SeriesNotice.Result.FAILED}")
        // Après le premier seulement : un nouvel essai après un échec ne compte pas deux fois
        val other = if (result == null || result == SeriesNotice.Result.UNCHANGED) null else other(first, series)
        val there = other?.session?.let { other.service.writing.withLock { work(other, it, false) } ?: SeriesNotice.Result.FAILED }
        val followed = there != SeriesNotice.Result.FAILED
        if (other != null) journal.log("liste", "Mes séries · fiche ${series.id}, ${other.service.name} : ${if (followed) "à jour" else "pas à jour"}")
        val notice = when {
            !followed -> SeriesNotice(series.title, SeriesNotice.Result.OTHER_FAILED, first.service.name, other?.service?.name.orEmpty())
            there == SeriesNotice.Result.OTHER_KEPT -> SeriesNotice(series.title, there, first.service.name, other.service.name)
            // Un « + » se voit déjà à la progression
            result == SeriesNotice.Result.SAVED -> null
            else -> SeriesNotice(series.title, result ?: SeriesNotice.Result.FAILED)
        }
        shown.update { it.copy(busy = it.busy - series.id, notice = notice) }
        if (notice?.isDone == true) scope.launch {
            delay(shownFor)
            shown.update { if (it.notice === notice) it.copy(notice = null) else it }
        }
        return result
    }

    /** `change` reçoit l'entrée relue et le nombre d'épisodes. Une série absente est un échec chez le service affiché, rien à faire chez l'autre. */
    private suspend fun onEntry(shelf: Shelf, session: Account, series: Series, main: Boolean, change: suspend (ListEntry, Int?) -> SeriesNotice.Result?): SeriesNotice.Result? {
        val media = when (val reading = shelf.service.read(session, series.id)) {
            is Reading.Found -> reading.media
            Reading.Absent -> null
            Reading.Failed -> return null
        }
        val entry = media?.mediaListEntry ?: return if (main) null else SeriesNotice.Result.UNCHANGED
        return change(entry, media.episodes)
    }

    /** Affiche l'entrée telle que le service l'a ; une série qui n'est plus en cours quitte la liste. */
    private suspend fun keep(shelf: Shelf, series: Series, progress: Int, status: ListStatus) {
        val listed = status == ListStatus.CURRENT || status == ListStatus.REPEATING
        shelf.session?.let { session -> shelf.change(session, series.id) { it.copy(progress = progress, status = status, updatedAt = System.currentTimeMillis()).takeIf { listed } } }
    }

    /** `change` rend `null` pour retirer la série de la liste lue. */
    private suspend fun Shelf.change(session: Account, id: Int, change: (Series) -> Series?) =
        update(session) { cache -> cache.copy(series = cache.series.mapNotNull { if (it.id == id) change(it) else it }) }
}
