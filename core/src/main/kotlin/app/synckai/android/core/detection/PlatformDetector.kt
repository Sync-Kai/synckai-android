package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict

/**
 * Rapproche la série vue à l'écran de l'épisode annoncé par la session. Ne devine jamais : sans preuve, `Unknown`.
 * Une instance par plateforme, à état ; `now` en millisecondes, fourni par l'appelant.
 */
interface PlatformDetector {
    fun onScreen(nodes: List<ScreenNode>, now: Long)

    fun onTap(description: String?, now: Long) = Unit

    fun onPlayback(playback: Playback, now: Long): Verdict

    /** Épisodes proposés plus tôt et prouvés depuis, remis une seule fois. */
    fun takeConfirmed(): List<Verdict.Sure> = emptyList()

    /** Temps restant lu à l'écran, quand la session ne donne pas la position. */
    fun remainingMs(now: Long): Long? = null

    /** Durée lue à l'écran, quand la session ne la donne pas. */
    val durationMs: Long? get() = null

    /** Série dont la page porte le genre « Anime ». Son absence ne prouve rien. */
    val animeSeries: String? get() = null

    /** Ce qui est retenu pour la prochaine lecture, pour le journal de diagnostic. */
    val memory: String? get() = null
}

fun detectorFor(platform: Platform): PlatformDetector = when (platform) {
    Platform.CRUNCHYROLL -> CrunchyrollDetector()
    Platform.NETFLIX -> NetflixDetector()
    Platform.DISNEY -> DisneyDetector()
    Platform.PRIME -> PrimeVideoDetector()
}

/** Page d'une série : son nom et les épisodes lisibles. */
internal data class SeriesPage(val series: String, val episodes: List<Episode>)

/** Sans commandes affichées, le lecteur Prime Video ne signale plus rien : il faut le relire pour voir un enchaînement. */
fun needsPolling(platform: Platform, nodes: List<ScreenNode>): Boolean = platform == Platform.PRIME && isPrimePlayer(nodes)
