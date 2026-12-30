package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.text.isOnlyNumber
import app.synckai.android.core.text.parseEpisodeLabel
import app.synckai.android.core.text.sameEpisode
import app.synckai.android.core.text.sameText

/** Une vignette touchée ne vaut que pour la lecture qui démarre juste après. */
internal const val TAP_WINDOW_MS = 30_000L

/** Un épisode suit le précédent s'il était presque fini, et vu peu de temps avant. */
private const val CHAIN_WINDOW_MS = 3 * 3_600_000L
private const val CHAIN_PERCENT = 80

/**
 * Netflix : la session d'un film n'a que son titre, que sa page confirme.
 * Celle d'un épisode donne saison, numéro et titre, jamais la série. Elle vient de la page de la série, de la vignette
 * touchée, ou de l'épisode précédent quand le numéro se suit.
 */
class NetflixDetector : PlatformDetector {
    private var page: SeriesPage? = null
    private var film: FilmPage? = null
    private var pageAt = 0L
    private var startedAt = 0L
    private var tap: Tap? = null
    private var last: Verdict.Sure? = null
    private var lastPlayback: Playback? = null
    private var lastAt = 0L
    private var announced: Episode? = null

    /** `announced` : épisode encore annoncé au moment de l'appui, car la session tarde à passer au suivant. */
    private data class Tap(val title: String, val at: Long, val announced: Episode?)

    override val memory: String? get() = page?.let { "« ${it.series} », ${it.episodes.size} épisode(s)" } ?: film?.let { "film « ${it.title} », ${it.minutes} min" }

    override fun onScreen(nodes: List<ScreenNode>, now: Long) {
        readNetflixFilm(nodes)?.let {
            film = it
            page = null
            tap = null
            // Une série du même nom, ou l'épisode d'avant, ne prouvent plus rien
            if (!sameText(last?.series, it.title)) last = null
            return
        }
        val before = page
        val read = readNetflixPage(nodes)
        if (read == null) {
            page = if (leavesNetflixPage(nodes)) null else before?.with(netflixRows(nodes))
            return
        }
        pageAt = now
        // Une page ouverte remplace la vignette touchée avant elle, sauf si c'est la même série
        if (!sameText(tap?.title, read.series)) tap = null
        // Une autre série est ouverte : le numéro suivant ne prouve plus rien
        if (!sameText(last?.series, read.series)) last = null
        page = if (before != null && sameText(before.series, read.series)) read.copy(episodes = before.with(read.episodes).episodes) else read
    }

    override fun onTap(description: String?, now: Long) {
        val title = netflixCardTitle(description) ?: return
        tap = Tap(title, now, announced)
        // Une autre série est lancée : l'enchaînement avec la précédente est rompu. Un épisode de la page n'en est pas une.
        if (!sameText(last?.series, title) && !sameText(last?.episode?.title, title) && !isOnPage(title)) last = null
    }

    override fun onPlayback(playback: Playback, now: Long): Verdict =
        decide(playback, now).also {
            if (it !is Verdict.Sure) return@also
            last = it
            lastPlayback = playback
            lastAt = now
        }

    override fun trace(): Trace? = last?.let { Trace(it.series, it.episode, reason = it.reason) }

    /** Sans la lecture d'avant, l'épisode suivant reste à confirmer. */
    override fun restore(trace: Trace) {
        last = Verdict.Sure(trace.series, trace.episode, trace.reason ?: Reason.SERIES_PAGE)
    }

    private fun decide(playback: Playback, now: Long): Verdict {
        playingFilm(playback)?.let {
            announced = it.episode
            return it
        }
        val episode = parseEpisodeLabel(playback.subtitle) ?: Episode(null, null, playback.title)
        // La session se vide entre deux lectures : l'épisode d'avant n'est plus annoncé
        if (episode.title == null) {
            announced = null
            tap = tap?.copy(announced = null)
            return Verdict.Unknown(null, Reason.EMPTY_SESSION)
        }
        if (episode != announced) startedAt = now
        announced = episode
        fromTap(episode, now)?.let { return it }
        val listed = page?.let { page -> page.episodes.find { sameEpisode(it, episode) }?.let { page.series to merge(episode, it) } }
        // « Épisode 1 » est dans bien des séries : la page ne le prouve que si la lecture est partie d'elle
        val shared = isOnlyNumber(episode.title)
        if (listed != null && (!shared || startedAt - pageAt in 0..TAP_WINDOW_MS)) return Verdict.Sure(listed.first, listed.second, Reason.SERIES_PAGE)
        last?.let { last ->
            if (sameEpisode(last.episode, episode) && (!shared || hasSameDuration(playback))) return last
            if (follows(last.episode, episode)) {
                return if (hasJustEnded(now)) Verdict.Sure(last.series, episode, Reason.NEXT_NUMBER) else Verdict.Proposed(last.series, episode, Reason.NEXT_NUMBER)
            }
        }
        if (listed != null) return Verdict.Proposed(listed.first, listed.second, Reason.SERIES_PAGE)
        return Verdict.Unknown(episode, Reason.NO_SERIES)
    }

    private fun playingFilm(playback: Playback): Verdict.Sure? {
        if (playback.subtitle != null) return null
        film?.takeIf { it.isPlaying(playback.title, playback.durationMs) }?.let { return Verdict.Sure(it.title, it.episode, Reason.SERIES_PAGE) }
        return last?.takeIf { it.episode.film && sameText(it.series, playback.title) && hasSameDuration(playback) }
    }

    private fun fromTap(episode: Episode, now: Long): Verdict.Sure? {
        val (title, at, before) = tap ?: return null
        if (now - at !in 0..TAP_WINDOW_MS || episode.number == null || episode == before) return null
        if (!sameText(title, episode.title) && !isOnPage(title)) {
            if (!sameText(page?.series, title)) page = null
            return Verdict.Sure(title, episode, Reason.TAPPED_CARD)
        }
        tap = null
        return page?.takeIf { sameText(title, episode.title) }?.let { Verdict.Sure(it.series, episode, Reason.TAPPED_EPISODE) }
    }

    private fun isOnPage(title: String): Boolean = page?.episodes.orEmpty().any { sameText(it.title, title) }

    private fun SeriesPage.with(more: List<Episode>) = copy(episodes = (episodes + more).distinct())

    /** Seul un enchaînement prouve la série : une autre peut aussi avoir l'épisode qui suit. */
    private fun hasJustEnded(now: Long): Boolean {
        if (now - lastAt !in 0..CHAIN_WINDOW_MS) return false
        val before = lastPlayback ?: return false
        val duration = before.durationMs ?: return true
        val position = before.positionAt(now) ?: return true
        return position >= duration * CHAIN_PERCENT / 100
    }

    /** Une durée pas encore annoncée ne contredit rien. */
    private fun hasSameDuration(playback: Playback): Boolean {
        val before = lastPlayback?.durationMs
        return before == null || playback.durationMs == null || before == playback.durationMs
    }

    private fun follows(previous: Episode, next: Episode): Boolean =
        !previous.film && previous.number != null && next.season == previous.season && next.number == previous.number + 1

    private fun merge(a: Episode, b: Episode) = Episode(a.season ?: b.season, a.number ?: b.number, a.title ?: b.title)
}
