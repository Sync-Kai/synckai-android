package app.synckai.android.core.profile

import app.synckai.android.core.sync.ListStatus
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

/** `x`, `y` : place dans sa constellation, de 0 à 1. `size` : de 0 à 1, d'après la note. */
data class Star(val anime: YearEntry, val x: Float, val y: Float, val size: Float)

/** Animes terminés d'un même genre. `links` : étoiles reliées, par leur rang. */
data class Constellation(val genre: String, val stars: List<Star>, val links: List<Pair<Int, Int>>)

/** « Ton ciel » : les genres les plus vus, chacun avec ses animes les mieux notés. Un anime ne brille qu'une fois. Le même ciel à chaque ouverture. */
fun List<YearEntry>.sky(): List<Constellation> {
    val done = filter { it.status == ListStatus.COMPLETED || it.status == ListStatus.REPEATING }
    val genres = done.flatMap { it.genres }.groupingBy { it }.eachCount().toList().sortedWith(compareBy({ -it.second }, { it.first })).take(MAX_CONSTELLATIONS).map { it.first }
    val groups = genres.associateWith { mutableListOf<YearEntry>() }
    // Le genre le moins servi d'abord : sinon « Comédie » prendrait tout
    done.sortedWith(compareByDescending(YearEntry::score).thenBy { it.id }).forEach { anime ->
        genres.filter { it in anime.genres }.minByOrNull { groups.getValue(it).size }?.let { groups.getValue(it).takeIf { group -> group.size < MAX_STARS }?.add(anime) }
    }
    return groups.filterValues { it.size >= MIN_STARS }.map { (genre, animes) -> constellation(genre, animes) }
}

private fun constellation(genre: String, animes: List<YearEntry>): Constellation {
    val random = Random(animes.first().id)
    val start = random.nextDouble() * 2 * PI
    // En spirale : bien réparties, jamais l'une sur l'autre
    val stars = animes.mapIndexed { index, anime ->
        val far = 0.46 * sqrt((index + 0.5) / animes.size)
        val turn = start + index * TURN + random.nextDouble(-0.2, 0.2)
        Star(anime, (0.5 + far * cos(turn)).toFloat(), (0.5 + far * sin(turn)).toFloat(), if (anime.score > 0) (anime.score / 10).toFloat().coerceIn(0f, 1f) else 0.4f)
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
