package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DuoTest {
    private fun planned(vararg ids: Int) = ids.map { RatedEntry(it, ListStatus.PLANNING, null) }
    private fun rated(vararg scores: Double?) = scores.mapIndexed { index, score -> RatedEntry(100 + index, ListStatus.COMPLETED, score) }

    @Test fun plannedOnBothSides() {
        assertEquals(listOf(3, 2), plannedByBoth(planned(3, 1, 2) + rated(8.0), planned(2, 3, 9)))
        assertEquals("terminé chez l'autre", emptyList<Int>(), plannedByBoth(planned(100), rated(8.0)))
    }

    /** Vu sur l'appareil : la saison 2 d'un anime que l'autre n'a pas commencé était proposée. */
    @Test fun noSequelOfWhatOneHasNotSeen() {
        fun card(id: Int, vararg prequels: Int, adult: Boolean = false) = Candidate(RecoCard(id, "Anime $id"), adult = adult, prequels = prequels.toList())
        val seen = { id: Int, status: ListStatus -> RatedEntry(id, status, null) }
        val mine = planned(1, 2, 3, 4, 5, 6) + seen(10, ListStatus.COMPLETED) + seen(11, ListStatus.COMPLETED) + seen(12, ListStatus.COMPLETED)
        val theirs = planned(1, 2, 3, 4, 5, 6) + seen(10, ListStatus.REPEATING) + seen(11, ListStatus.CURRENT)
        val cards = listOf(card(1), card(2, 10), card(3, 11), card(4, 12), card(5, 1), card(6, adult = true))
        assertEquals("vu des deux côtés ; en cours, jamais commencé ou seulement prévu : écarté", listOf(1, 2), cards.watchableBy(mine, theirs).map { it.card.id })
    }

    @Test fun howCloseTheScoresAre() {
        assertEquals(Closeness(100, 5), closeness(rated(8.0, 7.0, 9.0, 5.0, 6.0), rated(8.0, 7.0, 9.0, 5.0, 6.0)))
        assertEquals("un point d'écart en moyenne", Closeness(80, 5), closeness(rated(8.0, 7.0, 9.0, 5.0, 6.0), rated(7.0, 8.0, 8.0, 6.0, 5.0)))
        assertEquals("jamais sous zéro", Closeness(0, 5), closeness(rated(10.0, 10.0, 10.0, 10.0, 10.0), rated(1.0, 1.0, 1.0, 1.0, 1.0)))
        assertNull("sans note d'un côté, la série ne compte pas", closeness(rated(8.0, 7.0, 9.0, 5.0, 6.0), rated(8.0, null, 9.0, 5.0, 6.0)))
    }
}
