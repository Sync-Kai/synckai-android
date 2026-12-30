package app.synckai.android.core.sync

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import app.synckai.android.core.tracking.confirm
import app.synckai.android.core.tracking.record
import app.synckai.android.core.tracking.toWatched
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val SINCE = 1_000L

class WhyTest {
    private val episode = Episode(1, 5, null)
    private val sure = Verdict.Sure("Rail 9", episode, Reason.PLAYER_SCREEN).toWatched(Platform.CRUNCHYROLL, SINCE)!!
    private val counted = Verdict.Proposed("Rail 9", episode, Reason.QUEUE_CHAIN).toWatched(Platform.CRUNCHYROLL, SINCE)!!

    @Test fun conclusions() {
        assertEquals(Conclusion.SURE, sure.conclusion(null, finished = true))
        assertEquals("vu avant la connexion : Kai n'en doute pas", Conclusion.SURE, sure.conclusion(Doubt.OLD, finished = true))
        assertEquals("la fiche n'est pas certaine", Conclusion.DOUBT, sure.conclusion(Doubt.ENTRY, finished = true))
        assertEquals(Conclusion.DOUBT, counted.conclusion(Doubt.EPISODE, finished = true))
        assertEquals("la personne a tranché", Conclusion.CONFIRMED, counted.copy(confirmedAt = SINCE).conclusion(null, finished = true))
        assertEquals(Conclusion.UNFINISHED, sure.conclusion(null, finished = false))
    }

    @Test fun proofs() {
        fun Watched.both() = seriesProof() to numberProof()
        assertEquals(Proof.CHECKED to Proof.CHECKED, sure.both())
        assertEquals(Proof.DOUBTFUL to Proof.DOUBTFUL, counted.both())
        fun proposed(reason: Reason) = Verdict.Proposed("Rail 9", episode, reason).toWatched(Platform.PRIME, SINCE)!!.both()
        assertEquals("sa page nomme la série, pas l'épisode lancé", Proof.CHECKED to Proof.DOUBTFUL, proposed(Reason.FINISHED_BUTTON))
        assertEquals("Netflix annonce le numéro, pas la série", Proof.DOUBTFUL to Proof.CHECKED, proposed(Reason.NEXT_NUMBER))
        assertEquals(Proof.MISSING to Proof.CHECKED, Verdict.Unknown(episode, Reason.NO_SERIES).toWatched(Platform.NETFLIX, SINCE)!!.both())
        assertEquals(Proof.MISSING to Proof.MISSING, Verdict.Unknown(Episode(null, null, "Titre"), Reason.NO_SERIES).toWatched(Platform.CRUNCHYROLL, SINCE)!!.both())
    }

    /** Enregistré avant cette version : rien n'est inventé. */
    @Test fun olderEpisodes() {
        val old = Watched(Platform.CRUNCHYROLL, "Rail 9", episode, Confidence.SURE, SINCE)
        assertNull(old.proof)
        assertEquals(Proof.UNKNOWN to Proof.UNKNOWN, old.seriesProof() to old.numberProof())
    }

    @Test fun aBetterProofReplacesTheOldOne() {
        val before = listOf(counted.copy(percent = 85))
        val after = before.record(sure.copy(at = SINCE + 60, percent = 92)).single()
        assertEquals(Triple(Reason.PLAYER_SCREEN, 85, SINCE), Triple(after.proof, after.percent, after.at))
        assertEquals(Reason.CHECKED_CHAIN, before.confirm(Platform.CRUNCHYROLL, Verdict.Sure("Rail 9", episode, Reason.CHECKED_CHAIN), SINCE + 60).single().proof)
    }

    @Test fun whatEachAccountReceived() {
        fun sent(at: Long, sentAt: Long?, result: SyncResult = SyncResult.SAVED) = sure.copy(at = at, sync = ListSync(10, result, 5, at = sentAt))
        val all = listOf(sent(SINCE + 5, SINCE + 90, SyncResult.ALREADY_THERE), sent(SINCE + 4, SINCE + 50), sent(SINCE + 3, null), sent(SINCE - 5, null))
        assertEquals(SINCE + 50, all.lastSent(SINCE))
        assertEquals("envoyé avant cette version : la date de l'épisode", SINCE + 3, all.drop(2).lastSent(SINCE))
        assertNull("vers le compte d'avant", all.takeLast(1).lastSent(SINCE))
    }
}
