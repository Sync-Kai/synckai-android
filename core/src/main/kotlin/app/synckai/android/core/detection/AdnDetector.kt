package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.parseEpisodeLabel

/** Entre deux lectures du lecteur, espacées d'une seconde ; plus long, il n'était pas à l'écran et rien n'est compté. */
private const val SEEN_GAP_MS = 4_000L

/** Lecteur caché depuis plus longtemps (autre application, écran éteint) : il est tenu pour fermé. */
internal const val PLAYER_LOST_MS = 30_000L

private val CLOCK = Regex("""^(?:(\d+):)?(\d+):(\d{2})$""")

/**
 * ADN n'ouvre aucune session de lecture (8.3.6, relevé le 2026-12-27) : série, épisode, position, durée et pause se
 * lisent dans son lecteur quand ses commandes sont visibles. Ensuite, le temps passé devant le lecteur fait avancer la position.
 */
class AdnDetector : PlatformDetector {
    private data class Player(val series: String, val episode: Episode, val playing: Boolean, val positionMs: Long, val durationMs: Long?)

    private var player: Player? = null
    private var inPlayer = false
    private var seenAt = 0L

    override val memory: String? get() = player?.let { "lecteur « ${it.series} », ${it.positionMs / 60_000} min" }

    override fun onScreen(nodes: List<ScreenNode>, now: Long) {
        // Message par-dessus le lecteur (« Abonnement requis ») : il est toujours là derrière
        if (inPlayer && nodes.any { it.id == "alertTitle" }) return
        val gap = now - seenAt
        inPlayer = isAdnPlayer(nodes)
        if (!inPlayer) {
            player = null
            return
        }
        seenAt = now
        player = readPlayer(nodes) ?: player?.let { if (it.playing && gap <= SEEN_GAP_MS) it.copy(positionMs = it.positionMs + gap) else it }
    }

    override fun screenPlayback(now: Long): Playback? {
        if (!inPlayer || now - seenAt > PLAYER_LOST_MS) return null
        val shown = player
        return Playback(null, null, shown?.playing != false && now - seenAt <= SEEN_GAP_MS, positionMs = shown?.positionMs, positionAt = seenAt, durationMs = shown?.durationMs)
    }

    override fun onPlayback(playback: Playback, now: Long): Verdict {
        val shown = player ?: return Verdict.Unknown(null, if (inPlayer) Reason.EPISODE_NEVER_SHOWN else Reason.OUTSIDE_PLAYER)
        // L'épisode suivant s'enchaîne sans que les commandes le nomment toujours
        val position = playback.positionAt(now)
        if (shown.durationMs != null && position != null && position > shown.durationMs) return Verdict.Unknown(null, Reason.EPISODE_ENDED)
        return Verdict.Sure(shown.series, shown.episode, Reason.PLAYER_SCREEN)
    }

    private fun readPlayer(nodes: List<ScreenNode>): Player? {
        val texts = nodes.mapNotNull { node -> node.id?.let { it to node.text } }.toMap()
        val series = texts["episode_title"]?.trim()?.ifEmpty { null } ?: return null
        val episode = parseEpisodeLabel(texts["episode_subtitle"]) ?: return null
        val position = clock(texts["exo_position"]) ?: return null
        return Player(series, episode, playing = nodes.none { it.id == "play" }, position, clock(texts["exo_duration"])?.takeIf { it > 0 })
    }

    private fun clock(text: String?): Long? = text?.trim()?.let(CLOCK::find)?.destructured?.let { (hours, minutes, seconds) ->
        ((hours.toLongOrNull() ?: 0) * 3600 + minutes.toLong() * 60 + seconds.toLong()) * 1000
    }
}

/** Le lecteur garde cet élément, commandes affichées ou non. */
internal fun isAdnPlayer(nodes: List<ScreenNode>): Boolean = nodes.any { it.id == "playerView" }
