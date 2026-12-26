package app.synckai.android.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Settings
import app.synckai.android.service.Permissions
import app.synckai.android.ui.theme.SyncKaiTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Vérifie chaque écran et enregistre son image dans `build/outputs/roborazzi`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi", application = android.app.Application::class)
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val granted = Permissions(playback = true, screen = true)

    private fun show(name: String, content: @Composable () -> Unit) {
        compose.setContent { SyncKaiTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content) } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun welcome() {
        show("welcome") { WelcomeScreen(Permissions(playback = true, screen = false)) {} }
        compose.onNodeWithText("Autorisé").assertExists()
        // Le consentement passe avant les réglages d'Android
        compose.onNodeWithText("Autoriser").performScrollTo().performClick()
        compose.onNodeWithText("J'accepte").assertIsDisplayed()
    }

    @Test fun homeWithoutAnything() {
        show("home-empty") { HomeScreen(null, null, emptyList(), granted) {} }
        compose.onNodeWithText("Lance un épisode dans une de tes applications, il apparaîtra ici.").assertIsDisplayed()
    }

    @Test fun homeWhilePlaying() {
        val episode = Episode(3, 3, "Les massifs lointains")
        val playing = NowPlaying(Platform.NETFLIX, Verdict.Sure("Sword Art Online", episode, Reason.SERIES_PAGE), true, 409_000, 1_426_000)
        val finished = listOf(
            Watched(Platform.CRUNCHYROLL, "Black Clover", Episode(null, 181, "Partenaires"), Confidence.TO_CONFIRM, 1_798_300_000_000),
            Watched(Platform.PRIME, "TOUGEN ANKI", Episode(1, 3, null), Confidence.SURE, 1_798_200_000_000),
            Watched(Platform.NETFLIX, null, Episode(1, 5, "Le lièvre et la tortue"), Confidence.UNKNOWN, 1_798_100_000_000),
        )
        show("home-playing") { HomeScreen(playing, playing, finished, granted) {} }
        compose.onNodeWithText("Sword Art Online").assertIsDisplayed()
        compose.onNodeWithText("Saison 3, épisode 3 · « Les massifs lointains »").assertIsDisplayed()
        compose.onNodeWithText("À confirmer").assertIsDisplayed()
    }

    @Test fun settings() {
        var settings = Settings(ignored = setOf(Platform.DISNEY))
        show("settings") { SettingsScreen(settings, granted, SettingsActions(onChange = { settings = it(settings) })) }
        compose.onNodeWithText("Disney+").assertIsOff().performClick()
        assertTrue(settings.ignored.isEmpty())
        compose.onNodeWithText("Netflix").performClick()
        assertEquals(setOf(Platform.NETFLIX), settings.ignored)
    }
}
