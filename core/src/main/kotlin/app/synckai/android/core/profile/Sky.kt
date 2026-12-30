package app.synckai.android.core.profile

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val MAX_CONSTELLATIONS = 6
private const val MAX_STARS = 8

/** Deux étoiles et leur trait : moins que cela ne dessine rien. */
private const val MIN_STARS = 2
private val TURN = PI * (3 - sqrt(5.0))

/** `x`, `y` : place dans sa constellation, de 0 à 1. `size` : de 0, la note la plus basse du ciel, à 1, la plus haute. */
data class Star(val anime: YearEntry, val x: Float, val y: Float, val size: Float)

/** Animes terminés d'un même genre. `links` : étoiles reliées, par leur rang. */
data class Constellation(val genre: String, val stars: List<Star>, val links: List<Pair<Int, Int>>)

/** « Ton ciel » : les genres les plus vus, chacun avec ses animes les mieux notés. Un anime ne brille qu'une fois. Le même ciel à chaque ouverture. */
fun List<YearEntry>.sky(): List<Constellation> {
    val done = finished()
    val genres = done.flatMap { it.genres }.groupingBy { it }.eachCount().toList().sortedWith(compareBy({ -it.second }, { it.first })).take(MAX_CONSTELLATIONS).map { it.first }
    val groups = genres.associateWith { mutableListOf<YearEntry>() }
    // Le genre le moins servi d'abord : sinon « Comédie » prendrait tout
    done.sortedWith(compareByDescending(YearEntry::score).thenBy { it.id }).forEach { anime ->
        genres.filter { it in anime.genres }.minByOrNull { groups.getValue(it).size }?.let { groups.getValue(it).takeIf { group -> group.size < MAX_STARS }?.add(anime) }
    }
    val shown = groups.filterValues { it.size >= MIN_STARS }
    // Les mieux notées brillent seules : de 7 à 10, elles auraient presque toutes la même taille
    val scores = shown.values.flatten().map { it.score }.filter { it > 0 }
    val low = scores.minOrNull() ?: 0.0
    val high = scores.maxOrNull() ?: 0.0
    return shown.map { (genre, animes) -> constellation(genre, animes) { if (it <= 0) 0.2f else if (high == low) 0.6f else ((it - low) / (high - low)).toFloat() } }
}

private fun constellation(genre: String, animes: List<YearEntry>, size: (Double) -> Float): Constellation {
    val random = Random(animes.first().id)
    val start = random.nextDouble() * 2 * PI
    // En spirale : bien réparties, jamais l'une sur l'autre
    val stars = animes.mapIndexed { index, anime ->
        val far = 0.46 * sqrt((index + 0.5) / animes.size)
        val turn = start + index * TURN + random.nextDouble(-0.2, 0.2)
        Star(anime, (0.5 + far * cos(turn)).toFloat(), (0.5 + far * sin(turn)).toFloat(), size(anime.score))
    }
    return Constellation(genre, stars, stars.links())
}

/** Chaque étoile rejoint la plus proche déjà reliée : un seul tracé, sans boucle. */
private fun List<Star>.links(): List<Pair<Int, Int>> {
    val linked = mutableListOf(0)
    val left = (1..lastIndex).toMutableList()
    return buildList {
        while (left.isNotEmpty()) {
            val (from, to) = linked.flatMap { a -> left.map { a to it } }.minBy { (a, b) -> hypot(this@links[a].x - this@links[b].x, this@links[a].y - this@links[b].y) }
            add(from to to)
            linked += to
            left -= to
        }
    }
}
