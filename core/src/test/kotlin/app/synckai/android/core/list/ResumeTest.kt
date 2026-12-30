package app.synckai.android.core.list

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

private const val NOW = 1_798_340_000_000L
private const val DAY = 86_400_000L

class ResumeTest {
    private val series = Series(1, "Rail 9", progress = 7, episodes = 12, airing = AiringStatus.FINISHED, updatedAt = NOW - 36 * DAY)

    private fun watched(number: Int, daysAgo: Int, result: SyncResult = SyncResult.SAVED, mediaId: Int = 1) =
        Watched(Platform.NETFLIX, "Rail 9", Episode(1, number, "Titre $number"), Confidence.SURE, NOW - daysAgo * DAY, ListSync(mediaId, result, number))

    @Test fun lastEpisodesAndNext() {
        val resume = series.resume(NOW, listOf(watched(7, 36), watched(6, 38), watched(5, 39)))
        assertEquals(Resume(5, listOf(SeenEpisode(6, "Titre 6", NOW - 38 * DAY), SeenEpisode(7, "Titre 7", NOW - 36 * DAY)), 8, Platform.NETFLIX), resume)
    }

    @Test fun withoutHistory() {
        assertEquals(Resume(5, listOf(SeenEpisode(6), SeenEpisode(7)), 8, null), series.resume(NOW, listOf(watched(7, 36, mediaId = 2))))
        assertEquals(listOf(SeenEpisode(1)), series.copy(progress = 1).resume(NOW, emptyList())?.seen)
        assertEquals(emptyList<SeenEpisode>(), series.copy(progress = 0).resume(NOW, emptyList())?.seen)
    }

    @Test fun onlyAfterThreeWeeks() {
        assertNull(series.copy(updatedAt = NOW - 21 * DAY).resume(NOW, emptyList()))
        assertEquals(3, series.copy(updatedAt = NOW - 21 * DAY - 1).resume(NOW, emptyList())?.weeks)
        assertNull("vu depuis, la liste n'est pas encore relue", series.resume(NOW, listOf(watched(7, 2))))
        assertEquals("un épisode à confirmer ne compte pas", 5, series.resume(NOW, listOf(watched(8, 2, SyncResult.ASK)))?.weeks)
    }

    @Test fun nothingToResume() {
        assertNull("tout est vu", series.copy(progress = 12).resume(NOW, emptyList()))
        assertNull("à jour", series.copy(airing = AiringStatus.RELEASING, next = NextEpisode(8, NOW + DAY)).resume(NOW, emptyList()))
        assertNull("en pause", series.copy(status = ListStatus.PAUSED).resume(NOW, emptyList()))
        assertNull("un film", series.copy(progress = 0, episodes = 1).resume(NOW, emptyList()))
    }
}
