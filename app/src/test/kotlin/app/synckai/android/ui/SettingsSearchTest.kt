package app.synckai.android.ui

import android.app.Application
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.data.Settings
import app.synckai.android.data.matching
import app.synckai.android.service.Permissions
import app.synckai.android.ui.theme.SyncKaiTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "fr-w411dp-h891dp-xhdpi", application = Application::class)
class SettingsSearchTest {
    @get:Rule val compose = createComposeRule()

    private fun entries(dismissed: Int = 0, translations: Boolean = false): List<SettingEntry> {
        var all = emptyList<SettingEntry>()
        compose.setContent { all = settingEntries(Settings(), dismissed, translations) }
        compose.waitForIdle()
        return all
    }

    /** Une page ajoutée sans aucun réglage dans `settingEntries` serait introuvable. */
    @Test fun everyPageIsFound() {
        val all = entries()
        val texts = ApplicationProvider.getApplicationContext<Application>().resources
        assertEquals(emptyList<Page>(), Page.entries.filter { page -> all.matching(texts.getString(page.title)) { listOf(it.words) }.none { it.page == page } })
    }

    @Test fun wordsPeopleType() {
        val all = entries()
        fun found(query: String) = all.matching(query) { listOf(it.words) }.map { it.title }
        assertEquals(listOf("Fin d'un épisode"), found("SEUIL"))
        assertEquals(listOf("Prévenir des nouveaux épisodes", "Heure de sortie estimée", "Écran de veille"), found("heure"))
        assertEquals(listOf("Thème"), found("sombre"))
        assertEquals(listOf("Thème"), found("theme"))
        assertEquals(listOf("Netflix"), found("netflix"))
        assertEquals(listOf("Copie automatique"), found("copie"))
        assertEquals(emptyList<String>(), found("réafficher"))
        assertEquals(emptyList<String>(), found("synopsis"))
    }

    @Test fun skippedSuggestionsOnlyWhenThereAreSome() = assertEquals(listOf("Pour toi"), entries(dismissed = 3).matching("réafficher") { listOf(it.words) }.map { it.title })

    @Test fun translationLanguagesOnlyWhenThereAreSome() = assertEquals(listOf("Langues de traduction"), entries(translations = true).matching("synopsis") { listOf(it.words) }.map { it.title })

    @Test fun searchingASetting() {
        var back: OnBackPressedDispatcher? = null
        compose.setContent { SyncKaiTheme {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            SettingsScreen(Settings(), Permissions(playback = true, screen = true), emptyList(), emptyList(), SettingsActions())
        } }
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("exclu")
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/settings-search.png")
        compose.onNodeWithText("Comptes", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Synchronisation", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Séries exclues", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Retour à Synchronisation").performClick()
        compose.onNodeWithContentDescription("Retour à Réglages").performClick()
        // La recherche est restée ; Retour l'efface
        compose.onNodeWithText("Séries exclues", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { back!!.onBackPressed() }
        compose.onNodeWithText("Comptes", useUnmergedTree = true).assertIsDisplayed()
        field.performTextInput("klingon")
        compose.onNodeWithText("Aucun réglage trouvé").assertIsDisplayed()
        // Un réglage de l'accueil : la recherche s'efface pour le montrer
        field.performTextReplacement("episode en cours")
        compose.onAllNodesWithText("Afficher l'épisode en cours", useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithText("Afficher l'épisode en cours", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Comptes", useUnmergedTree = true).assertIsDisplayed()
    }
}
