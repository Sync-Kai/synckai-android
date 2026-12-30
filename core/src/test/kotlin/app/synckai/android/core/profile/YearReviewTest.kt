package app.synckai.android.core.profile

import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListStatus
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

class YearReviewTest {
    private val zone = ZoneId.of("Europe/Brussels")

    private fun anime(id: Int, year: Int?, score: Double = 0.0, status: ListStatus = ListStatus.COMPLETED, vararg genres: String) =
        YearEntry(id, "Série $id", null, status, score, episodes = 12, minutes = 24, genres.toList(), year?.let { PartialDate(it) })

    private fun seen(month: Int, day: Int, episode: Int) = Watched(
        Platform.PRIME, "KILL BLUE", Episode(1, episode, null), Confidence.SURE,
        LocalDateTime.of(2026, month, day, 21, 0).atZone(zone).toInstant().toEpochMilli(), ListSync(1, SyncResult.SAVED), minutes = 24.0,
    )

    @Test fun countsTheSeriesFinishedThatYear() {
        val review = listOf(
            anime(1, 2026, 8.0, genres = arrayOf("Drama", "Action")), anime(2, 2026, genres = arrayOf("Action")), anime(3, 2026, 9.5, ListStatus.REPEATING, "Drama"),
            anime(4, 2025, 10.0), anime(5, null, 10.0), anime(6, 2026, 7.0, ListStatus.DROPPED),
        ).review(2026, emptyList(), zone)
        assertEquals(listOf(3, 36, 36 * 24), listOf(review.series, review.episodes, review.minutes))
        assertEquals(listOf(3, 1, 2), review.best.map { it.id })
        assertEquals(8.75, review.mean!!, 0.0)
        assertEquals(listOf(GenreCount("Action", 2), GenreCount("Drama", 2)), review.genres)
        assertNull(review.bigDay)
    }

    @Test fun rememberTheBiggestDay() {
        val history = List(4) { seen(3, 14, it) } + List(2) { seen(5, 1, it) }
        assertEquals(BigDay(LocalDate.of(2026, 3, 14), 4), emptyList<YearEntry>().review(2026, history, zone).bigDay)
        assertNull(emptyList<YearEntry>().review(2025, history, zone).bigDay)
        assertNull(emptyList<YearEntry>().review(2026, history.takeLast(2), zone).bigDay)
    }

    @Test fun nothingFinished() {
        val review = listOf(anime(1, 2025)).review(2026, emptyList(), zone)
        assertEquals(0, review.series)
        assertNull(review.mean)
    }

    @Test fun theYearEndsInDecember() =
        assertEquals(listOf(2025, 2026, 2026), listOf("2026-11-30", "2026-12-01", "2027-01-15").map { reviewYear(LocalDate.parse(it)) })
}
