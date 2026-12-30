package app.synckai.android.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.core.list.Delays
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Release
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.sky
import app.synckai.android.core.list.widgetPlan
import app.synckai.android.core.model.Platform
import app.synckai.android.data.Settings
import app.synckai.android.ui.theme.SyncKaiTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private const val LYING = "fr-w844dp-h390dp-land-xhdpi"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LYING, application = android.app.Application::class)
class BedsideTest {
    @get:Rule val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zone = ZoneId.of("Europe/Brussels")
    private fun at(hour: Int, minute: Int = 0, day: Int = 30) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
    private val links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/x"))
    private val series = listOf("Lanterne", "Rail 9", "Renard").mapIndexed { i, title -> Series(i + 1, title, progress = 5, links = links) }

    /** Une heure après le Japon : 11 h, 19 h et 22 h 30. */
    private val releases = listOf(Release(1, 1, 6, at(10)), Release(2, 2, 6, at(18)), Release(3, 3, 6, at(21, 30)))
    private fun plan(now: Long) = releases.widgetPlan(series, Delays(), now, zone)

    private fun show(name: String, now: Long, alarm: Long? = null, connected: Boolean = true, hours24: Boolean = true) {
        ShadowSettings.set24HourTimeFormat(hours24)
        val shown = context.bedside(sky(now, alarm, null, true, zone), plan(now).takeIf { connected }, connected, alarm, now, zone)
        compose.setContent { BedsideScene(shown, zone, Modifier.fillMaxSize()) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bedside-$name.png")
    }

    @Test fun night() {
        show("night", at(3, 12), alarm = at(7))
        compose.onNodeWithText("3:12").assertIsDisplayed()
        compose.onNodeWithText("Rail 9", substring = true).assertDoesNotExist()
    }

    @Test fun dawn() {
        show("dawn", at(6, 58), alarm = at(7))
        compose.onNodeWithText("6:58").assertIsDisplayed()
        compose.onNodeWithText("19:00").assertIsDisplayed()
    }

    @Test fun firstLight() = show("first-light", at(6, 46), alarm = at(7))

    @Test fun day() {
        show("day", at(16, 10))
        compose.onNodeWithText("Rail 9, épisode 6, dans 2 h 50 min").assertIsDisplayed()
        listOf("16:10", "11:00", "19:00", "22:30").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test @Config(qualifiers = "fr-w411dp-h891dp-xhdpi") fun standing() {
        show("standing", at(16, 10))
        compose.onNodeWithText("Rail 9, épisode 6, dans 2 h 50 min").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "en-w844dp-h390dp-land-xhdpi") fun twelveHours() {
        show("twelve-hours", at(16, 10), hours24 = false)
        compose.onNodeWithText("4:10").assertIsDisplayed()
        compose.onNodeWithText("7:00 PM").assertIsDisplayed()
    }

    @Test fun nothingLeftToday() {
        show("evening", at(22, 45))
        compose.onNodeWithText("Aucune sortie dans les sept prochains jours.").assertIsDisplayed()
    }

    @Test fun signedOut() {
        show("signed-out", at(16, 10), connected = false)
        compose.onNodeWithText("Connecte un compte pour voir tes prochains épisodes.").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-w411dp-h1400dp-xhdpi") fun inTheSettings() {
        ShadowSettings.set24HourTimeFormat(true)
        var settings = Settings()
        var opened = 0
        val actions = SettingsActions(onChange = { settings = it(settings) }, releases = { plan(at(16, 10)) }, onBedside = { opened++ })
        compose.setContent { SyncKaiTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp)) { BedsidePage(settings.dawn, actions, LocalDate.of(2026, 12, 30), zone) }
        } } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/bedside-settings.png")
        compose.onNode(isToggleable()).assertIsOn().performClick()
        compose.onNodeWithText("Choisir cet écran de veille").performClick()
        assertEquals(false to 1, settings.dawn to opened)
    }
}
