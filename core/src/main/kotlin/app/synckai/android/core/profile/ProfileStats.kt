package app.synckai.android.core.profile

import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.sync.ListStatus
import kotlin.math.roundToInt

/** Un genre, un format, un studio… `mean` : note moyenne sur 100, `null` sans note ; `link` : sa fiche. */
data class Tally(val name: String, val count: Int, val mean: Double? = null, val link: PersonLink? = null)

/** Statistiques du profil, comptées par le service. Un bloc sans donnée est vide. */
data class ProfileStats(
    /** Sans les séries « À regarder ». */
    val animes: Int = 0,
    val episodes: Int = 0,
    val days: Double = 0.0,
    val format: ScoreFormat = ScoreFormat.POINT_10,
    /** Note moyenne sur 100, quel que soit le format. */
    val mean: Double? = null,
    val statuses: Map<ListStatus, Int> = emptyMap(),
    /** Nombre d'animes par note, dans le format du profil. */
    val scores: Map<Int, Int> = emptyMap(),
    val genres: List<Tally> = emptyList(),
    val formats: List<Tally> = emptyList(),
    val studios: List<Tally> = emptyList(),
    val decades: Map<Int, Int> = emptyMap(),
    /** Revisionnages, `null` quand le service ne les compte pas. */
    val rewatched: Int? = null,
    /** Écart type des notes, sur 100. */
    val deviation: Double? = null,
    /** En anglais, comme AniList les écrit. */
    val tags: List<Tally> = emptyList(),
    /** Au code du pays (`JP`). */
    val countries: List<Tally> = emptyList(),
    /** Nombre d'épisodes, par tranches (`17-28`, `101+`), de la plus courte à la plus longue. */
    val lengths: List<Tally> = emptyList(),
    /** Animes commencés chaque année. */
    val started: Map<Int, Int> = emptyMap(),
    val voices: List<Tally> = emptyList(),
    val staff: List<Tally> = emptyList(),
)

private val STATUS_ORDER = listOf(ListStatus.CURRENT, ListStatus.COMPLETED, ListStatus.PAUSED, ListStatus.DROPPED, ListStatus.PLANNING, ListStatus.REPEATING)

fun orderedStatuses(counts: Map<ListStatus, Int>): Map<ListStatus, Int> =
    STATUS_ORDER.associateWith { counts[it] ?: 0 }.filterValues { it > 0 }

/** Répartition sur toute l'échelle du format, notes absentes comprises. `scores` : notes telles qu'AniList les rend. */
fun scoreColumns(scores: Map<Double, Int>, format: ScoreFormat): Map<Int, Int> {
    if (scores.isEmpty()) return emptyMap()
    val columns = when (format) {
        ScoreFormat.POINT_5 -> 5
        ScoreFormat.POINT_3 -> 3
        else -> 10
    }
    // Une note décimale arrive sur 100, comme une note sur 100
    val step = if (format == ScoreFormat.POINT_100 || format == ScoreFormat.POINT_10_DECIMAL) 10 else 1
    val label = if (format == ScoreFormat.POINT_100) 10 else 1
    val counts = scores.entries.groupBy({ (it.key / step).toInt().coerceIn(1, columns) }, { it.value })
    return (1..columns).associate { it * label to counts[it].orEmpty().sum() }
}

/** `years` : nombre d'animes par année de sortie. */
fun decades(years: Map<Int, Int>): Map<Int, Int> =
    years.entries.groupBy({ it.key / 10 * 10 }, { it.value }).mapValues { it.value.sum() }.toSortedMap()

/** Toutes les années de la première à la dernière, même vides. */
fun everyYear(years: Map<Int, Int>): Map<Int, Int> =
    if (years.isEmpty()) emptyMap() else (years.keys.min()..years.keys.max()).associateWith { years[it] ?: 0 }

/** Tranches d'AniList, « 2-6 » avant « 17-28 ». */
fun orderedLengths(lengths: List<Tally>): List<Tally> = lengths.sortedBy { it.name.takeWhile(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }

data class Mean(val value: Double, val max: Int)

/** Note moyenne sur 100, écrite dans le format du profil. */
fun meanIn(format: ScoreFormat, mean: Double): Mean = when (format) {
    ScoreFormat.POINT_100 -> Mean(mean.roundToInt().toDouble(), 100)
    ScoreFormat.POINT_5 -> Mean((mean / 2).roundToInt() / 10.0, 5)
    else -> Mean(mean.roundToInt() / 10.0, 10)
}

/** Jours de visionnage : une décimale sous 10 jours, entiers ensuite. */
fun daysWatched(minutes: Int): Double {
    val days = minutes / 1440.0
    return if (days < 10) (days * 10).roundToInt() / 10.0 else days.roundToInt().toDouble()
}
