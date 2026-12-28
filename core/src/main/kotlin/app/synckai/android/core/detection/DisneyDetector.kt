package app.synckai.android.core.detection

import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.parseEpisodeLabel

/** Disney+ : pour un épisode, la session dit tout. Pour un film, elle n'a que le titre : la page ouverte avant dit ce que c'est. */
class DisneyDetector : PlatformDetector {
    private var film: FilmPage? = null

    override val memory: String? get() = film?.let { "film « ${it.title} », ${it.minutes} min" }

    /** La page reste en mémoire dans le lecteur ; une autre lecture n'a ni son titre ni sa durée. */
    override fun onScreen(nodes: List<ScreenNode>, now: Long) {
        film = readDisneyFilm(nodes) ?: film
    }

    override fun onPlayback(playback: Playback, now: Long): Verdict {
        val series = playback.title ?: return Verdict.Unknown(null, Reason.EMPTY_SESSION)
        parseEpisodeLabel(playback.subtitle)?.let { return Verdict.Sure(series, it, Reason.SESSION) }
        film?.takeIf { it.isPlaying(series, playback.durationMs) }?.let { return Verdict.Sure(series, it.episode, Reason.SERIES_PAGE) }
        return Verdict.Unknown(null, Reason.NO_SERIES)
    }
}

/** « 2024 • 26 min • Action et aventure, Animation » sous le titre en image, relevé le 2026-12-28. Une série y écrit « 16 saisons ». */
internal fun readDisneyFilm(nodes: List<ScreenNode>): FilmPage? {
    val parts = nodes.find { it.id == "detailPageMetadataTextView" }?.text?.split('•')?.map { it.trim() } ?: return null
    val title = nodes.find { it.id == "detailLogoImage" }?.description?.trim()?.ifEmpty { null } ?: return null
    val minutes = parts.firstNotNullOfOrNull(::filmMinutes) ?: return null
    if (nodes.any { it.id == "seasonPickerText" || it.id == "detailEpisodeRoot" } || !isAnimated(parts.last())) return null
    return FilmPage(title, minutes, parts.first().toIntOrNull())
}
