package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
enum class AiringStatus { RELEASING, FINISHED, NOT_YET_RELEASED, HIATUS, CANCELLED }

/** Prochain épisode annoncé par AniList. `at` : heure de diffusion (ms). */
@Serializable
data class NextEpisode(val episode: Int, val at: Long)

@Serializable
data class PlatformLink(val platform: Platform, val url: String)

/** La plateforme préférée d'abord : c'est la première qui s'ouvre. */
fun List<PlatformLink>.preferring(platform: Platform?): List<PlatformLink> = sortedByDescending { it.platform == platform }

/** Série en cours (ou en revisionnage) dans la liste de la personne. `score` : dans le format de son profil, `null` si non notée. */
@Serializable
data class Series(
    val id: Int,
    val title: String,
    val cover: String? = null,
    val progress: Int = 0,
    val episodes: Int? = null,
    /** Durée d'un épisode. */
    val minutes: Int? = null,
    val updatedAt: Long = 0,
    val next: NextEpisode? = null,
    val airing: AiringStatus? = null,
    val status: ListStatus = ListStatus.CURRENT,
    val score: Double? = null,
    val links: List<PlatformLink> = emptyList(),
    /** Fiche sur MyAnimeList, si elle existe. */
    val malId: Int? = null,
    /** Couleur dominante de l'affiche, selon AniList. */
    val color: String? = null,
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

/** Épisodes sortis à rattraper ; `null` : inconnu, ou rien de sorti. */
fun Series.toCatchUp(now: Long): Int? = released(now)?.takeIf { it > 0 && airing != AiringStatus.NOT_YET_RELEASED }?.let { maxOf(0, it - progress) }

/** Minutes à regarder pour rattraper la série, 0 si inconnu ou à jour. */
fun Series.remainingMinutes(now: Long): Int = (toCatchUp(now) ?: 0) * (minutes ?: 0)

/** En jours. */
const val DORMANT_DAYS = 30
private const val DAY_MS = 86_400_000L

/** Rien vu depuis `days` jours (0 : jamais en sommeil) alors que des épisodes attendent ; un retard inconnu compte aussi (extension : `shared/dormant.ts`). */
fun Series.isDormant(now: Long, days: Int = DORMANT_DAYS): Boolean =
    days > 0 && status == ListStatus.CURRENT && updatedAt > 0 && now - updatedAt > days * DAY_MS && toCatchUp(now) != 0 && released(now) != 0

/** Durée arrondie : multiples de 5 minutes, puis demi-heures, puis heures entières à partir de 10. */
sealed interface RoundedTime {
    data class Minutes(val value: Int) : RoundedTime
    data class Hours(val value: Double) : RoundedTime
}

fun roundedTime(minutes: Int): RoundedTime {
    val byFive = maxOf(5, (minutes / 5.0).roundToInt() * 5)
    val byHalfHour = (minutes / 30.0).roundToInt() / 2.0
    return when {
        byFive < 60 -> RoundedTime.Minutes(byFive)
        byHalfHour < 10 -> RoundedTime.Hours(byHalfHour)
        else -> RoundedTime.Hours((minutes / 60.0).roundToInt().toDouble())
    }
}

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
            SeriesSort.REMAINING -> compareBy<Series> { it.toCatchUp(now) ?: Int.MAX_VALUE }.then(byTitle)
        },
    )
}
