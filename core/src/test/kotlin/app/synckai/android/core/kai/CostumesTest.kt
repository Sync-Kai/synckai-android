package app.synckai.android.core.kai

import app.synckai.android.core.list.AnimeTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CostumesTest {
    private fun on(date: String) = holidayOn(LocalDate.parse(date))

    @Test fun easterFollowsTheMoon() = assertEquals(
        listOf("2024-03-31", "2025-04-20", "2026-04-05", "2027-03-28", "2038-04-25"),
        listOf(2024, 2025, 2026, 2027, 2038).map { easter(it).toString() },
    )

    @Test fun everyHolidayHasItsDays() {
        assertEquals(listOf(Holiday.CHRISTMAS, Holiday.CHRISTMAS, Holiday.NEW_YEAR, Holiday.NEW_YEAR, null), listOf("2026-12-01", "2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02").map(::on))
        assertEquals(listOf(Holiday.KINGS, Holiday.VALENTINE, Holiday.HALLOWEEN), listOf("2027-01-06", "2027-02-14", "2027-10-31").map(::on))
        // Mardi gras 2027 : le 9 février
        assertEquals(listOf(null, Holiday.CARNIVAL, Holiday.CARNIVAL, null), listOf("2027-02-06", "2027-02-07", "2027-02-09", "2027-02-10").map(::on))
        assertNull(on("2027-05-12"))
    }

    @Test fun theShortestHolidayWins() {
        // Pâques tombe pendant les cerisiers en 2026, Tanabata pendant l'été
        assertEquals(listOf(Holiday.APRIL_FOOLS, Holiday.HANAMI, Holiday.EASTER, Holiday.EASTER, Holiday.HANAMI, null), listOf("2026-04-01", "2026-04-04", "2026-04-05", "2026-04-06", "2026-04-10", "2026-04-11").map(::on))
        assertEquals(listOf(Holiday.SUMMER, Holiday.TANABATA, Holiday.SUMMER), listOf("2026-07-06", "2026-07-07", "2026-08-31").map(::on))
    }

    @Test fun theMostTellingGenreDressesKai() {
        assertEquals(Costume.MECHA, costumeOf(listOf("Action", "Drama", "Mecha", "Sci-Fi")))
        assertEquals(Costume.FANTASY, costumeOf(listOf("Adventure", "Drama", "Fantasy")))
        assertEquals(Costume.COMEDY, costumeOf(listOf("Comedy")))
        assertNull(costumeOf(listOf("Ecchi")))
    }

    @Test fun cookingIsATag() {
        assertEquals(Costume.COOKING, costumeOf(listOf("Comedy"), listOf(AnimeTag("Food", 90))))
        assertEquals(Costume.COMEDY, costumeOf(listOf("Comedy"), listOf(AnimeTag("Food", 40))))
    }

    /** « École » décrit la moitié des séries : le volley en dit plus, même un peu moins marqué. */
    @Test fun theMostTellingThemeComesFirst() {
        val haikyuu = listOf(AnimeTag("Male Protagonist", 97), AnimeTag("School Club", 96), AnimeTag("Volleyball", 95), AnimeTag("School", 90))
        assertEquals(Costume.VOLLEYBALL, costumeOf(listOf("Comedy", "Drama", "Sports"), haikyuu))
        // March Comes in Like a Lion
        assertEquals(Costume.SHOGI, costumeOf(listOf("Drama", "Slice of Life"), listOf(AnimeTag("Rehabilitation", 91), AnimeTag("Shogi", 86))))
        // Classroom of the Elite : un trait de caractère ne passe pas devant le sujet
        assertEquals(Costume.SCHOOL, costumeOf(listOf("Drama"), listOf(AnimeTag("School", 96), AnimeTag("Kuudere", 78))))
        assertEquals(Costume.SCHOOL, costumeOf(listOf("Comedy"), listOf(AnimeTag("School", 90))))
        assertEquals(Costume.COMEDY, costumeOf(listOf("Comedy"), listOf(AnimeTag("School", 80), AnimeTag("Pirates", 60))))
        assertEquals(Costume.ROMANCE, costumeOf(listOf("Romance"), listOf(AnimeTag("Male Protagonist", 97))))
        assertEquals(Costume.HERO, costumeOf(listOf("Ecchi"), listOf(AnimeTag("Male Protagonist", 97))))
    }

    /** Pourcentages relevés sur AniList : loin derrière le sujet de la série, un thème parlant n'est qu'un détail. */
    @Test fun aDetailDoesNotHideTheSubject() {
        // Classroom of the Elite, 5 Centimeters per Second
        assertEquals(Costume.SCHOOL, costumeOf(listOf("Drama"), listOf(AnimeTag("School", 96), AnimeTag("Blackmail", 79))))
        assertEquals(Costume.COMINGOFAGE, costumeOf(listOf("Drama"), listOf(AnimeTag("Coming of Age", 91), AnimeTag("Denpa", 70))))
        // March Comes in Like a Lion
        assertEquals(Costume.SHOGI, costumeOf(listOf("Drama"), listOf(AnimeTag("Rehabilitation", 91), AnimeTag("Shogi", 86))))
    }

    @Test fun eachTagHasOneCostume() {
        val tags = Costume.entries.flatMap { it.tags }
        assertEquals(tags.distinct(), tags)
        assertEquals(emptyList<Costume>(), Costume.entries.filter { it.genre == null && it.tags.isEmpty() })
    }
}
