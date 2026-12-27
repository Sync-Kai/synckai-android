package app.synckai.android.core.profile

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class SyncHistoryTest {
    private val zone = ZoneId.of("Europe/Brussels")
    private val today = LocalDate.of(2026, 12, 27)

    private fun seen(month: Int, day: Int, result: SyncResult? = SyncResult.SAVED) = Watched(
        Platform.PRIME, "KILL BLUE", Episode(1, day, null), Confidence.SURE,
        LocalDateTime.of(2026, month, day, 0, 10).atZone(zone).toInstant().toEpochMilli(), result?.let { ListSync(1, it) }, minutes = 24.0,
    )

    // Le 28 novembre à minuit dix est encore le 27 en temps universel
    private val history = listOf(seen(12, 27), seen(12, 27), seen(12, 20), seen(11, 28), seen(12, 26, null), seen(12, 26, SyncResult.ALREADY_THERE))

    @Test fun countsWhatWasSaved() {
        val week = history.syncHistory(HistoryPeriod.WEEK, today, zone)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 2), week.bars.map { it.episodes })
        assertEquals(48.0, week.minutes, 0.0)
        assertNull("l'historique remonte plus loin", week.since)
        val month = history.syncHistory(HistoryPeriod.MONTH, today, zone)
        assertEquals(30, month.bars.size)
        assertEquals(LocalDate.of(2026, 11, 28), month.bars.first().start)
        assertEquals(4, month.episodes)
    }

    @Test fun longPeriodsAreByMonth() {
        val year = history.syncHistory(HistoryPeriod.YEAR, today, zone)
        assertEquals(LocalDate.of(2026, 1, 1), year.bars.first().start)
        assertEquals(listOf(1, 3), year.bars.takeLast(2).map { it.episodes })
        assertEquals(LocalDate.of(2026, 11, 28), year.since)
        assertEquals(listOf(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1)), history.syncHistory(HistoryPeriod.ALL, today, zone).bars.map { it.start })
    }

    @Test fun nothingYet() {
        assertEquals(SyncHistory(emptyList(), false, today), emptyList<Watched>().syncHistory(HistoryPeriod.ALL, today, zone))
        assertEquals(0, emptyList<Watched>().syncHistory(HistoryPeriod.WEEK, today, zone).episodes)
    }
}
