package app.synckai.android.core.sync

import app.synckai.android.core.matching.pick
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.with
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import app.synckai.android.core.tracking.record
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val SINCE = 1_000L

class WatchedSyncTest {
    private val entry = EntryChoice(10, "Fiche", "TV", 12, 2024, 3)
    private val watched = Watched(Platform.DISNEY, "Série", Episode(1, 3, null), Confidence.SURE, SINCE)
    private val known: EntryAnswers = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.DISNEY, "Série", 1, 3, entry, emptyList()))

    /** Sans une série, une fiche et une date sûres, rien ne part sans la personne. */
    @Test fun onlySureEpisodesLeaveAlone() {
        assertEquals(SendState.READY, watched.sendState(known, SINCE))
        assertEquals("sans fiche", SendState.NO_ENTRY, watched.sendState(emptyMap(), SINCE))
        assertEquals("sans fiche, même confirmé", SendState.NO_ENTRY, watched.copy(confirmedAt = SINCE).sendState(emptyMap(), SINCE))
        for (doubtful in listOf(watched.copy(confidence = Confidence.TO_CONFIRM), watched.copy(at = SINCE - 1))) {
            assertEquals(SendState.TO_CONFIRM, doubtful.sendState(known, SINCE))
            assertEquals(SendState.READY, doubtful.copy(confirmedAt = SINCE).sendState(known, SINCE))
        }
    }

    @Test fun anEpisodeIsSentOnce() {
        val sent = watched.copy(sync = ListSync(10, SyncResult.SAVED))
        assertEquals(SendState.DONE, sent.sendState(known, SINCE))
        assertEquals(SendState.DONE, sent.copy(confirmedAt = SINCE).sendState(known, SINCE))
        assertEquals("fiche oubliée depuis", SendState.DONE, sent.sendState(emptyMap(), SINCE))
        val other = known.with(EntryAnswer(Platform.DISNEY, "Série", 1, 3, entry.copy(id = 11), emptyList(), byUser = true))
        assertEquals("autre fiche choisie", SendState.READY, sent.sendState(other, SINCE))
        val asked = watched.copy(sync = ListSync(10, SyncResult.ASK))
        assertEquals(SendState.TO_CONFIRM, asked.sendState(known, SINCE))
        assertEquals(SendState.READY, asked.copy(confirmedAt = SINCE).sendState(known, SINCE))
    }

    /** Une règle posée sur l'épisode 15 ne renvoie pas les précédents, déjà partis vers l'autre fiche ; ceux qui attendaient suivent. */
    @Test fun aRuleDoesNotRewriteThePast() {
        val rule = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.DISNEY, "Série", 1, 15, null, emptyList()).pick(entry.copy(id = 11, progress = 3)))
        fun state(number: Int, sync: ListSync?) = watched.copy(episode = Episode(1, number, null), sync = sync).sendState(rule, SINCE)
        val sent = ListSync(10, SyncResult.SAVED, 12)
        assertEquals(listOf(SendState.DONE, SendState.DONE, SendState.READY, SendState.DONE), listOf(13, 14, 15, 16).map { state(it, sent) })
        assertEquals(listOf(SendState.NO_ENTRY, SendState.READY, SendState.READY), listOf(12, 14, 16).map { state(it, null) })
    }

    @Test fun oldestFirst() {
        val next = watched.copy(episode = Episode(1, 4, null), at = SINCE + 1)
        assertEquals(watched to entry, listOf(next, watched).nextToSend(known, SINCE))
        assertNull(listOf(watched.copy(sync = ListSync(10, SyncResult.SAVED))).nextToSend(known, SINCE))
    }

    /** Une série mieux reconnue après l'envoi ne fait pas repartir l'épisode. */
    @Test fun aBetterProofKeepsTheResult() {
        val sent = watched.copy(confidence = Confidence.TO_CONFIRM, confirmedAt = SINCE, sync = ListSync(10, SyncResult.SAVED))
        assertEquals(listOf(sent.copy(confidence = Confidence.SURE)), listOf(sent).record(watched.copy(at = SINCE + 5)))
    }

    /** MyAnimeList suit ses propres dates : rien d'avant sa connexion ne part, même demandé alors pour AniList. */
    @Test fun eachServiceHasItsOwnState() {
        val sent = watched.copy(confirmedAt = SINCE, sync = ListSync(10, SyncResult.SAVED))
        assertEquals(SendState.READY, sent.onMal().sendState(known, SINCE))
        assertEquals("connecté après", SendState.TO_CONFIRM, sent.onMal().sendState(known, SINCE + 1))
        assertEquals("redemandé depuis", SendState.READY, sent.copy(confirmedAt = SINCE + 1).onMal().sendState(known, SINCE + 1))
        assertEquals("absente de MyAnimeList", SendState.DONE, sent.copy(mal = ListSync(10, SyncResult.NOT_LISTED)).onMal().sendState(known, SINCE))
        assertEquals("l'envoi vers AniList reste à faire", SendState.READY, watched.copy(mal = ListSync(10, SyncResult.SAVED)).sendState(known, SINCE))
    }
}
