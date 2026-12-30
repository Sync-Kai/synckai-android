package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

private const val MINUTE = 60_000L

class PulseTest {
    private val zone = ZoneId.of("Europe/Brussels")
    private fun at(day: Int, hour: Int = 21) = LocalDateTime.of(2026, 12, day, hour, 0).atZone(zone).toInstant().toEpochMilli()
    private val known = Verdict.Sure("Rail 9", Episode(1, 5, null), Reason.PLAYER_SCREEN)
    private val unknown = Verdict.Unknown(null, Reason.EPISODE_NEVER_SHOWN)
    private fun playing(verdict: Verdict, playing: Boolean = true, duration: Long? = null) = NowPlaying(Platform.PRIME, verdict, playing, null, duration)

    @Test fun threeReadingsWithoutAnEpisode() {
        var pulse = Pulse().seen(at(20), zone).missed(at(21), zone).missed(at(22), zone)
        assertFalse("deux fois, ce peut être un film", pulse.lost)
        pulse = pulse.missed(at(23), zone)
        assertTrue(pulse.lost)
        assertEquals(at(20), pulse.seenAt)
        pulse = pulse.seen(at(24), zone)
        assertFalse("un épisode reconnu efface tout", pulse.lost)
        assertTrue(pulse.missed.isEmpty())
    }

    @Test fun oneDateADayForTwoWeeks() {
        var pulse = Pulse()
        for (day in 1..30) for (hour in listOf(9, 21)) pulse = pulse.seen(at(day, hour), zone)
        assertEquals((17..30).map { at(it) }, pulse.seen)
        assertTrue("les vieilles lectures ratées ne comptent plus", Pulse(missed = listOf(at(1), at(2), at(3))).recent(at(30), zone).missed.isEmpty())
    }

    /** Avant la première mise à jour de ce fichier, l'historique dit déjà beaucoup. */
    @Test fun theHistoryCountsToo() {
        fun watched(platform: Platform, day: Int, series: String? = "Rail 9") = Watched(platform, series, Episode(1, 5, null), Confidence.SURE, at(day))
        val history = listOf(watched(Platform.PRIME, 28), watched(Platform.PRIME, 27, series = null), watched(Platform.ADN, 26), watched(Platform.PRIME, 2))
        val pulse = Pulse(listOf(at(30, 8))).with(history, Platform.PRIME, at(30), zone)
        assertEquals(at(30, 8), pulse.seenAt)
        assertEquals(List(11) { false } + listOf(true, false, true), pulse.beats(at(30), zone))
    }

    @Test fun aReadingCountsOnceAfterAFewMinutes() {
        val meter = MissMeter()
        assertFalse(meter.update(playing(unknown), 0))
        assertFalse("rien ne se passe pendant la pause", meter.update(playing(unknown, playing = false), 2 * MINUTE))
        assertFalse(meter.update(playing(unknown), 60 * MINUTE))
        assertTrue(meter.update(playing(unknown), 63 * MINUTE))
        assertFalse("une seule fois", meter.update(null, 80 * MINUTE))
        meter.update(playing(unknown), 90 * MINUTE)
        assertTrue("lecteur fermé sans autre évènement", meter.update(null, 100 * MINUTE))
    }

    @Test fun whatIsNotAMissedReading() {
        val trailer = MissMeter()
        trailer.update(playing(unknown), 0)
        assertFalse(trailer.update(null, 3 * MINUTE))
        val film = MissMeter()
        film.update(playing(unknown, duration = 110 * MINUTE), 0)
        assertFalse(film.update(null, 90 * MINUTE))
        val seen = MissMeter()
        seen.update(playing(known), 0)
        assertFalse(seen.update(null, 24 * MINUTE))
        val late = MissMeter()
        late.update(playing(unknown), 0)
        late.update(playing(known), 2 * MINUTE)
        assertFalse(late.update(playing(unknown), 20 * MINUTE))
    }

    /** L'épisode suivant s'enchaîne, toujours sans série : c'est une autre lecture. */
    @Test fun eachEpisodeIsAReading() {
        val meter = MissMeter()
        fun titled(title: String) = playing(Verdict.Unknown(Episode(null, null, title), Reason.NO_SERIES))
        assertFalse(meter.update(titled("Un"), 0))
        assertTrue(meter.update(titled("Deux"), 24 * MINUTE))
        assertTrue(meter.update(titled("Trois"), 48 * MINUTE))
    }
}
