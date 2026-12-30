package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import kotlinx.serialization.Serializable

/**
 * Rapproche la série vue à l'écran de l'épisode annoncé par la session. Ne devine jamais : sans preuve, `Unknown`.
 * Une instance par plateforme, à état ; `now` en millisecondes, fourni par l'appelant.
 */
interface PlatformDetector {
    /** De quoi reconnaître encore l'épisode en cours après un redémarrage, `null` quand la session ou l'écran suffisent. */
    fun trace(): Trace? = null

    fun restore(trace: Trace) = Unit

    fun onScreen(nodes: List<ScreenNode>, now: Long)

    /** Une session s'ouvre : ce qui valait pour la précédente peut ne plus valoir. */
    fun onSession() = Unit

    fun onTap(description: String?, now: Long) = Unit

    fun onPlayback(playback: Playback, now: Long): Verdict

    /** Lecture vue à l'écran, d'une application qui n'ouvre pas de session ; `null` quand son lecteur n'est plus là. */
    fun screenPlayback(now: Long): Playback? = null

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
    Platform.ADN -> AdnDetector()
    Platform.NETFLIX -> NetflixDetector()
    Platform.DISNEY -> DisneyDetector()
    Platform.PRIME -> PrimeVideoDetector()
}

/** Dernier épisode prouvé, puis les titres enchaînés depuis et le suivant annoncé (Crunchyroll). `reason` : sa preuve, absente avant la 0.78. */
@Serializable
data class Trace(val series: String, val episode: Episode, val chain: List<String> = emptyList(), val next: String? = null, val reason: Reason? = null)

/** Page d'une série : son nom et les épisodes lisibles. */
internal data class SeriesPage(val series: String, val episodes: List<Episode>)

/** Lecteurs suivis par l'écran : sans commandes affichées, ils ne signalent plus rien et il faut les relire. */
val POLLED = setOf(Platform.PRIME, Platform.ADN)

fun needsPolling(platform: Platform, nodes: List<ScreenNode>): Boolean = when (platform) {
    Platform.PRIME -> isPrimePlayer(nodes)
    Platform.ADN -> isAdnPlayer(nodes)
    else -> false
}
