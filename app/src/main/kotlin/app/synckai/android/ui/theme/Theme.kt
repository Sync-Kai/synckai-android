package app.synckai.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.synckai.android.R

/** Couleurs du thème « Kotatsu » de l'extension (src/ui/theme.css). */
object Palette {
    val Ground = Color(0xFF16131F)
    val Surface = Color(0xFF211C2E)
    val Raised = Color(0xFF2C2640)
    val Line = Color(0xFF3D3554)
    val Field = Color(0xFF7A7098)
    val Ink = Color(0xFFF4EFFA)
    val Muted = Color(0xFFB3A9C9)
    val Sakura = Color(0xFFFF8FB8)
    val Lavender = Color(0xFFB9A4FF)
    val Butter = Color(0xFFFFD37A)
    val Mint = Color(0xFF7EE0C3)
    val Danger = Color(0xFFFF8A8A)
    val OnFill = Color(0xFF1A0F1C)
}

internal val colors = darkColorScheme(
    primary = Palette.Sakura,
    onPrimary = Palette.OnFill,
    secondary = Palette.Lavender,
    onSecondary = Palette.OnFill,
    background = Palette.Ground,
    onBackground = Palette.Ink,
    surface = Palette.Surface,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Raised,
    onSurfaceVariant = Palette.Muted,
    secondaryContainer = Palette.Raised,
    onSecondaryContainer = Palette.Ink,
    surfaceContainerLow = Palette.Surface,
    surfaceContainer = Palette.Surface,
    surfaceContainerHigh = Palette.Raised,
    surfaceContainerHighest = Palette.Raised,
    outline = Palette.Field,
    outlineVariant = Palette.Line,
    error = Palette.Danger,
    onError = Palette.OnFill,
)

private val nunito = FontFamily(
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
)

/** Titres d'écran et chiffres clés, comme `font-display` de l'extension. Les katakana passent par la police du téléphone. */
private val display = FontFamily(Font(R.font.mplus_rounded_extrabold, FontWeight.ExtraBold))

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(fontFamily = nunito, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val typography = Typography(
    headlineLarge = style(28, 34, FontWeight.ExtraBold),
    headlineMedium = style(28, 34, FontWeight.ExtraBold),
    headlineSmall = style(20, 26, FontWeight.ExtraBold).copy(fontFamily = display),
    titleLarge = style(20, 26, FontWeight.ExtraBold),
    titleMedium = style(16, 22, FontWeight.Bold),
    titleSmall = style(12, 16, FontWeight.ExtraBold).copy(letterSpacing = 0.06.em),
    bodyLarge = style(16, 24, FontWeight.SemiBold),
    bodyMedium = style(14, 20, FontWeight.SemiBold),
    bodySmall = style(12, 16, FontWeight.SemiBold),
    labelLarge = style(14, 20, FontWeight.Bold),
    labelMedium = style(12, 16, FontWeight.Bold),
    labelSmall = style(11, 16, FontWeight.Bold),
)

private val shapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/** Un seul thème, sombre, comme l'extension. */
@Composable
fun SyncKaiTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
