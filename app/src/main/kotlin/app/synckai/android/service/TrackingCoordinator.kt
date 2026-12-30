package app.synckai.android.service

import android.os.SystemClock
import androidx.datastore.core.DataStore
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.tracking.MissMeter
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Pulse
import app.synckai.android.core.tracking.Remembered
import app.synckai.android.core.tracking.TrackingEngine
import app.synckai.android.core.tracking.Update
import app.synckai.android.core.tracking.Watched
import app.synckai.android.core.tracking.confirm
import app.synckai.android.core.tracking.leave
import app.synckai.android.core.tracking.leftBehind
import app.synckai.android.core.tracking.leftSince
import app.synckai.android.core.tracking.record
import app.synckai.android.core.tracking.seriesOrNull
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
import java.time.ZoneId

/** Une longue pause ne fait pas expirer l'épisode gardé. */
private const val KEEP_MS = 3_600_000L
private const val SEEN_MS = 10 * 60_000L

/** Reçoit les évènements des deux services, interroge le moteur et enregistre les épisodes terminés. Fil principal seulement. */
class TrackingCoordinator(
    private val scope: CoroutineScope,
    private val settings: StateFlow<Settings?>,
    private val history: DataStore<List<Watched>>,
    private val remembered: DataStore<List<Remembered>>,
    private val journal: Journal,
    private val pulses: DataStore<Map<Platform, Pulse>>,
    private val left: DataStore<List<Watched>>,
) {
    private val engine = TrackingEngine()
    /** Lectures ouvertes, la dernière à avoir bougé à la fin. */
    private val current = LinkedHashMap<Platform, NowPlaying>()
    private val timers = HashMap<Platform, Job>()
    private val meters = HashMap<Platform, MissMeter>()
    /** Date de la dernière reconnaissance écrite. */
    private val seenAt = HashMap<Platform, Long>()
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
        // Gardés deux semaines, même si plus rien n'est regardé ensuite
        scope.launch {
            val date = System.currentTimeMillis()
            pulses.updateData { all -> all.mapValues { it.value.recent(date, ZoneId.systemDefault()) } }
            left.updateData { it.leftSince(date) }
        }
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
        val before = current.remove(platform)
        if (shown != null) current[platform] = shown
        publish()
        shown?.let { journal.log("$platform verdict", "${platform.label} · ${describe(it.verdict)}") }

        val date = System.currentTimeMillis()
        keep(platform, date)
        feelPulse(platform, shown, date)
        leftBehind(before, shown, date)?.takeIf { (it.percent ?: 0) < engine.thresholdPercent }?.let { episode -> scope.launch { left.updateData { it.leave(episode) } } }
        val finished = update.finished?.toWatched(platform, date)?.copy(minutes = shown?.durationMs?.let { it / 60_000.0 }, percent = shown?.percent)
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

    /** Pour « Le pouls de Kai » : une écriture toutes les dix minutes au plus, sans aucun titre. */
    private fun feelPulse(platform: Platform, shown: NowPlaying?, date: Long) {
        val missed = meters.getOrPut(platform, ::MissMeter).update(shown, now())
        if (missed) seenAt.remove(platform)
        val seen = shown?.playing == true && shown.verdict.seriesOrNull() != null && date - (seenAt[platform] ?: 0) >= SEEN_MS
        if (seen) seenAt[platform] = date
        if (!missed && !seen) return
        val zone = ZoneId.systemDefault()
        scope.launch {
            pulses.updateData { all ->
                val before = all[platform] ?: Pulse()
                val after = if (missed) before.missed(date, zone) else before
                all + (platform to if (seen) after.seen(date, zone) else after)
            }
        }
    }

    /** Avec l'historique, ou quand la plateforme n'est plus suivie. */
    fun forgetEpisodes(platforms: Set<Platform> = Platform.entries.toSet()) {
        if (platforms.isEmpty()) return
        seenAt.keys.removeAll(platforms)
        scope.launch {
            pulses.updateData { it - platforms }
            left.updateData { all -> all.filter { it.platform !in platforms } }
        }
        if (kept.keys.removeAll(platforms)) scope.launch { remembered.updateData { all -> all.filter { it.platform !in platforms } } }
    }

    private fun forget(platform: Platform) {
        engine.forget(platform)
        meters.remove(platform)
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
