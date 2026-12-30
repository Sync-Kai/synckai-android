package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import kotlin.math.abs
import kotlin.math.roundToInt

/** En dessous, un pourcentage ne voudrait rien dire. */
private const val MIN_RATED = 5

/** Un point d'écart sur 10, en moyenne, retire 20 %. */
private const val PER_POINT = 20

/** `percent` : ressemblance des notes, d'après les `rated` séries notées par les deux. */
data class Closeness(val percent: Int, val rated: Int)

/** « À deux ». `items` : prévus par les deux. `closeness` : `null` avec trop peu de séries notées en commun. */
data class Duo(val items: List<RecoItem>, val closeness: Closeness?)

/** Prévus par l'un et par l'autre. */
fun plannedByBoth(mine: List<RatedEntry>, theirs: List<RatedEntry>): List<Int> {
    val other = theirs.filter { it.status == ListStatus.PLANNING }.mapTo(HashSet()) { it.id }
    return mine.filter { it.status == ListStatus.PLANNING && it.id in other }.map { it.id }
}

fun closeness(mine: List<RatedEntry>, theirs: List<RatedEntry>): Closeness? {
    val other = theirs.associate { it.id to it.score }
    val gaps = mine.mapNotNull { entry -> entry.score?.let { score -> other[entry.id]?.let { abs(score - it) } } }
    if (gaps.size < MIN_RATED) return null
    return Closeness((100 - gaps.average() * PER_POINT).roundToInt().coerceAtLeast(0), gaps.size)
}
