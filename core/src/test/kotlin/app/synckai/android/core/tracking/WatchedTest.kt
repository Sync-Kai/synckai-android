package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

private const val DAY = 24 * 3_600_000L

class WatchedTest {
    private val partners = Episode(null, 181, "Partenaires")
    private val proposed = Watched(Platform.CRUNCHYROLL, "Black Clover", partners, Confidence.TO_CONFIRM, 1_000)

    @Test fun betterKnownViewingReplacesTheOldOne() {
        val unknown = proposed.copy(series = null, episode = Episode(null, null, "Partenaires"), confidence = Confidence.UNKNOWN)
        val sure = proposed.copy(confidence = Confidence.SURE, at = 5_000)
        assertEquals(listOf(sure.copy(at = 1_000)), listOf(unknown).record(sure))
        assertEquals("jamais l'inverse", listOf(sure), listOf(sure).record(unknown.copy(at = 6_000)))
    }

    @Test fun otherViewingsAreKept() {
        val again = proposed.copy(at = 1_000 + DAY)
        val otherSeries = proposed.copy(series = "Autre", at = 2_000)
        assertEquals(listOf(again, proposed), listOf(proposed).record(again))
        assertEquals(listOf(otherSeries, proposed), listOf(proposed).record(otherSeries))
        assertEquals(200, (1..250).fold(emptyList<Watched>()) { all, n -> all.record(proposed.copy(episode = Episode(1, n, null))) }.size)
    }

    @Test fun confirmedAfterwards() {
        val proof = Verdict.Sure("Black Clover", partners, Reason.CHECKED_CHAIN)
        assertEquals(Confidence.SURE, listOf(proposed).confirm(Platform.CRUNCHYROLL, proof, 2_000).single().confidence)
        assertEquals("jamais terminé", emptyList<Watched>(), emptyList<Watched>().confirm(Platform.CRUNCHYROLL, proof, 2_000))
    }

    @Test fun confirmedAfterwardsKeepsTheDuration() {
        val proof = Verdict.Sure("Black Clover", partners, Reason.CHECKED_CHAIN)
        assertEquals(24.0, listOf(proposed.copy(minutes = 24.0)).confirm(Platform.CRUNCHYROLL, proof, 2_000).single().minutes!!, 0.0)
    }

    @Test fun sameTitleInAnotherSeason() {
        val first = proposed.copy(episode = Episode(1, 1, "Épisode 1"))
        val second = proposed.copy(episode = Episode(2, 1, "Épisode 1"), at = 2_000)
        assertEquals(listOf(second, first), listOf(first).record(second))
    }
}
