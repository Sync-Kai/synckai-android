package app.synckai.android.core.anime

import app.synckai.android.core.model.Platform
import app.synckai.android.core.text.sameText
import app.synckai.android.core.text.titleKey

enum class AnimeVerdict { ANIME, NOT_ANIME, UNKNOWN }

/** Fiche AniList : ce qui suffit à dire si la série regardée peut être celle-là. `minutes` : durée d'un épisode. */
data class CatalogEntry(
    val titles: List<String>,
    val format: String?,
    val episodes: Int?,
    val minutes: Int?,
    val hasSequel: Boolean,
    val links: List<String>,
)

/** Série regardée. `episode` et `minutes` sont `null` si la plateforme ne les dit pas. `film` : un film entier. */
data class WatchedShow(val platform: Platform, val series: String, val episode: Int?, val minutes: Double?, val film: Boolean = false)

/** Marges de l'extension : une plateforme compte parfois un récapitulatif, et arrondit ou coupe les durées. */
private const val EPISODE_TOLERANCE = 2
private const val LONGER_THAN_ENTRY = 1.8
private const val SAME_DURATION = 0.3

/**
 * Le titre seul ne prouve rien : « One Piece » est aussi une série en prises de vues réelles. Il faut en plus un lien
 * AniList vers la plateforme et une durée compatible. Aucune fiche trouvée ne veut pas dire « pas un anime ».
 */
fun judgeAnime(show: WatchedShow, found: List<CatalogEntry>): AnimeVerdict {
    if (alwaysAnime(show.platform)) return AnimeVerdict.ANIME
    val sameTitle = found.filter { entry -> entry.titles.any { sameTitle(it, show.series) || sameTitle(it.replace(VERSION, ""), show.series) } }
    // Netflix ne dit pas le genre : la question se poserait à chaque film, même en prises de vues réelles
    if (sameTitle.isEmpty()) return if (show.film && show.platform == Platform.NETFLIX) AnimeVerdict.NOT_ANIME else AnimeVerdict.UNKNOWN
    val possible = sameTitle.filterNot { contradicts(show, it) }
    return when {
        possible.isEmpty() -> AnimeVerdict.NOT_ANIME
        possible.any { it.isLinkedTo(show.platform) && it.hasDuration(show.minutes) } -> AnimeVerdict.ANIME
        else -> AnimeVerdict.UNKNOWN
    }
}

/** Son catalogue est fait d'animes : rien à chercher. */
fun alwaysAnime(platform: Platform): Boolean = platform == Platform.CRUNCHYROLL || platform == Platform.ADN

/** Une réponse vaut pour une série d'une plateforme, quelle que soit la façon dont son titre est écrit. */
fun animeKey(platform: Platform, series: String): String = "${platform.name}:${titleKey(series)}"

/** Ce qu'AniList ajoute au nom de la série et que la plateforme n'écrit pas : « Ranma1/2 (2024) », « Tokyo Revengers Season 2 ». */
private val VERSION = Regex("""\s*\(\d{4}\)$|\s+Season \d+(?: Part \d+)?$""")

/** « & » se lit « et », « and »… : Netflix écrit « Gloutons & Dragons », AniList « Gloutons et Dragons ». */
private val AND = listOf("et", "and", "y", "und", "e")

private fun spellings(title: String): List<String> = if ('&' in title) AND.map { titleKey(title.replace("&", it)) } else listOf(titleKey(title))

private fun sameTitle(a: String, b: String): Boolean = sameText(a, b) || (('&' in a || '&' in b) && spellings(a).any { it in spellings(b) })

private fun contradicts(show: WatchedShow, entry: CatalogEntry): Boolean {
    val tooMany = show.episode != null && entry.episodes != null && !entry.hasSequel && show.episode > entry.episodes + EPISODE_TOLERANCE
    val tooLong = show.minutes != null && entry.minutes != null && entry.minutes > 0 && show.minutes > entry.minutes * LONGER_THAN_ENTRY
    return tooMany || tooLong
}

private fun CatalogEntry.hasDuration(shown: Double?): Boolean =
    shown != null && minutes != null && shown in minutes * (1 - SAME_DURATION)..minutes * (1 + SAME_DURATION)

private fun CatalogEntry.isLinkedTo(platform: Platform): Boolean = links.any { link ->
    val host = link.substringAfter("://").substringBefore('/').lowercase().removePrefix("www.")
    when (platform) {
        Platform.CRUNCHYROLL -> host == "crunchyroll.com"
        Platform.ADN -> host == "animationdigitalnetwork.com" || host == "animationdigitalnetwork.fr" || host == "animationdigitalnetwork.de"
        Platform.NETFLIX -> host == "netflix.com"
        Platform.DISNEY -> host == "disneyplus.com"
        Platform.PRIME -> host == "primevideo.com" || host.startsWith("amazon.")
    }
}
