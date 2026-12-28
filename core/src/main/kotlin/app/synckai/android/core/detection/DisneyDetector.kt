package app.synckai.android.core.detection

import app.synckai.android.core.text.sameText
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.parseEpisodeLabel

/** Disney+ : pour un épisode, la session dit tout. Pour un film, elle n'a que le titre : la page ouverte avant dit ce que c'est. */
class DisneyDetector : PlatformDetector {
    private var film: FilmPage? = null
    private var last: Verdict.Sure? = null
    private var filmMs: Long? = null

    override val memory: String? get() = film?.let { "film « ${it.title} », ${it.minutes} min" }

    /** La page reste en mémoire dans le lecteur ; une autre lecture n'a ni son titre ni sa durée. */
    override fun onScreen(nodes: List<ScreenNode>, now: Long) {
        film = readDisneyFilm(nodes) ?: film
    }

    override fun onPlayback(playback: Playback, now: Long): Verdict {
        val series = playback.title ?: return Verdict.Unknown(null, Reason.EMPTY_SESSION)
        parseEpisodeLabel(playback.subtitle)?.let { return Verdict.Sure(series, it, Reason.SESSION) }
        val proven = film?.takeIf { it.isPlaying(series, playback.durationMs) }?.let { Verdict.Sure(series, it.episode, Reason.SERIES_PAGE) }
        val known = proven ?: last?.takeIf { sameText(it.series, series) && (filmMs == null || filmMs == playback.durationMs) } ?: return Verdict.Unknown(null, Reason.NO_SERIES)
        last = known
        filmMs = playback.durationMs
        return known
    }

    override fun trace(): Trace? = last?.let { Trace(it.series, it.episode) }

    /** Le moteur a déjà comparé le titre et la durée. */
    override fun restore(trace: Trace) {
        last = Verdict.Sure(trace.series, trace.episode, Reason.SERIES_PAGE)
        filmMs = null
    }
}

/**
 * Sous le titre en image, la description d'un bloc sans texte, relevée le 2026-12-28 : « 12+, Sous-titres, 2024, 26 min, Action et aventure,
 * Animation ». Une série y écrit « 16 saisons ». Le texte affiché (« 2024 • 26 min ») est caché aux services d'accessibilité.
 */
internal fun readDisneyFilm(nodes: List<ScreenNode>): FilmPage? {
    val parts = nodes.find { it.id == "detailPageMetadataRoot" }?.description?.split(',')?.map { it.trim() } ?: return null
    val title = nodes.find { it.id == "detailLogoImage" }?.description?.trim()?.ifEmpty { null } ?: return null
    val at = parts.indexOfFirst { filmMinutes(it) != null }
    if (at < 0 || nodes.any { it.id == "seasonPickerText" || it.id == "detailEpisodeRoot" } || parts.drop(at + 1).none(::isAnimated)) return null
    return FilmPage(title, filmMinutes(parts[at]) ?: return null, parts.firstOrNull { it.matches(YEAR) }?.toInt())
}
