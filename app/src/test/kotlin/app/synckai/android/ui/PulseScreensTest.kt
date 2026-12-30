package app.synckai.android.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.sync.Activity
import app.synckai.android.core.sync.Doubt
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Pulse
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.Settings
import app.synckai.android.service.AnnouncedState
import app.synckai.android.service.Permissions
import app.synckai.android.service.ProfileState
import app.synckai.android.ui.theme.SyncKaiTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h1400dp-xhdpi", application = android.app.Application::class)
class PulseScreensTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.systemDefault()
    private fun at(day: Int, hour: Int = 21, minute: Int = 47) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
    private val now = at(30, 22, 0)
    private val connected = Account(token = "x", expiresAt = Long.MAX_VALUE, since = 1)
    private val granted = Permissions(playback = true, screen = true)
    private fun watched(proof: Reason?, confidence: Confidence = Confidence.SURE, percent: Int? = 85, sync: ListSync? = null) =
        Watched(Platform.CRUNCHYROLL, "Rail 9", Episode(1, 5, null), confidence, at(29), sync, proof = proof, percent = percent)

    private fun show(name: String, content: @Composable () -> Unit) {
        compose.setContent { SyncKaiTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content) } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val pulses = mapOf(
        Platform.CRUNCHYROLL to Pulse(listOf(17, 19, 20, 23, 25, 26, 29).map { at(it) }),
        Platform.NETFLIX to Pulse(listOf(18, 22).map { at(it) }),
        Platform.PRIME to Pulse(listOf(at(18)), listOf(at(26), at(27), at(28))),
    )
    private val profiles = listOf(ServiceProfile(Tracker.ANILIST, connected, ProfileState(), ProfileActions()), ServiceProfile(Tracker.MAL, connected, ProfileState(), ProfileActions()))

    @Test fun pulseWithAProblem() {
        val report = PulseReport(pulses, mapOf(Tracker.ANILIST to Sends(0, at(29)), Tracker.MAL to Sends(1, at(28))), now, zone)
        show("settings-pulse-row") { SettingsScreen(Settings(ignored = setOf(Platform.ADN)), granted, emptyList(), profiles, SettingsActions(), pulse = report) }
        compose.onNodeWithText("Le pouls de Kai", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-pulse.png")
        listOf(
            "Quelque chose bloque", "Prime Video : plus rien n'est reconnu", "Ouvre un épisode dans Prime Video", "Touche l'écran une fois pendant la lecture",
            "3 lectures sans épisode reconnu", "Aucune lecture", "1 épisode en attente",
        ).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Hier", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Dernier envoi : hier", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Jours reconnus : 7/14").assertExists()
        compose.onNodeWithText("ADN").assertDoesNotExist()
        compose.onNodeWithText("Autorisations").performClick()
        compose.onNodeWithText("Lecture de l'écran").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour à Le pouls de Kai").performClick()
        compose.onNodeWithText("Quelque chose bloque").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retour à Réglages").performClick()
        compose.onNodeWithText("Comptes", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun pulseWhenAllIsWell() {
        val report = PulseReport(pulses - Platform.PRIME, mapOf(Tracker.ANILIST to Sends()), now, zone)
        var signedOut by mutableStateOf(false)
        show("settings-pulse-fine-row") {
            SettingsScreen(Settings(), granted, emptyList(), if (signedOut) listOf(ServiceProfile(Tracker.MAL, Account(since = 1), ProfileState(), ProfileActions())) else profiles.take(1), SettingsActions(), pulse = report)
        }
        compose.onNodeWithText("Le pouls de Kai", useUnmergedTree = true).performScrollTo().performClick()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-pulse-fine.png")
        compose.onNodeWithText("Rien ne bloque").assertIsDisplayed()
        compose.onNodeWithText("Aucun épisode envoyé pour l'instant").assertIsDisplayed()
        signedOut = true
        compose.onNodeWithText("Reconnecte-toi").assertIsDisplayed()
        compose.onNodeWithText("Quelque chose bloque").assertIsDisplayed()
    }

    /** L'explication ne s'ouvre qu'à l'appui ; la fiche et « Corriger » restent à portée. */
    @Test fun whyAnEpisodeWasCounted() {
        val opened = mutableListOf<String>()
        val sent = watched(Reason.PLAYER_SCREEN, sync = ListSync(9, SyncResult.SAVED, 5, "Rail 9 TV", at(29)))
        show("activity-unfinished") {
            ActivityScreen(
                Activity(recent = listOf(sent)), emptyMap(), AnnouncedState(), { false }, connected, ActivityActions(onOpen = opened::add),
                unfinished = listOf(watched(Reason.PLAYER_SCREEN, percent = 71).copy(series = "Marée haute")),
            )
        }
        compose.onNodeWithText("Pourquoi ?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Corriger Rail 9 · S1 · E5").assertExists()
        compose.onNodeWithText("Rail 9 · S1 · E5").performClick()
        listOf("Kai en est sûr", "Il est noté dans ta liste.", "La série : Rail 9", "Son nom était écrit dans le lecteur.", "Saison 1, épisode 5", "La fiche : Rail 9 TV").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Ton seuil : 85", substring = true).assertExists()
        compose.onNodeWithText("Ouvrir la fiche").performScrollTo().performClick()
        assertEquals(listOf("https://anilist.co/anime/9"), opened)
        compose.onNodeWithText("Pourquoi ?").assertDoesNotExist()
        compose.onNodeWithText("Marée haute · S1 · E5").performClick()
        compose.onNodeWithText("Pas terminé, donc pas noté").assertExists()
        compose.onNodeWithText("Ta liste n'a pas bougé.").assertExists()
    }

    /** Trois cas l'un sous l'autre, dans les neuf langues : un format faux ferait échouer l'affichage. */
    @Test @Config(qualifiers = "en-w411dp-h2400dp-xhdpi") fun everyLanguage() {
        var language by mutableStateOf("en")
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        val doubtful = watched(Reason.QUEUE_CHAIN, Confidence.TO_CONFIRM)
        compose.setContent {
            val configuration = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
            CompositionLocalProvider(LocalConfiguration provides configuration, LocalContext provides base.createConfigurationContext(configuration)) {
                SyncKaiTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { key(language) { Column {
                    Why(Question(doubtful, Doubt.EPISODE), null, 85, {}, now)
                    Why(Question(watched(Reason.TAPPED_CARD, percent = 71), finished = false), null, 85, {}, now)
                    Why(Question(watched(null, percent = null, sync = ListSync(9, SyncResult.ALREADY_THERE))), null, 85, {}, now)
                    PulsePage(PulseReport(pulses, mapOf(Tracker.ANILIST to Sends(0, at(29)), Tracker.MAL to Sends(2)), now, zone), Settings(), granted, profiles) {}
                } } } }
            }
        }
        for (tag in listOf("en", "fr", "de", "es", "es-419", "it", "pt-BR", "ja", "pl")) {
            language = tag
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("build/outputs/roborazzi/pulse-$tag.png")
        }
    }
}
