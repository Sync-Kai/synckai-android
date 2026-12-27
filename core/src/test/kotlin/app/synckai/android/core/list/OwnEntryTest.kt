package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnEntryTest {
    private val watching = OwnEntry(ListStatus.CURRENT, 5, score = 8.0)
    private val again = OwnEntry(ListStatus.REPEATING, 5, repeat = 1)

    @Test fun finishingCountsEveryEpisode() {
        assertEquals(watching.copy(status = ListStatus.COMPLETED, progress = 12), watching.with(ListStatus.COMPLETED, watching, 12))
        assertEquals("nombre inconnu", 5, watching.with(ListStatus.COMPLETED, watching, null).progress)
        assertEquals("les autres statuts gardent l'épisode", watching.copy(status = ListStatus.PAUSED), watching.with(ListStatus.PAUSED, watching, 12))
    }

    @Test fun aRewatchStartsOverAndCountsOnce() {
        val done = OwnEntry(ListStatus.COMPLETED, 12, repeat = 1)
        assertEquals(OwnEntry(ListStatus.REPEATING, 0, repeat = 1), done.with(ListStatus.REPEATING, done, 12))
        val finished = again.with(ListStatus.COMPLETED, again, 12)
        assertEquals(done.copy(repeat = 2), finished)
        assertEquals("hésiter n'en compte pas deux", finished, finished.with(ListStatus.REPEATING, again, 12).with(ListStatus.COMPLETED, again, 12))
    }

    @Test fun theLastEpisodeFinishesAndComingBackReopens() {
        val finished = again.at(12, again, 12)
        assertEquals(OwnEntry(ListStatus.COMPLETED, 12, repeat = 2), finished)
        assertEquals(again.copy(progress = 11), finished.at(11, again, 12))
        assertEquals("sans nombre d'épisodes", watching.copy(progress = 40), watching.at(40, watching, null))
        val planned = OwnEntry(ListStatus.PLANNING)
        assertEquals("un épisode vu", OwnEntry(ListStatus.CURRENT, 1), planned.at(1, planned, 12))
        val done = OwnEntry(ListStatus.COMPLETED, 12)
        assertEquals("déjà terminée : le statut reste au choix de la personne", ListStatus.COMPLETED, done.at(3, done, 12).status)
    }

    @Test fun onlyWhatChangedIsWritten() {
        val there = ListEntry(ListStatus.PAUSED, 7, 3)
        fun write(after: OwnEntry, episodes: Int? = 12) = after.update(watching, there, episodes)
        assertNull("note et dates seulement", write(watching.copy(score = 9.0, started = PartialDate(2026, 12, 1))))
        assertEquals("l'épisode de l'autre compte reste", ListUpdate.Write(7, ListStatus.DROPPED), write(watching.copy(status = ListStatus.DROPPED)))
        assertEquals("son statut aussi", ListUpdate.Write(4, ListStatus.PAUSED), write(watching.copy(progress = 4)))
        assertEquals(ListUpdate.Write(7, ListStatus.PAUSED, 2), write(watching.copy(repeat = 2)))
        assertEquals("jamais au-delà de sa fiche", ListUpdate.Write(11, ListStatus.COMPLETED), write(watching.copy(status = ListStatus.COMPLETED, progress = 12), 11))
    }

    @Test fun anotherDeviceMayHaveChangedTheList() {
        assertFalse(watching.isOutdated(ListEntry(ListStatus.CURRENT, 5, score = 80.0)))
        assertTrue(watching.isOutdated(ListEntry(ListStatus.CURRENT, 6)))
        assertTrue(watching.isOutdated(ListEntry(ListStatus.CURRENT, 5, 1)))
    }

    @Test fun writesTheDateAsMyAnimeList() {
        assertEquals(listOf("2026-02-05", "2026-12", "2026"), listOf(PartialDate(2026, 2, 5), PartialDate(2026, 12), PartialDate(2026)).map { it.toIso() })
    }
}
