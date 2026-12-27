package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.sameText

/** Seuil par défaut de l'extension. */
const val DEFAULT_THRESHOLD_PERCENT = 85

/** À un enchaînement, la position de l'épisode précédent reste annoncée un instant sous le titre du suivant. */
private const val SETTLE_MS = 10_000L

/** Sans durée connue ni lue à l'écran, la fin est jugée sur un épisode de 24 minutes. */
private const val USUAL_DURATION_MS = 24 * 60_000L

/** Dit quand l'épisode en cours est terminé, une fois par épisode, puis de nouveau si la série est mieux connue. */
class WatchTracker {
    private var episode: Episode? = null
    private var series: String? = null
    private var since = 0L
    private var reported: Verdict? = null
    private var played = false

    /** `finished` : l'épisode vient d'être terminé. `nextCheckMs` : délai avant qu'il puisse l'être, si la lecture continue. */
    data class Result(val finished: Boolean, val nextCheckMs: Long? = null)

    fun update(verdict: Verdict, playback: Playback, remainingMs: Long?, readDurationMs: Long?, thresholdPercent: Int, now: Long): Result {
        val current = verdict.episodeOrNull() ?: return Result(false)
        if (verdict.reason == Reason.FINISHED_BUTTON) return Result(report(verdict))
        if (!current.isSameViewing(episode) || areDifferent(verdict.seriesOrNull(), series)) {
            series = null
            since = now
            reported = null
            played = false
        }
        // Le numéro ou la saison peuvent arriver après le titre : la lecture reste la même
        episode = current
        series = verdict.seriesOrNull() ?: series
        // Ouvert près de la fin mais jamais lancé : rien n'a été vu
        if (!played && !playback.playing) return Result(false)
        if (!played) since = now
        played = true
        val left = untilThreshold(playback, remainingMs, readDurationMs, thresholdPercent, now) ?: return Result(false)
        val wait = maxOf(left, since + SETTLE_MS - now)
        if (wait <= 0) return Result(report(verdict))
        return Result(false, wait.takeIf { playback.playing })
    }

    private fun report(verdict: Verdict): Boolean {
        val before = reported
        if (before != null && before.confidence() >= verdict.confidence() && verdict.episodeOrNull()?.isSameViewing(before.episodeOrNull()) == true && !areDifferent(verdict.seriesOrNull(), before.seriesOrNull())) return false
        reported = verdict
        return true
    }

    /** Deux séries peuvent avoir le même « Épisode 1 ». Une série encore inconnue ne dit rien. */
    private fun areDifferent(a: String?, b: String?): Boolean = a != null && b != null && !sameText(a, b)

    private fun untilThreshold(playback: Playback, remainingMs: Long?, readDurationMs: Long?, percent: Int, now: Long): Long? {
        val position = playback.positionAt(now)
        val duration = playback.durationMs?.takeIf { it > 0 }
        if (position != null && duration != null) return ((duration * percent / 100 - position) / playback.speed.coerceAtLeast(0.1f)).toLong()
        return remainingMs?.let { it - (readDurationMs ?: USUAL_DURATION_MS) * (100 - percent) / 100 }
    }
}
