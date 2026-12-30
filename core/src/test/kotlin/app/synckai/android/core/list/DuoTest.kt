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

    @Test fun howCloseTheScoresAre() {
        assertEquals(Closeness(100, 5), closeness(rated(8.0, 7.0, 9.0, 5.0, 6.0), rated(8.0, 7.0, 9.0, 5.0, 6.0)))
        assertEquals("un point d'écart en moyenne", Closeness(80, 5), closeness(rated(8.0, 7.0, 9.0, 5.0, 6.0), rated(7.0, 8.0, 8.0, 6.0, 5.0)))
        assertEquals("jamais sous zéro", Closeness(0, 5), closeness(rated(10.0, 10.0, 10.0, 10.0, 10.0), rated(1.0, 1.0, 1.0, 1.0, 1.0)))
        assertNull("sans note d'un côté, la série ne compte pas", closeness(rated(8.0, 7.0, 9.0, 5.0, 6.0), rated(8.0, null, 9.0, 5.0, 6.0)))
    }
}
