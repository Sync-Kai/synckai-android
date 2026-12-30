package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {
    private val minute = 60_000L
    private fun watched(number: Int, at: Long, series: String = "Railgun") = Watched(Platform.CRUNCHYROLL, series, Episode(null, number, null), Confidence.SURE, at * minute)
    private fun List<Watched>.rank(number: Int, now: Long) = inARow(Platform.CRUNCHYROLL, "Railgun", Episode(null, number, null), now * minute)

    @Test fun thirdInARow() {
        val history = listOf(watched(9, 1025), watched(8, 1000), watched(3, 990, "Frieren"), watched(7, 975))
        assertEquals(3, history.rank(10, 1030))
        // Au générique, le dixième vient d'être ajouté
        assertEquals(3, (listOf(watched(10, 1050)) + history).rank(10, 1051))
        assertEquals(1, emptyList<Watched>().rank(10, 1030))
    }

    @Test fun aLongBreakStartsAgain() {
        assertEquals(1, listOf(watched(9, 1000), watched(8, 975)).rank(10, 1200))
        assertEquals(2, listOf(watched(9, 1000), watched(8, 800)).rank(10, 1020))
    }

    @Test fun nothingToCount() = assertEquals(1, listOf(watched(9, 1000)).inARow(Platform.CRUNCHYROLL, "Railgun", null, 1001 * minute))
}
