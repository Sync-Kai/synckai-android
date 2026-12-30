package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.parseEpisodeLabel
import app.synckai.android.core.text.sameText

/**
 * Crunchyroll : la session donne le titre de l'épisode, l'écran du lecteur à la verticale donne la série et le numéro.
 * En plein écran, ni l'un ni l'autre : tant que chaque titre est celui que la file annonçait, l'épisode est déduit du
 * dernier reconnu, à confirmer car la file peut changer de saison ou de série.
 *
 * Un épisode téléchargé a une session sans titre : seul l'écran lu pendant cette lecture le nomme, et il ne vaut plus
 * dès que la lecture repart de zéro, change de durée ou de session.
 */
class CrunchyrollDetector : PlatformDetector {
    private var shown: Shown? = null
    private var last: Verdict.Sure? = null
    private var current: String? = null
    private var queued: String? = null
    /** Titres enchaînés depuis `last`. */
    private val chain = ArrayList<String>()
    private val confirmed = ArrayList<Verdict.Sure>()
    /** Lecture sans titre en cours, et l'épisode lu à l'écran depuis qu'elle a commencé. */
    private var untitled: Playback? = null
    private var untitledPosition = 0L
    private var downloaded: Shown? = null
    /** Épisode quitté par « Épisode suivant » : l'écran le montre encore un instant. */
    private var left: Shown? = null
    private var leftAt = 0L

    override val memory: String? get() = shown?.let { "« ${it.series} », épisode ${it.episode.number}" }

    override fun onScreen(nodes: List<ScreenNode>, now: Long) {
        val read = readPlayer(nodes) ?: return
        shown = read
        if (untitled != null && (read != left || now - leftAt >= STALE_MS)) downloaded = read
    }

    override fun onSession() {
        untitled = null
        downloaded = null
        left = null
    }

    override fun onPlayback(playback: Playback, now: Long): Verdict {
        if (playback.title == null) return followUntitled(playback, now)
        onSession()
        followQueue(playback)
        val verdict = decide(playback.title)
        if (verdict is Verdict.Sure) {
            checkChain(verdict)
            last = verdict
        }
        return verdict
    }

    override fun trace(): Trace? = last?.let { Trace(it.series, it.episode, chain.toList(), queued) }

    override fun restore(trace: Trace) {
        last = Verdict.Sure(trace.series, trace.episode, Reason.PLAYER_SCREEN)
        chain.clear()
        chain.addAll(trace.chain)
        current = trace.chain.lastOrNull() ?: trace.episode.title
        queued = trace.next
    }

    override fun takeConfirmed(): List<Verdict.Sure> = confirmed.toList().also { confirmed.clear() }

    private fun followUntitled(playback: Playback, now: Long): Verdict {
        val position = playback.positionAt(now) ?: 0
        val before = untitled
        if (before != null) {
            val otherDuration = before.durationMs != null && playback.durationMs != null && before.durationMs != playback.durationMs
            if (otherDuration || (position < START_MS && position + 1_000 < untitledPosition)) {
                left = downloaded ?: left
                leftAt = now
                downloaded = null
            }
        }
        untitled = playback
        untitledPosition = position
        val seen = downloaded ?: return Verdict.Unknown(null, Reason.EMPTY_SESSION)
        // La file de l'épisode diffusé d'avant ne mène pas à celui-ci
        chain.clear()
        last = null
        current = null
        queued = null
        return Verdict.Sure(seen.series, seen.episode, Reason.PLAYER_SCREEN)
    }

    private fun decide(title: String): Verdict {
        shown?.takeIf { sameText(it.episode.title, title) }?.let { return Verdict.Sure(it.series, it.episode.copy(title = title), Reason.PLAYER_SCREEN) }
        val from = last ?: return Verdict.Unknown(Episode(null, null, title), Reason.NO_SERIES)
        if (sameText(from.episode.title, title)) return from
        val start = from.episode.number
        if (start != null && !from.episode.film && chain.isNotEmpty()) return Verdict.Proposed(from.series, Episode(null, start + chain.size, title), Reason.QUEUE_CHAIN)
        return Verdict.Unknown(Episode(null, null, title), Reason.NO_SERIES)
    }

    private fun followQueue(playback: Playback) {
        val title = playback.title ?: return
        if (title != current) {
            // L'écran lu pour l'épisode précédent ne prouve rien sur un autre du même titre (« Prologue »)
            if (sameText(shown?.episode?.title, current) && !sameText(title, current)) shown = null
            if (last != null && sameText(title, queued)) {
                chain.add(title)
            } else {
                chain.clear()
                if (current != null) last = null
            }
            current = title
            queued = null
        }
        playback.nextTitle?.let { queued = it }
    }

    /** Le numéro relu à l'écran prouve les épisodes enchaînés depuis le précédent si le compte est juste. */
    private fun checkChain(verdict: Verdict.Sure) {
        val from = last
        val start = from?.episode?.number
        if (start != null && chain.isNotEmpty() && sameText(from.series, verdict.series) && verdict.episode.number == start + chain.size) {
            chain.dropLast(1).forEachIndexed { i, title ->
                confirmed.add(Verdict.Sure(from.series, Episode(null, start + i + 1, title), Reason.CHECKED_CHAIN))
            }
        }
        chain.clear()
    }

    private companion object {
        const val START_MS = 5_000L
        const val STALE_MS = 5_000L
    }

    private data class Shown(val series: String, val episode: Episode)

    private fun readPlayer(nodes: List<ScreenNode>): Shown? {
        val series = nodes.find { it.id == "show_title" }?.text ?: return null
        val label = nodes.find { it.id == "asset_title" }?.text
        // Un film est une série d'un seul épisode, du même nom et sans « E1 » (relevé le 2026-12-28)
        val episode = parseEpisodeLabel(label) ?: Episode(null, 1, label, film = true).takeIf { sameText(series, label) } ?: return null
        return Shown(series, episode)
    }
}
