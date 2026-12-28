package app.synckai.android.core.detection

import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.sameText

private const val PAGE_LOST_MS = 3_000L

/**
 * Prime Video : la session ne dit que lecture ou pause. Tout vient de l'écran : le lecteur quand ses commandes ou le
 * panneau X-Ray sont visibles, sinon le bouton de la page de la série au retour, à confirmer.
 */
class PrimeVideoDetector : PlatformDetector {
    /** Épisode lu dans le lecteur, et temps restant à `remainingAt`. */
    private var player: PrimePlayer? = null
    override var animeSeries: String? = null
        private set
    private var remaining: Long? = null
    private var remainingAt = 0L
    override var durationMs: Long? = null
        private set
    private var playing = true
    private var inPlayer = false
    /** La vidéo continue dans une fenêtre flottante, une autre page de Prime Video derrière elle : la session reste en lecture. */
    private var floating = false

    /** Page ouverte, puis page d'où une lecture est partie sans que le lecteur dise l'épisode. */
    private var page: PrimePage? = null
    private var pageLostAt: Long? = null
    /** Dernière page de film ouverte. */
    private var film: FilmPage? = null
    private var unread: PrimePage? = null
    private var proposal: Verdict.Proposed? = null

    /** Carton « Épisode suivant » vu, puis `nextStarted` quand il a disparu : l'enchaînement précède souvent la fin prévue. */
    private var next: PrimePlayer? = null
    private var nextStarted = false

    override val memory: String? get() = player?.let { p -> "lecteur « ${p.series} »" + remaining?.let { ", reste ${it / 60_000} min" }.orEmpty() } ?: page?.let { "page « ${it.series} »" } ?: film?.let { "film « ${it.title} », ${it.minutes} min" }

    override fun onScreen(nodes: List<ScreenNode>, now: Long) {
        if (isPrimeTransition(nodes)) return
        val shown = readPrimePlayer(nodes) ?: film?.let { readPrimeFilmPlayer(nodes, it) }
        inPlayer = shown != null || isPrimePlayer(nodes)
        if (inPlayer) onPlayerScreen(shown, readPrimeNextCard(nodes), readRemaining(nodes), readDuration(nodes), now) else onOtherScreen(nodes, now)
    }

    private fun onPlayerScreen(shown: PrimePlayer?, card: PrimePlayer?, left: Int?, whole: Int?, now: Long) {
        // Revenu en plein écran sans titre à l'écran : un autre épisode a pu être lancé depuis la page
        if (floating && shown == null) forgetPlayer()
        floating = false
        // Le lecteur affiche un épisode : lui seul compte, jusqu'à un nouveau carton
        if (card != null || shown != null) next = card
        nextStarted = card == null && next != null
        proposal = null
        if (shown != null) {
            unread = null
            if (shown.series != player?.series || shown.episode != player?.episode) durationMs = null
            if (left != null) {
                remaining = left * 1000L
                remainingAt = now
                durationMs = whole?.times(1000L) ?: durationMs
            } else if (shown.series != player?.series || shown.episode != player?.episode) {
                remaining = null
            }
            player = shown
        } else {
            // Avance rapide : la barre reste seule à l'écran. Après la fin prévue, elle peut être celle de l'épisode suivant
            if (left != null && !nextStarted && (timeLeft(now) ?: 0) >= 0) {
                remaining = left * 1000L
                remainingAt = now
                durationMs = whole?.times(1000L) ?: durationMs
            }
            // Un écran vide sépare parfois la page du lecteur ; plus long, la page a vraiment été quittée
            if (player == null && pageLostAt?.let { now - it > PAGE_LOST_MS } != true) unread = page ?: unread
            page = null
        }
    }

    private fun onOtherScreen(nodes: List<ScreenNode>, now: Long) {
        // Au générique, rien ne dirait que l'épisode suivant a commencé
        if (playing && player != null && next == null) floating = true else forgetPlayer()
        if (isPrimePage(nodes)) pageLostAt = null else if (pageLostAt == null) pageLostAt = now
        readPrimeFilm(nodes)?.let {
            film = it
            animeSeries = it.title
        }
        val read = readPrimePage(nodes) ?: return
        film = null
        if (nodes.any { it.text?.trim() == "Anime" }) animeSeries = read.series
        val before = unread
        proposal = if (before != null && sameText(before.series, read.series)) propose(before, read)
            else proposal?.takeIf { sameText(it.series, read.series) }
        unread = null
        page = read
    }

    private fun forgetPlayer() {
        floating = false
        next = null
        nextStarted = false
        player = null
        remaining = null
        durationMs = null
    }

    /** « Reprendre » : l'épisode lancé. « Lire » : le suivant, si le bouton a changé. À confirmer dans tous les cas. */
    private fun propose(before: PrimePage, after: PrimePage): Verdict.Proposed? {
        if (after.resumes) return Verdict.Proposed(after.series, after.episode, Reason.RESUME_BUTTON)
        val number = after.episode.number ?: return null
        if (number < 2 || after.episode == before.episode) return null
        return Verdict.Proposed(after.series, after.episode.copy(number = number - 1, title = null), Reason.FINISHED_BUTTON)
    }

    /** Le carton n'apparaît qu'au générique de fin ; une fois l'enchaînement fait, le temps lu est celui de l'épisode précédent. */
    override fun remainingMs(now: Long): Long? = if (next == null) timeLeft(now) else if (nextStarted) null else 0

    private fun timeLeft(now: Long): Long? = remaining?.let { if (playing) it - (now - remainingAt) else it }

    override fun onPlayback(playback: Playback, now: Long): Verdict {
        // Quitter le lecteur met la session en pause
        if (floating && !playback.playing) forgetPlayer()
        // En pause, le temps restant ne diminue plus
        if (playback.playing != playing) {
            remaining = timeLeft(now)
            remainingAt = now
            playing = playback.playing
        }
        // shortcut: enchaînement sans carton pendant une lecture accélérée, l'ancien épisode reste jusqu'à la fin prévue ; à revoir si la vitesse devient lisible
        next?.takeIf { nextStarted }?.let { return Verdict.Proposed(it.series, it.episode, Reason.ANNOUNCED_NEXT) }
        player?.let { player ->
            if ((remainingMs(now) ?: 0) < 0) return Verdict.Unknown(null, Reason.EPISODE_ENDED)
            // Sans temps restant lu, le suivant a pu s'enchaîner dans la fenêtre
            if (floating && remaining == null) return Verdict.Proposed(player.series, player.episode, Reason.PLAYER_SCREEN)
            return Verdict.Sure(player.series, player.episode, Reason.PLAYER_SCREEN)
        }
        proposal?.let { return it }
        return Verdict.Unknown(null, if (inPlayer) Reason.EPISODE_NEVER_SHOWN else Reason.OUTSIDE_PLAYER)
    }
}
