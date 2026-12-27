package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable

@Serializable
enum class AiringStatus { RELEASING, FINISHED, NOT_YET_RELEASED, HIATUS, CANCELLED }

/** Prochain épisode annoncé par AniList. `at` : heure de diffusion (ms). */
@Serializable
data class NextEpisode(val episode: Int, val at: Long)

@Serializable
data class PlatformLink(val platform: Platform, val url: String)

/** Série en cours (ou en revisionnage) dans la liste de la personne. `score` : dans le format de son profil, `null` si non notée. */
@Serializable
data class Series(
    val id: Int,
    val title: String,
    val cover: String? = null,
    val progress: Int = 0,
    val episodes: Int? = null,
    val updatedAt: Long = 0,
    val next: NextEpisode? = null,
    val airing: AiringStatus? = null,
    val status: ListStatus = ListStatus.CURRENT,
    val score: Double? = null,
    val links: List<PlatformLink> = emptyList(),
)

/** Où en est la série : mêmes règles que l'extension (`shared/watching.ts`). */
sealed interface Badge {
    /** Sorti et pas encore vu. */
    data class Available(val episode: Int) : Badge
    data class Upcoming(val episode: Int, val inMs: Long) : Badge
    data object Soon : Badge
    data object Unknown : Badge
    data object Finished : Badge
}

private val Series.over get() = airing == AiringStatus.FINISHED || airing == AiringStatus.CANCELLED

/** Épisodes déjà sortis, `null` si AniList ne permet pas de le savoir. Un épisode annoncé dont l'heure est passée est sorti. */
fun Series.released(now: Long): Int? = when {
    next != null -> if (next.at <= now) next.episode else next.episode - 1
    over -> episodes
    else -> null
}

fun Series.badge(now: Long): Badge {
    val released = released(now)
    return when {
        released != null && released > progress -> Badge.Available(progress + 1)
        next != null && next.at > now -> Badge.Upcoming(next.episode, next.at - now)
        over -> Badge.Finished
        airing == AiringStatus.RELEASING || (next != null && airing != AiringStatus.HIATUS) -> Badge.Soon
        else -> Badge.Unknown
    }
}

enum class SeriesSort { NEXT_EPISODE, RECENT, TITLE, REMAINING }

private fun Series.group(now: Long) = when (badge(now)) {
    is Badge.Available -> 0
    is Badge.Upcoming, Badge.Soon -> 1
    Badge.Unknown -> 2
    Badge.Finished -> 3
}

/** Épisodes sortis à rattraper ; inconnu, ou rien de sorti : en dernier. */
private fun Series.toCatchUp(now: Long): Int =
    released(now)?.takeIf { it > 0 && airing != AiringStatus.NOT_YET_RELEASED }?.let { maxOf(0, it - progress) } ?: Int.MAX_VALUE

/** `titles` : ordre des titres dans la langue de la personne. */
fun List<Series>.sortedFor(sort: SeriesSort, now: Long, titles: Comparator<String>): List<Series> {
    val byTitle = compareBy(titles, Series::title)
    return sortedWith(
        when (sort) {
            SeriesSort.NEXT_EPISODE -> compareBy<Series> { it.group(now) }
                .thenBy { (it.badge(now) as? Badge.Upcoming)?.inMs ?: Long.MAX_VALUE }
                .thenByDescending(Series::updatedAt)
            SeriesSort.RECENT -> compareByDescending(Series::updatedAt)
            SeriesSort.TITLE -> byTitle
            SeriesSort.REMAINING -> compareBy<Series> { it.toCatchUp(now) }.then(byTitle)
        },
    )
}
