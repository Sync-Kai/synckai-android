package app.synckai.android.core.profile

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuessTest {
    private fun anime(id: Int, title: String, status: ListStatus = ListStatus.COMPLETED, cover: String? = "https://x/$id.jpg", genres: List<String> = emptyList(), score: Double = 0.0) =
        YearEntry(id, title, cover, status, score, 12, 24, genres, null)

    private val list = listOf(anime(1, "Frieren"), anime(2, "Slime"), anime(3, "Slime 2"), anime(4, "Bocchi"), anime(5, "Dandadan"), anime(6, "En cours", ListStatus.CURRENT))

    @Test fun oneADay() {
        (1L..60L).forEach { day ->
            val guess = list.guess(day)!!
            assertEquals("la même toute la journée", guess, list.shuffled().guess(day))
            assertTrue(guess.anime in guess.choices.map { it.id })
            assertEquals("quatre titres, jamais deux saisons, jamais une série en cours", 4, guess.choices.map { it.title.substringBefore(' ') }.distinct().size)
            assertTrue(guess.choices.none { it.id == 6 })
        }
        assertTrue("pas toujours le même anime", (1L..60L).map { list.guess(it)!!.anime }.distinct().size > 2)
        assertNull("trop peu d'animes différents", list.take(4).guess(1))
        assertNull(emptyList<YearEntry>().guess(1))
    }

    @Test fun daysInARow() {
        fun GuessGame.win(day: Long) = on(day, list).let { it.answer(it.guess!!.anime) }
        val second = GuessGame().win(10).win(11)
        assertEquals(2, second.streakOn(11))
        assertEquals("on peut encore jouer aujourd'hui", 2, second.streakOn(12))
        assertEquals("un jour manqué", 0, second.streakOn(13))
        assertEquals(1, second.win(13).streakOn(13))
        assertEquals("trouvé une seule fois par jour", second, second.answer(second.guess!!.anime))
        assertEquals("la partie du jour est gardée", second, second.on(11, list))
    }

    @Test fun wrongAnswersAndHints() {
        val game = GuessGame().on(10, list)
        val wrong = game.guess!!.choices.first { it.id != game.guess.anime }.id
        val tried = game.answer(wrong).hint().hint().hint()
        assertEquals(setOf(wrong) to MAX_HINTS, tried.guess!!.tried to tried.guess.hints)
        assertEquals(0, tried.streakOn(10))
        assertTrue(tried.answer(tried.guess.anime).guess!!.won)
    }

    @Test fun constellations() {
        val many = (1..60).map { anime(it, "A$it", genres = if (it % 3 == 0) listOf("Comedy", "Drama") else listOf("Comedy"), score = (it % 10).toDouble()) } + anime(99, "Seul", genres = listOf("Sports"))
        val sky = many.sky()
        assertEquals("un seul anime ne fait pas une constellation", listOf("Comedy", "Drama"), sky.map { it.genre })
        val stars = sky.flatMap { it.stars }
        assertEquals("une étoile par anime", stars.size, stars.distinctBy { it.anime.id }.size)
        assertTrue(stars.all { it.x in 0f..1f && it.y in 0f..1f })
        sky.forEach { group ->
            assertEquals("toutes reliées, sans boucle", group.stars.size - 1, group.links.size)
            group.stars.forEachIndexed { index, star -> group.stars.drop(index + 1).forEach { assertTrue("assez loin pour le doigt", kotlin.math.hypot(star.x - it.x, star.y - it.y) > 0.15f) } }
        }
        assertEquals("de la note la plus basse à la plus haute", 0f to 1f, stars.filter { it.anime.score > 0 }.let { rated -> rated.minOf { it.size } to rated.maxOf { it.size } })
        assertEquals("rien pour adultes", emptyList<Constellation>() to null, many.map { it.copy(adult = true) }.let { it.sky() to it.guess(1) })
        assertEquals("le même ciel", sky, many.shuffled().sky())
        assertNotNull(sky)
        assertEquals(emptyList<Constellation>(), emptyList<YearEntry>().sky())
    }
}
