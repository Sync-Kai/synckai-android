package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class AnimeListsTest {
    private fun anime(id: Int, title: String, score: Double = 0.0) = ListAnime(id, title, score = score)

    @Test fun customListsComeFirstInTheOrderOfAniList() {
        val lists = listOf(
            AnimeList(ListStatus.COMPLETED, animes = listOf(anime(1, "B", 8.0))),
            AnimeList(ListStatus.COMPLETED, animes = listOf(anime(2, "A", 9.0), anime(3, "C", 8.0), anime(4, "a", 8.0))),
            AnimeList(name = "S", animes = listOf(anime(2, "A", 9.0))),
            AnimeList(ListStatus.CURRENT, animes = listOf(anime(5, "D"))),
        ).arranged(listOf("S+", "S"), String.CASE_INSENSITIVE_ORDER::compare)
        assertEquals("une liste vide reste visible", listOf("custom/S+", "custom/S", "status/CURRENT", "status/COMPLETED"), lists.map { it.key })
        assertEquals("les mieux notés, puis par titre", listOf(2, 4, 1, 3), lists.last().animes.map { it.id })
        assertEquals(emptyList<ListAnime>(), lists.first().animes)
    }

    @Test fun onlyTheTickedListsMove() {
        val before = OwnEntry(ListStatus.COMPLETED, 12, lists = setOf("A", "B"))
        val after = before.copy(lists = setOf("B", "C", "supprimée"))
        // Entre-temps, sur le site : retirée de B, ajoutée à D ; « supprimée » n'existe plus
        val there = mapOf("A" to true, "B" to false, "C" to false, "D" to true)
        assertEquals(listOf("C", "D"), after.listsFor(before, there))
    }

    @Test fun sortsAndGenres() {
        val animes = listOf(
            anime(1, "D", 9.0).copy(minutes = 24, episodes = 12, average = 80, added = 10, genres = listOf("Drama", "Comedy")),
            anime(2, "B").copy(minutes = 100, episodes = 1, added = 30, genres = listOf("Drama")),
            anime(3, "C").copy(minutes = 24, average = 90, added = 20),
            anime(4, "A"),
        )
        fun order(sort: ListSort, pinned: Set<Int> = emptySet()) = animes.sortedBy(sort, pinned, String::compareTo).map { it.id }
        assertEquals(listOf(2, 3, 1, 4), order(ListSort.ADDED))
        assertEquals("durée inconnue à la fin", listOf(2, 1, 3, 4), order(ListSort.SHORTEST))
        assertEquals(listOf(3, 1, 2, 4), order(ListSort.AVERAGE))
        assertEquals(listOf(4, 2, 3, 1), order(ListSort.TITLE))
        assertEquals("à voir en premier", listOf(3, 4, 1, 2), order(ListSort.SCORE, setOf(4, 3)))
        assertEquals(mapOf("Drama" to 2, "Comedy" to 1), animes.genres())
        assertEquals(ListSort.entries, animes.sorts())
        assertEquals("comme sur MyAnimeList", listOf(ListSort.SCORE, ListSort.TITLE), animes.takeLast(1).sorts())
    }

    @Test fun whatIsMissing() {
        val lists = listOf(
            AnimeList(ListStatus.COMPLETED, animes = listOf(anime(1, "A", 8.0), anime(2, "B").copy(dated = false), anime(3, "C"), anime(4, "D", 9.0).copy(dated = false))),
            AnimeList(ListStatus.CURRENT, animes = listOf(anime(5, "E"))),
        )
        assertEquals(listOf(2, 3), lists.missing(Gap.SCORE, emptySet()).map { it.id })
        assertEquals("laissée de côté", listOf(4), lists.missing(Gap.DATE, setOf(2)).map { it.id })
        assertEquals(listOf(3), lists.amended(2) { it.copy(score = 7.0) }.missing(Gap.SCORE, emptySet()).map { it.id })
    }
}
