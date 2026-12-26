package app.synckai.android.service

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.SyncKaiApp
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.seriesOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr")
class NowPlayingNotifierTest {
    private val app = ApplicationProvider.getApplicationContext<SyncKaiApp>()
    private val notifier = NowPlayingNotifier(app)

    @Test fun texts() {
        val episode = Episode(3, 3, "Les massifs lointains")
        val sure = NowPlaying(Platform.NETFLIX, Verdict.Sure("Sword Art Online", episode, Reason.SERIES_PAGE), true, null, null)
        assertEquals(NowPlayingText("Sword Art Online", "Saison 3, épisode 3 · « Les massifs lointains »", "Netflix · Reconnu", true), notifier.describe(sure))
        assertEquals("Netflix · Reconnu · en pause", notifier.describe(sure.copy(playing = false)).subText)
        val unknown = notifier.describe(NowPlaying(Platform.PRIME, Verdict.Unknown(null, Reason.EPISODE_NEVER_SHOWN), true, null, null))
        assertEquals("Série inconnue", unknown.title)
        assertTrue(unknown.text.startsWith("Touche l'écran"))
    }

    /** Du service à la barre de notifications, puis retrait à la fermeture du lecteur. */
    @Test fun shownWhileThePlayerIsOpen() {
        val shown = { shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getString("android.title") } }
        waitFor { app.container.settings.value != null }
        // Réponse déjà connue : aucune recherche sur AniList
        app.container.anime.answer(Platform.DISNEY, "ISHURA", anime = true)
        waitFor { app.container.anime.answers.value?.isNotEmpty() == true }
        app.container.tracking.onPlayback(Platform.DISNEY, Playback("ISHURA", "S1:E1 Titre", true))
        waitFor { shown() == listOf("ISHURA") }
        app.container.anime.answer(Platform.DISNEY, "ISHURA", anime = false)
        waitFor { shown().isEmpty() }
        app.container.anime.answer(Platform.DISNEY, "ISHURA", anime = true)
        waitFor { shown() == listOf("ISHURA") }
        app.container.tracking.onStopped(Platform.DISNEY)
        waitFor { shown().isEmpty() }
        assertEquals("ISHURA", app.container.tracking.last.value?.verdict?.seriesOrNull())
    }

    private fun waitFor(condition: () -> Boolean) {
        repeat(200) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            Thread.sleep(20)
        }
        throw AssertionError("Condition jamais remplie")
    }
}
