package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val HOUR = 3_600_000L
private const val NOW = 1_000 * HOUR

class UnfinishedTest {
    private fun playing(number: Int, percent: Int, playing: Boolean = true) =
        NowPlaying(Platform.NETFLIX, Verdict.Sure("Marée haute", Episode(1, number, null), Reason.TAPPED_CARD), playing, percent * 10_000L, 1_000_000)
    private fun stopped(number: Int, percent: Int, at: Long = NOW) = leftBehind(playing(number, percent), null, at)!!

    @Test fun howFar() {
        assertEquals(71, playing(8, 71).percent)
        assertEquals("le rappel arrive parfois juste avant", 85, NowPlaying(Platform.NETFLIX, playing(1, 1).verdict, true, 1_223_999, 1_440_000).percent)
        assertNull(playing(8, 71).copy(durationMs = null).percent)
    }

    @Test fun leftWhenTheReadingStops() {
        val left = stopped(8, 71)
        assertEquals(listOf("Marée haute", 71, Reason.TAPPED_CARD), listOf(left.series, left.percent, left.proof))
        assertEquals("en pause", 72, leftBehind(playing(8, 71), playing(8, 72, playing = false), NOW)?.percent)
        assertEquals("un autre épisode démarre", 8, leftBehind(playing(8, 71), playing(9, 0), NOW)?.episode?.number)
        assertNull("il continue", leftBehind(playing(8, 71), playing(8, 72), NOW))
        assertNull("déjà en pause", leftBehind(playing(8, 71, playing = false), null, NOW))
        assertNull("ouvert par erreur", leftBehind(playing(8, 3), null, NOW))
        assertNull("série inconnue", leftBehind(playing(8, 71).copy(verdict = Verdict.Unknown(Episode(1, 8, null), Reason.NO_SERIES)), null, NOW))
    }

    @Test fun oneLinePerEpisode() {
        val all = listOf(stopped(8, 30, NOW - 30 * HOUR), stopped(8, 71)).fold(emptyList<Watched>()) { all, left -> all.leave(left) }
        assertEquals(listOf(71), all.map { it.percent })
        assertEquals(5, (1..9).fold(all) { list, number -> list.leave(stopped(number, 40)) }.size)
        assertEquals("deux semaines au plus", listOf(9), all.leave(stopped(9, 40, NOW + 400 * HOUR)).map { it.episode.number })
    }

    @Test fun onlyWhatWasNotFinished() {
        val left = listOf(stopped(8, 71))
        val finished = stopped(8, 85, NOW + HOUR)
        fun shown(history: List<Watched>, threshold: Int = 85, now: Long = NOW) = left.unfinished(history, threshold, now).size
        assertEquals(1, shown(emptyList()))
        assertEquals("terminé ensuite", 0, shown(listOf(finished)))
        assertEquals("coupé pendant le générique", 0, shown(listOf(finished.copy(at = NOW - HOUR))))
        assertEquals("revu longtemps après", 1, shown(listOf(finished.copy(at = NOW - 400 * HOUR))))
        assertEquals("un autre épisode", 1, shown(listOf(stopped(7, 85))))
        assertEquals(0, shown(emptyList(), threshold = 70))
        assertEquals("deux semaines", 0, shown(emptyList(), now = NOW + 15 * 24 * HOUR))
    }
}
