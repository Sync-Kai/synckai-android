package app.synckai.android.core.tracking

import app.synckai.android.core.detection.PLAYER_LOST_MS
import app.synckai.android.core.detection.PlatformDetector
import app.synckai.android.core.detection.detectorFor
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.plainSpaces

/** Lecture en cours sur une plateforme. `positionMs` et `durationMs` seulement si la plateforme les donne. */
data class NowPlaying(val platform: Platform, val verdict: Verdict, val playing: Boolean, val positionMs: Long?, val durationMs: Long?)

/** Effets d'un évènement. `nextCheckMs` : rappeler `onTimer` après ce délai. */
data class Update(
    val nowPlaying: NowPlaying?,
    val finished: Verdict?,
    val confirmed: List<Verdict.Sure>,
    val nextCheckMs: Long?,
)

/** Relie, par plateforme, la détection et le suivi. Sans horloge ni Android : `now` est une horloge monotone en millisecondes. */
class TrackingEngine {
    private class Channel(val detector: PlatformDetector) {
        val tracker = WatchTracker()
        var playback: Playback? = null
        var active = false
    }

    private val channels = Platform.entries.associateWith { Channel(detectorFor(it)) }

    var thresholdPercent: Int = DEFAULT_THRESHOLD_PERCENT

    fun memory(platform: Platform): String? = channel(platform).detector.memory

    fun onScreen(platform: Platform, nodes: List<ScreenNode>, now: Long): Update {
        channel(platform).detector.onScreen(nodes.map { it.copy(text = it.text?.plainSpaces(), description = it.description?.plainSpaces()) }, now)
        // La série peut arriver après la session (Crunchyroll, Prime Video)
        return judge(platform, now)
    }

    fun animeSeries(platform: Platform): String? = channel(platform).detector.animeSeries

    fun onTap(platform: Platform, description: String?, now: Long) = channel(platform).detector.onTap(description, now)

    fun onPlayback(platform: Platform, playback: Playback, now: Long): Update {
        channel(platform).run { this.playback = playback; active = true }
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

    fun onTimer(platform: Platform, now: Long): Update = judge(platform, now)

    private fun judge(platform: Platform, now: Long): Update = channel(platform).run {
        val seen = detector.screenPlayback(now)
        val playback = seen ?: playback ?: return Update(null, null, emptyList(), null)
        val verdict = detector.onPlayback(playback, now)
        val result = tracker.update(verdict, playback, detector.remainingMs(now), detector.durationMs, thresholdPercent, now)
        // Prime Video laisse sa session en pause après la sortie du lecteur : plus rien n'est regardé
        val left = !playback.playing && verdict.reason == Reason.OUTSIDE_PLAYER
        val current = if ((active || seen != null) && !left) NowPlaying(platform, verdict, playback.playing, playback.positionAt(now), playback.durationMs ?: detector.durationMs) else null
        Update(
            current, verdict.takeIf { result.finished }, detector.takeConfirmed(),
            // Rien ne prévient qu'un lecteur suivi par l'écran a disparu
            if (seen == null) result.nextCheckMs else minOf(result.nextCheckMs ?: Long.MAX_VALUE, PLAYER_LOST_MS + 1),
        )
    }

    private fun channel(platform: Platform): Channel = channels.getValue(platform)
}

fun Verdict.toWatched(platform: Platform, at: Long): Watched? =
    episodeOrNull()?.let { Watched(platform, seriesOrNull(), it, confidence(), at) }
