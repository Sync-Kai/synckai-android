package app.synckai.android.ui.theme

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ColorScheme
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

/** Couleurs d'un thème. */
internal class Tones(
    val ground: Color, val surface: Color, val raised: Color, val line: Color, val field: Color, val ink: Color, val muted: Color,
    /** Bouton plein. */
    val fill: Color,
    val onFill: Color,
    /** Liens et choix en cours. */
    val accent: Color,
    val sakura: Color, val lavender: Color, val butter: Color, val mint: Color, val danger: Color,
)

/** Thème « Kotatsu » de l'extension (src/ui/theme.css). Aussi pour ce qui reste sombre : le démarrage, « Ton ciel ». */
internal val NIGHT = Tones(
    ground = Color(0xFF16131F), surface = Color(0xFF211C2E), raised = Color(0xFF2C2640), line = Color(0xFF3D3554), field = Color(0xFF7A7098), ink = Color(0xFFF4EFFA), muted = Color(0xFFB3A9C9),
    fill = Color(0xFFFF8FB8), onFill = Color(0xFF1A0F1C), accent = Color(0xFFB9A4FF),
    sakura = Color(0xFFFF8FB8), lavender = Color(0xFFB9A4FF), butter = Color(0xFFFFD37A), mint = Color(0xFF7EE0C3), danger = Color(0xFFFF8A8A),
)

/** Thème clair : crème et encre brune, comme le matin du site. Les accents sont foncés pour rester lisibles (4,5 pour 1 au moins). */
internal val DAY = Tones(
    ground = Color(0xFFFBF3E2), surface = Color.White, raised = Color(0xFFF3EADA), line = Color(0xFFE4DCCB), field = Color(0xFF8D7F6C), ink = Color(0xFF33220F), muted = Color(0xFF6B5A45),
    fill = Color(0xFF4A2F14), onFill = Color.White, accent = Color(0xFFA83D68),
    sakura = Color(0xFFA83D68), lavender = Color(0xFF6A4AB5), butter = Color(0xFF825400), mint = Color(0xFF14684F), danger = Color(0xFFB3261E),
)

/** Couleurs du thème affiché, à lire au moment de dessiner. */
object Palette {
    var light by mutableStateOf(false)
        internal set
    private val now get() = if (light) DAY else NIGHT
    val Raised get() = now.raised
    val Line get() = now.line
    val Field get() = now.field
    val Muted get() = now.muted
    val Sakura get() = now.sakura
    val Lavender get() = now.lavender
    val Butter get() = now.butter
    val Mint get() = now.mint
    val Danger get() = now.danger
    val OnFill get() = now.onFill
}

private fun Tones.on(base: ColorScheme) = base.copy(
    primary = fill,
    onPrimary = onFill,
    secondary = accent,
    onSecondary = onFill,
    background = ground,
    onBackground = ink,
    surface = surface,
    onSurface = ink,
    surfaceVariant = raised,
    onSurfaceVariant = muted,
    secondaryContainer = raised,
    onSecondaryContainer = ink,
    surfaceContainerLow = surface,
    surfaceContainer = surface,
    surfaceContainerHigh = raised,
    surfaceContainerHighest = raised,
    outline = field,
    outlineVariant = line,
    error = danger,
    onError = onFill,
)

internal val colors = NIGHT.on(darkColorScheme())
internal val dayColors = DAY.on(lightColorScheme())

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

/** Sombre comme l'extension, sauf si la personne choisit le thème clair. */
@Composable
fun SyncKaiTheme(light: Boolean = false, content: @Composable () -> Unit) {
    Palette.light = light
    MaterialTheme(colorScheme = if (light) dayColors else colors, typography = typography, shapes = shapes, content = content)
}
