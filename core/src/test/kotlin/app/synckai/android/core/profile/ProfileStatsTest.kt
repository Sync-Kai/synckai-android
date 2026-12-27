package app.synckai.android.core.profile

import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/** Mêmes cas que l'extension (`shared/profile-stats.test.ts`, `stats-screen.test.tsx`), avec des valeurs inventées. */
class ProfileStatsTest {
    @Test fun statusesInTheOrderOfTheExtension() {
        val counts = mapOf(ListStatus.PLANNING to 20, ListStatus.COMPLETED to 90, ListStatus.PAUSED to 0, ListStatus.CURRENT to 7)
        assertEquals(listOf(ListStatus.CURRENT to 7, ListStatus.COMPLETED to 90, ListStatus.PLANNING to 20), orderedStatuses(counts).toList())
    }

    @Test fun scoresOnTheWholeScale() {
        assertEquals(listOf(1 to 0, 2 to 0, 3 to 4, 4 to 0, 5 to 2), scoreColumns(mapOf(5.0 to 2, 3.0 to 4), ScoreFormat.POINT_5).toList())
        assertEquals(listOf(1 to 1, 2 to 0, 3 to 9), scoreColumns(mapOf(1.0 to 1, 3.0 to 9), ScoreFormat.POINT_3).toList())
        val ten = scoreColumns(mapOf(8.0 to 3, 10.0 to 1), ScoreFormat.POINT_10)
        assertEquals((1..10).toList(), ten.keys.toList())
        assertEquals(3, ten[8])
        assertEquals(1, ten[10])
        // AniList rend des paliers sur 100 : 65 est 6,5, rangé avec les 6
        val decimal = scoreColumns(mapOf(60.0 to 2, 65.0 to 4, 100.0 to 1), ScoreFormat.POINT_10_DECIMAL)
        assertEquals((1..10).toList(), decimal.keys.toList())
        assertEquals(6, decimal[6])
        assertEquals(1, decimal[10])
        // Paliers de 5 regroupés par 10, sans perdre les plus basses notes
        val hundred = scoreColumns(mapOf(5.0 to 1, 80.0 to 2, 85.0 to 3), ScoreFormat.POINT_100)
        assertEquals((10..100 step 10).toList(), hundred.keys.toList())
        assertEquals(1, hundred[10])
        assertEquals(5, hundred[80])
        assertEquals("aucune note : pas de bloc", emptyMap<Int, Int>(), scoreColumns(emptyMap(), ScoreFormat.POINT_10))
    }

    @Test fun decadesInOrder() {
        assertEquals(listOf(1990 to 1, 2010 to 5, 2020 to 7), decades(mapOf(2023 to 7, 2019 to 2, 1998 to 1, 2010 to 3)).toList())
    }

    @Test fun meanInTheFormatOfTheProfile() {
        val means = ScoreFormat.entries.map { meanIn(it, 76.24) }
        assertEquals(listOf(Mean(76.0, 100), Mean(7.6, 10), Mean(7.6, 10), Mean(3.8, 5), Mean(7.6, 10)), means)
    }

    @Test fun daysWatched() {
        assertEquals("une décimale sous 10 jours", 2.5, daysWatched(3_600), 0.0)
        assertEquals(1.1, daysWatched(1_600), 0.0)
        assertEquals(54.0, daysWatched(54 * 1440 + 600), 0.0)
    }
}
