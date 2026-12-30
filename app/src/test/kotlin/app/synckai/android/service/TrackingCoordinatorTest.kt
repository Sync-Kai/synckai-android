package app.synckai.android.service

import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Pulse
import app.synckai.android.core.tracking.Remembered
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Journal
import app.synckai.android.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

private const val MINUTE = 60_000L

/** Ce que gardent « Le pouls de Kai » et « Pourquoi ? », et rien de plus. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class TrackingCoordinatorTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val settings = MutableStateFlow<Settings?>(Settings())
    private val history = MemoryStore(emptyList<Watched>())
    private val pulses = MemoryStore(emptyMap<Platform, Pulse>())
    private val left = MemoryStore(emptyList<Watched>())
    private val tracking = TrackingCoordinator(scope, settings, history, MemoryStore(emptyList<Remembered>()), Journal(ApplicationProvider.getApplicationContext()) { false }, pulses, left)

    @After fun stop() = scope.cancel()

    private fun pass(minutes: Long) = ShadowSystemClock.advanceBy(Duration.ofMinutes(minutes))
    private fun episode(minute: Long) = Playback("ISHURA", "S1:E1 Titre", true, positionMs = minute * MINUTE, positionAt = SystemClock.elapsedRealtime(), durationMs = 20 * MINUTE)

    @Test fun leftBeforeTheEnd() {
        tracking.onPlayback(Platform.DISNEY, episode(10))
        pass(2)
        tracking.onStopped(Platform.DISNEY)
        val shown = left.data.value.single()
        assertEquals(listOf("ISHURA", 60, Reason.SESSION), listOf(shown.series, shown.percent, shown.proof))
        assertTrue("jamais dans l'historique, d'où partent les envois", history.data.value.isEmpty())
        assertEquals(1, pulses.data.value.getValue(Platform.DISNEY).seen.size)
        tracking.forgetEpisodes()
        assertTrue(left.data.value.isEmpty() && pulses.data.value.isEmpty())
    }

    @Test fun nothingOlderThanTwoWeeks() {
        val old = System.currentTimeMillis() - 20 * 24 * 60 * MINUTE
        val oldPulses = MemoryStore(mapOf(Platform.NETFLIX to Pulse(listOf(old), listOf(old))))
        val oldLeft = MemoryStore(listOf(Watched(Platform.NETFLIX, "ISHURA", Episode(1, 1, null), Confidence.SURE, old, percent = 60)))
        TrackingCoordinator(scope, settings, history, MemoryStore(emptyList<Remembered>()), Journal(ApplicationProvider.getApplicationContext()) { false }, oldPulses, oldLeft)
        assertEquals(Pulse(), oldPulses.data.value[Platform.NETFLIX])
        assertTrue(oldLeft.data.value.isEmpty())
    }

    @Test fun finishedWithItsProof() {
        tracking.onPlayback(Platform.DISNEY, episode(18))
        pass(1)
        tracking.refresh()
        val watched = history.data.value.single()
        assertEquals(Reason.SESSION to 95, watched.proof to watched.percent)
        tracking.onStopped(Platform.DISNEY)
        assertTrue("fini : rien à expliquer", left.data.value.isEmpty())
    }

    @Test fun threeBlindReadingsThenOneRecognized() {
        val blind = Playback("Titre", "S1 : E1 - Titre", true)
        repeat(3) {
            tracking.onPlayback(Platform.NETFLIX, blind)
            pass(10)
            tracking.onStopped(Platform.NETFLIX)
        }
        assertTrue(pulses.data.value.getValue(Platform.NETFLIX).lost)
        assertTrue("aucun titre gardé", left.data.value.isEmpty())
        tracking.onTap(Platform.NETFLIX, "Regarder Fool Night, il reste 23 minutes")
        tracking.onPlayback(Platform.NETFLIX, Playback("Autre", "S1 : E2 - Autre", true))
        assertFalse(pulses.data.value.getValue(Platform.NETFLIX).lost)
    }

    @Test fun aPlatformNotFollowedLeavesNothing() {
        tracking.onPlayback(Platform.DISNEY, episode(10))
        settings.value = Settings(ignored = setOf(Platform.DISNEY))
        assertTrue(pulses.data.value.isEmpty())
        tracking.onPlayback(Platform.DISNEY, episode(12))
        assertTrue(pulses.data.value.isEmpty())
    }
}
