package app.synckai.android.core.profile

import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Watched
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId

/** Une série de la liste. `score` : sur 10, 0 sans note. `minutes` : durée d'un épisode. */
data class YearEntry(
    val id: Int,
    val title: String,
    val cover: String?,
    val status: ListStatus,
    val score: Double = 0.0,
    val episodes: Int = 0,
    val minutes: Int = 0,
    val genres: List<String> = emptyList(),
    val finished: PartialDate? = null,
    val tags: List<AnimeTag> = emptyList(),
    val adult: Boolean = false,
)

data class GenreCount(val genre: String, val series: Int)

/** Le jour où SyncKai a vu le plus d'épisodes. */
data class BigDay(val date: LocalDate, val episodes: Int)

/** « Ton année en animes ». `best` : les mieux notées d'abord, celles sans note à la fin. */
data class YearReview(val year: Int, val series: Int, val episodes: Int, val minutes: Int, val genres: List<GenreCount>, val mean: Double?, val best: List<YearEntry>, val bigDay: BigDay?)

private const val TOP_GENRES = 4

/** En dessous, ce n'est pas une grosse journée. */
private const val BIG_DAY = 3

/** L'année en cours dès décembre, sinon celle qui vient de finir. */
fun reviewYear(today: LocalDate): Int = if (today.month == Month.DECEMBER) today.year else today.year - 1

/**
 * AniList ne dit pas combien d'épisodes ont été vus dans l'année, seulement quand une série a été terminée : tout est compté sur
 * les séries terminées cette année-là. Une série revue garde sa date, elle compte donc une fois.
 */
fun List<YearEntry>.review(year: Int, history: List<Watched>, zone: ZoneId): YearReview {
    val finished = filter { it.finished?.year == year && (it.status == ListStatus.COMPLETED || it.status == ListStatus.REPEATING) }
    val scores = finished.map { it.score }.filter { it > 0 }
    val days = history.filter { it.sync?.result == SyncResult.SAVED }.groupingBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.eachCount()
    return YearReview(
        year,
        finished.size,
        finished.sumOf { it.episodes },
        finished.sumOf { it.episodes * it.minutes },
        finished.flatMap { it.genres }.groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(TOP_GENRES).map { GenreCount(it.key, it.value) },
        scores.takeIf { it.isNotEmpty() }?.average(),
        finished.sortedByDescending { it.score },
        days.entries.filter { it.key.year == year && it.value >= BIG_DAY }.maxByOrNull { it.value }?.let { BigDay(it.key, it.value) },
    )
}
