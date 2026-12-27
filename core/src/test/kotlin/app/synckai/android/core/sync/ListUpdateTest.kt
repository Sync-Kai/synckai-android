package app.synckai.android.core.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class ListUpdateTest {
    private fun decide(entry: ListEntry?, progress: Int, episodes: Int? = 12, confirmed: Boolean = false) = decideListUpdate(entry, progress, episodes, confirmed)

    @Test fun progressOnlyMovesForward() {
        assertEquals(ListUpdate.Write(1, ListStatus.CURRENT), decide(null, 1))
        assertEquals(ListUpdate.Write(6, ListStatus.CURRENT), decide(ListEntry(ListStatus.PLANNING, 5), 6))
        assertEquals(ListUpdate.AlreadyThere, decide(ListEntry(ListStatus.CURRENT, 5), 5))
        assertEquals(ListUpdate.AlreadyThere, decide(ListEntry(ListStatus.CURRENT, 5), 3, confirmed = true))
    }

    @Test fun lastEpisodeCompletesTheSeries() {
        assertEquals(ListUpdate.Write(12, ListStatus.COMPLETED), decide(ListEntry(ListStatus.CURRENT, 11), 12))
        assertEquals("total inconnu", ListUpdate.Write(12, ListStatus.CURRENT), decide(ListEntry(ListStatus.CURRENT, 11), 12, episodes = null))
        assertEquals("terminée", ListUpdate.AlreadyThere, decide(ListEntry(ListStatus.COMPLETED, 0), 12, confirmed = true))
    }

    @Test fun rewatching() {
        assertEquals(ListUpdate.Write(4, ListStatus.REPEATING), decide(ListEntry(ListStatus.REPEATING, 3, 1), 4))
        assertEquals(ListUpdate.Write(12, ListStatus.COMPLETED, 2), decide(ListEntry(ListStatus.REPEATING, 11, 1), 12))
    }

    /** Un saut direct au dernier épisode terminerait la série d'un coup. */
    @Test fun aJumpToTheFinaleIsAsked() {
        assertEquals(ListUpdate.Ask, decide(null, 24, episodes = 24))
        assertEquals(ListUpdate.Write(24, ListStatus.COMPLETED), decide(null, 24, episodes = 24, confirmed = true))
        assertEquals(ListUpdate.Write(12, ListStatus.COMPLETED), decide(null, 12))
    }

    @Test fun anEpisodeBeyondTheEntryIsAsked() {
        assertEquals(ListUpdate.Ask, decide(ListEntry(ListStatus.CURRENT, 12), 13))
    }

    @Test fun asksForTheScoreOfAFinishedSeries() {
        fun asks(entry: ListEntry?, progress: Int) = (decideListUpdate(entry, progress, 12, false) as ListUpdate.Write).asksForScore(entry)
        assertEquals(true, asks(ListEntry(ListStatus.CURRENT, 11), 12))
        assertEquals("déjà notée", false, asks(ListEntry(ListStatus.REPEATING, 11, score = 8.5), 12))
        assertEquals("pas finie", false, asks(ListEntry(ListStatus.CURRENT, 5), 6))
    }
}
