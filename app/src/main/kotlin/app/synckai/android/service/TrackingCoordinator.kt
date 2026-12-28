package app.synckai.android.service

import android.os.SystemClock
import androidx.datastore.core.DataStore
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Remembered
import app.synckai.android.core.tracking.TrackingEngine
import app.synckai.android.core.tracking.Update
import app.synckai.android.core.tracking.Watched
import app.synckai.android.core.tracking.confirm
import app.synckai.android.core.tracking.record
import app.synckai.android.core.tracking.toWatched
import app.synckai.android.data.Journal
import app.synckai.android.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Une longue pause ne fait pas expirer l'épisode gardé. */
private const val KEEP_MS = 3_600_000L

/** Reçoit les évènements des deux services, interroge le moteur et enregistre les épisodes terminés. Fil principal seulement. */
class TrackingCoordinator(
    private val scope: CoroutineScope,
    private val settings: StateFlow<Settings?>,
    private val history: DataStore<List<Watched>>,
    private val remembered: DataStore<List<Remembered>>,
    private val journal: Journal,
) {
    private val engine = TrackingEngine()
    /** Lectures ouvertes, la dernière à avoir bougé à la fin. */
    private val current = LinkedHashMap<Platform, NowPlaying>()
    private val timers = HashMap<Platform, Job>()
    private val _nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val nowPlaying: StateFlow<NowPlaying?> = _nowPlaying.asStateFlow()

    private val kept = HashMap<Platform, Remembered>()
    private val loading = scope.launch {
        val before = remembered.data.first()
        before.associateByTo(kept) { it.platform }
        engine.restore(before, System.currentTimeMillis())
    }

    /** Les réglages et l'épisode d'avant le redémarrage sont lus : une lecture signalée plus tôt est ignorée. */
    suspend fun ready() {
        loading.join()
        settings.filterNotNull().first()
    }

    init {
        scope.launch {
            settings.filterNotNull().collect { value ->
                engine.thresholdPercent = value.thresholdPercent
                value.ignored.forEach(::forget)
                loading.join()
                forgetEpisodes(value.ignored)
            }
        }
    }

    fun isFollowed(platform: Platform): Boolean = loading.isCompleted && settings.value?.let { platform !in it.ignored } == true

    /** Une lecture est ouverte, en cours ou en pause. */
    fun isOpen(platform: Platform): Boolean = platform in current

    fun onScreen(platform: Platform, nodes: List<ScreenNode>) {
        if (!isFollowed(platform)) return
        apply(platform, engine.onScreen(platform, nodes, now()))
        journal.log("$platform mémoire", "${platform.label} · en mémoire : ${engine.memory(platform) ?: "rien"}")
    }

    /** Série dont la page annonce le genre « Anime ». */
    fun animeSeries(platform: Platform): String? = engine.animeSeries(platform)

    fun onTap(platform: Platform, description: String?) {
        if (isFollowed(platform)) engine.onTap(platform, description, now())
    }

    fun onPlayback(platform: Platform, playback: Playback) {
        if (isFollowed(platform)) apply(platform, engine.onPlayback(platform, playback, now()))
    }

    fun onStopped(platform: Platform) {
        if (!isFollowed(platform)) return
        refresh(platform)
        apply(platform, engine.onStopped(platform, now()))
    }

    /** Disney+ ne redonne pas sa position pendant la lecture : recalculée quand on la montre, ou avant de l'oublier. */
    fun refresh() = current.keys.toList().forEach(::refresh)

    private fun refresh(platform: Platform) {
        if (current[platform]?.playing == true) apply(platform, engine.onTimer(platform, now()))
    }

    private fun apply(platform: Platform, update: Update) {
        val shown = update.nowPlaying
        current.remove(platform)
        if (shown != null) current[platform] = shown
        publish()
        shown?.let { journal.log("$platform verdict", "${platform.label} · ${describe(it.verdict)}") }

        val date = System.currentTimeMillis()
        keep(platform, date)
        val finished = update.finished?.toWatched(platform, date)?.copy(minutes = shown?.durationMs?.let { it / 60_000.0 })
        if (finished != null || update.confirmed.isNotEmpty()) {
            finished?.let { journal.log("$platform terminé", "${platform.label} · terminé : ${it.series ?: "série inconnue"}, ${describe(it.episode)}") }
            scope.launch {
                history.updateData { before ->
                    val recorded = if (finished == null) before else before.record(finished)
                    update.confirmed.fold(recorded) { all, proof -> all.confirm(platform, proof, date) }
                }
            }
        }

        timers.remove(platform)?.cancel()
        update.nextCheckMs?.let { wait ->
            timers[platform] = scope.launch {
                delay(wait)
                apply(platform, engine.onTimer(platform, now()))
            }
        }
    }

    /** Une écriture par épisode, pas à chaque pause. */
    private fun keep(platform: Platform, date: Long) {
        val now = engine.remember(platform, date) ?: return
        if (kept[platform]?.copy(at = date) == now && date - kept.getValue(platform).at < KEEP_MS) return
        kept[platform] = now
        scope.launch { remembered.updateData { all -> all.filter { it.platform != platform } + now } }
    }

    /** Avec l'historique, ou quand la plateforme n'est plus suivie. */
    fun forgetEpisodes(platforms: Set<Platform> = Platform.entries.toSet()) {
        if (kept.keys.removeAll(platforms)) scope.launch { remembered.updateData { all -> all.filter { it.platform !in platforms } } }
    }

    private fun forget(platform: Platform) {
        engine.forget(platform)
        timers.remove(platform)?.cancel()
        current.remove(platform)
        publish()
    }

    private fun publish() {
        _nowPlaying.value = current.values.lastOrNull { it.playing } ?: current.values.lastOrNull()
    }

    private fun now(): Long = SystemClock.elapsedRealtime()

    private fun describe(verdict: Verdict): String = when (verdict) {
        is Verdict.Sure -> "✓ ${verdict.series}, ${describe(verdict.episode)} [${verdict.reason}]"
        is Verdict.Proposed -> "≈ ${verdict.series}, ${describe(verdict.episode)} [${verdict.reason}]"
        is Verdict.Unknown -> "? ${verdict.episode?.let(::describe) ?: "épisode inconnu"} [${verdict.reason}]"
    }

    private fun describe(episode: Episode): String =
        if (episode.film) "film" else listOfNotNull(episode.season?.let { "saison $it" }, episode.number?.let { "épisode $it" }, episode.title?.let { "« $it »" }).joinToString(", ")
}
