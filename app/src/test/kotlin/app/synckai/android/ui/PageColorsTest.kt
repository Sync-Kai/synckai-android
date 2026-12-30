package app.synckai.android.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import app.synckai.android.ui.theme.colors
import app.synckai.android.ui.theme.coverColor
import app.synckai.android.ui.theme.tinted
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PageColorsTest {
    private fun contrasts(scheme: ColorScheme) = listOf(scheme.background, scheme.surface, scheme.surfaceVariant).flatMap { ground ->
        listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary).map { ColorUtils.calculateContrast(it.toArgb(), ground.toArgb()) }
    }

    @Test fun keepsTheContrastsOfTheCharter() {
        val charter = contrasts(colors)
        listOf("#d6bb1a", "#5078e4", "#ff0000", "#00ff00", "#0000ff", "#e4a15d", "#1a0505", "#fffff0").forEach { hex ->
            contrasts(colors.tinted(coverColor(hex)!!)).zip(charter).forEach { (tinted, expected) -> assertTrue("$hex : $tinted au lieu de $expected", tinted > expected * 0.93) }
        }
    }

    @Test fun tintsTheGroundsButNotTheButtons() {
        val tinted = colors.tinted(Color(0xFFD6BB1A))
        assertNotEquals(colors.background, tinted.background)
        assertEquals(colors.primary, tinted.primary)
    }

    @Test fun keepsTheCharterForAGreyCover() = assertEquals(colors.background, colors.tinted(Color(0xFF808080)).background)

    @Test fun ignoresWhatIsNotAColour() = listOf(null, "", "red", "#fff", "#12345g").forEach { assertNull(coverColor(it)) }
}
