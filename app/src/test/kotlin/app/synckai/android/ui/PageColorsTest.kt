package app.synckai.android.ui

import kotlin.math.hypot
import app.synckai.android.ui.theme.DAY
import app.synckai.android.ui.theme.dayColors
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

    @Test fun theLightThemeIsReadable() {
        assertTrue(contrasts(dayColors).toString(), contrasts(dayColors).all { it >= 4.5 })
        val texts = listOf(DAY.sakura, DAY.lavender, DAY.butter, DAY.mint, DAY.danger)
        listOf(DAY.ground, DAY.surface, DAY.raised).forEach { ground -> texts.forEach { assertTrue(ColorUtils.calculateContrast(it.toArgb(), ground.toArgb()) >= 4.5) } }
        listOf(DAY.fill, DAY.mint, DAY.butter).forEach { assertTrue(ColorUtils.calculateContrast(DAY.onFill.toArgb(), it.toArgb()) >= 4.5) }
    }

    @Test fun keepsTheContrastsOfTheCharter() = listOf(colors, dayColors).forEach { colors ->
        val charter = contrasts(colors)
        listOf("#d6bb1a", "#5078e4", "#ff0000", "#00ff00", "#0000ff", "#e4a15d", "#1a0505", "#fffff0").forEach { hex ->
            contrasts(colors.tinted(coverColor(hex)!!)).zip(charter).forEach { (tinted, expected) -> assertTrue("$hex : $tinted au lieu de $expected", tinted > expected * 0.9 && tinted >= 4.5) }
        }
    }

    @Test fun tintsTheGroundsButNotTheButtons() {
        val tinted = colors.tinted(Color(0xFFD6BB1A))
        assertNotEquals(colors.background, tinted.background)
        assertEquals(colors.primary, tinted.primary)
    }

    @Test fun aLightPageStaysAlmostWhite() = listOf("#d6bb1a", "#ff69b4", "#5078e4").forEach { hex ->
        val tinted = dayColors.tinted(coverColor(hex)!!)
        assertEquals(hex, dayColors.surface, tinted.surface)
        listOf(tinted.background, tinted.surfaceVariant, tinted.outlineVariant).forEach { ground ->
            val lab = DoubleArray(3).also { ColorUtils.colorToLAB(ground.toArgb(), it) }
            assertTrue("$hex : ${lab.toList()}", hypot(lab[1], lab[2]) in 1.0..3.0)
        }
    }

    @Test fun keepsTheCharterForAGreyCover() = assertEquals(colors.background, colors.tinted(Color(0xFF808080)).background)

    @Test fun ignoresWhatIsNotAColour() = listOf(null, "", "red", "#fff", "#12345g").forEach { assertNull(coverColor(it)) }
}
