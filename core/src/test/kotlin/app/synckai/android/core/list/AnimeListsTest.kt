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
}
