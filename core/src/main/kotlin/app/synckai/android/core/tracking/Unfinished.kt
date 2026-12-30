package app.synckai.android.core.tracking

/** Moins : ouvert par erreur, ou juste pour voir. */
private const val STARTED_PERCENT = 10
private const val MAX_LEFT = 5
private const val LEFT_MS = 14 * 24 * 3_600_000L

/** Reprise après une longue pause : les deux dates sont proches sans être dans l'ordre. */
private const val SAME_EVENING_MS = 12 * 3_600_000L

/** Épisode que la lecture vient de quitter ou de mettre en pause, avec la part vue. Sert seulement à l'expliquer : jamais envoyé. */
fun leftBehind(before: NowPlaying?, after: NowPlaying?, at: Long): Watched? {
    if (before?.playing != true) return null
    val same = after != null && after.verdict.seriesOrNull() == before.verdict.seriesOrNull() && after.verdict.episodeOrNull()?.isSameViewing(before.verdict.episodeOrNull()) == true
    if (same && after.playing) return null
    val last = if (same) after else before
    val percent = last.percent?.takeIf { it >= STARTED_PERCENT } ?: return null
    return last.verdict.toWatched(last.platform, at)?.takeIf { it.series != null }?.copy(percent = percent)
}

private fun Watched.isSameEpisode(other: Watched) = platform == other.platform && series == other.series && episode.isSameViewing(other.episode)

/** Une ligne par épisode, le plus récent en tête. */
fun List<Watched>.leave(left: Watched): List<Watched> = (listOf(left) + leftSince(left.at).filterNot { it.isSameEpisode(left) }).take(MAX_LEFT)

/** Laissés depuis moins de deux semaines. */
fun List<Watched>.leftSince(now: Long): List<Watched> = filter { now - it.at <= LEFT_MS }

/** Pas terminés ensuite. */
fun List<Watched>.unfinished(history: List<Watched>, thresholdPercent: Int, now: Long): List<Watched> = leftSince(now).filter { left ->
    (left.percent ?: 0) < thresholdPercent && history.none { it.isSameEpisode(left) && it.at >= left.at - SAME_EVENING_MS }
}
