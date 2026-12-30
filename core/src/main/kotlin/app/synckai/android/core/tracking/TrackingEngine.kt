package app.synckai.android.core.tracking

import app.synckai.android.core.detection.PLAYER_LOST_MS
import app.synckai.android.core.detection.PlatformDetector
import app.synckai.android.core.detection.Trace
import app.synckai.android.core.detection.detectorFor
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.plainSpaces
import kotlinx.serialization.Serializable

/** Lecture en cours sur une plateforme. `positionMs` et `durationMs` seulement si la plateforme les donne. */
data class NowPlaying(val platform: Platform, val verdict: Verdict, val playing: Boolean, val positionMs: Long?, val durationMs: Long?) {
    /** Série introuvable : passer par sa page aiderait, sauf pour une bande-annonce. */
    val needsSeriesPage: Boolean get() = verdict.reason == Reason.NO_SERIES && (durationMs == null || durationMs >= TRAILER_MS)

    /** Part vue, si la plateforme donne de quoi la calculer. Une seconde de marge : le rappel du seuil arrive parfois juste avant. */
    val percent: Int? get() = if (positionMs == null || durationMs == null || durationMs <= 0) null else ((positionMs + 1_000) * 100 / durationMs).toInt().coerceIn(0, 100)
}

private const val TRAILER_MS = 5 * 60_000L

/** Effets d'un évènement. `nextCheckMs` : rappeler `onTimer` après ce délai. */
data class Update(
    val nowPlaying: NowPlaying?,
    val finished: Verdict?,
    val confirmed: List<Verdict.Sure>,
    val nextCheckMs: Long?,
)

/** Un redémarrage pendant une pause : au-delà, c'est une autre séance. */
private const val REMEMBERED_MS = 12 * 3_600_000L

/** Épisode en cours, gardé pour le retrouver si SyncKai redémarre. `at` : date en millisecondes. */
@Serializable
data class Remembered(val platform: Platform, val title: String?, val subtitle: String?, val durationMs: Long, val trace: Trace, val at: Long)

/** Relie, par plateforme, la détection et le suivi. Sans horloge ni Android : `now` est une horloge monotone en millisecondes. */
class TrackingEngine {
    private class Channel(val detector: PlatformDetector) {
        val tracker = WatchTracker()
        var playback: Playback? = null
        var active = false
        var verdict: Verdict? = null
        var remembered: Remembered? = null
    }

    private val channels = Platform.entries.associateWithTo(HashMap()) { Channel(detectorFor(it)) }

    var thresholdPercent: Int = DEFAULT_THRESHOLD_PERCENT

    fun memory(platform: Platform): String? = channel(platform).detector.memory

    /** `null` : rien de sûr à garder. */
    fun remember(platform: Platform, at: Long): Remembered? = channel(platform).run {
        val playing = playback ?: return null
        if (verdict == null || verdict is Verdict.Unknown) return null
        Remembered(platform, playing.title, playing.subtitle, playing.durationMs ?: return null, detector.trace() ?: return null, at)
    }

    /** À appeler avant le premier évènement. */
    fun restore(all: List<Remembered>, at: Long) = all.filter { at - it.at in 0..REMEMBERED_MS }.forEach { channel(it.platform).remembered = it }

    fun onScreen(platform: Platform, nodes: List<ScreenNode>, now: Long): Update {
        channel(platform).detector.onScreen(nodes.map { it.copy(text = it.text?.plainSpaces(), description = it.description?.plainSpaces()) }, now)
        // La série peut arriver après la session (Crunchyroll, Prime Video)
        return judge(platform, now)
    }

    fun animeSeries(platform: Platform): String? = channel(platform).detector.animeSeries

    fun onTap(platform: Platform, description: String?, now: Long) = channel(platform).detector.onTap(description, now)

    fun onPlayback(platform: Platform, playback: Playback, now: Long): Update {
        channel(platform).run {
            if (!active) detector.onSession()
            this.playback = playback
            active = true
            remembered?.let { before ->
                // Une session qui n'a pas encore tout dit ne prouve ni l'un ni l'autre
                if (playback.title == null || playback.durationMs == null) return@let
                // Un titre seul peut être celui d'une autre série : la durée, à la milliseconde, doit aussi être la même
                if (playback.title == before.title && playback.subtitle == before.subtitle && playback.durationMs == before.durationMs) detector.restore(before.trace)
                remembered = null
            }
        }
        return judge(platform, now)
    }

    /** La session a disparu : le lecteur est fermé, mais la page de la série peut encore dire l'épisode (Prime Video). */
    fun onStopped(platform: Platform, now: Long): Update {
        channel(platform).run {
            playback = playback?.let { it.copy(playing = false, positionMs = it.positionAt(now), positionAt = now) }
            active = false
        }
        return judge(platform, now)
    }

    /** Plateforme plus suivie : sa lecture, restée ouverte ici, ne doit pas avancer sans être vue. */
    fun forget(platform: Platform) {
        channels[platform] = Channel(detectorFor(platform))
    }

    fun onTimer(platform: Platform, now: Long): Update = judge(platform, now)

    private fun judge(platform: Platform, now: Long): Update = channel(platform).run {
        val seen = detector.screenPlayback(now)
        val playback = seen ?: playback ?: return Update(null, null, emptyList(), null)
        val verdict = detector.onPlayback(playback, now)
        this.verdict = verdict
        val result = tracker.update(verdict, playback, detector.remainingMs(now), detector.durationMs, thresholdPercent, now)
        // Prime Video laisse sa session en pause après la sortie du lecteur : plus rien n'est regardé
        val left = !playback.playing && verdict.reason == Reason.OUTSIDE_PLAYER
        val current = if ((active || seen != null) && !left) NowPlaying(platform, verdict, playback.playing, positionOf(playback, detector, now), playback.durationMs ?: detector.durationMs) else null
        Update(
            current, verdict.takeIf { result.finished }, detector.takeConfirmed(),
            // Rien ne prévient qu'un lecteur suivi par l'écran a disparu
            if (seen == null) result.nextCheckMs else minOf(result.nextCheckMs ?: Long.MAX_VALUE, PLAYER_LOST_MS + 1),
        )
    }

    /** Prime Video annonce une position de 0 qui n'avance jamais : le temps restant lu à l'écran dit la vraie. */
    private fun positionOf(playback: Playback, detector: PlatformDetector, now: Long): Long? {
        if (playback.durationMs != null) return playback.positionAt(now)
        return (detector.durationMs ?: return null) - (detector.remainingMs(now) ?: return null)
    }

    private fun channel(platform: Platform): Channel = channels.getValue(platform)
}

fun Verdict.toWatched(platform: Platform, at: Long): Watched? =
    episodeOrNull()?.let { Watched(platform, seriesOrNull(), it, confidence(), at, proof = reason) }
