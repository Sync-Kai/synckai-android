package app.synckai.android.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import kotlin.math.hypot
import kotlin.math.min

private val HEX = Regex("#[0-9a-fA-F]{6}")

/** Au-delà, un fond sombre devient criard. */
private const val MAX_CHROMA = 24.0

/** Sur un fond clair, la même teinte saute aux yeux : une affiche jaune rendait la page jaune vif. */
private const val LIGHT_CHROMA = 5.0
private const val LIGHT = 80
private const val WHITE = 99

/** Textes : à peine teintés. */
private const val TEXT_CHROMA = 12.0

/** En deçà, l'affiche est grise : la charte reste. */
private const val MIN_CHROMA = 8.0

/** Couleur dominante d'une affiche, comme AniList l'écrit. */
fun coverColor(hex: String?): Color? = hex?.takeIf(HEX::matches)?.let { Color(it.toColorInt()) }

/** Teinte de l'affiche, clarté de la charte : les textes y restent aussi lisibles que sur les fonds de SyncKai. */
fun ColorScheme.tinted(cover: Color): ColorScheme {
    val lab = DoubleArray(3).also { ColorUtils.colorToLAB(cover.toArgb(), it) }
    val chroma = hypot(lab[1], lab[2])
    if (chroma < MIN_CHROMA) return this
    fun Color.like(limit: Double): Color {
        val light = DoubleArray(3).also { ColorUtils.colorToLAB(toArgb(), it) }[0]
        if (light > WHITE) return this
        val part = min(chroma, if (light > LIGHT) LIGHT_CHROMA else limit) / chroma
        return Color(ColorUtils.LABToColor(light, lab[1] * part, lab[2] * part))
    }
    return copy(
        background = background.like(MAX_CHROMA),
        surface = surface.like(MAX_CHROMA),
        surfaceVariant = surfaceVariant.like(MAX_CHROMA),
        secondaryContainer = secondaryContainer.like(MAX_CHROMA),
        surfaceContainerLow = surfaceContainerLow.like(MAX_CHROMA),
        surfaceContainer = surfaceContainer.like(MAX_CHROMA),
        surfaceContainerHigh = surfaceContainerHigh.like(MAX_CHROMA),
        surfaceContainerHighest = surfaceContainerHighest.like(MAX_CHROMA),
        outline = outline.like(MAX_CHROMA),
        outlineVariant = outlineVariant.like(MAX_CHROMA),
        onSurfaceVariant = onSurfaceVariant.like(TEXT_CHROMA),
    )
}

/** Fiche d'un anime aux couleurs de son affiche. Les boutons gardent celles de SyncKai. */
@Composable
fun CoverTheme(cover: String?, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = remember(cover, colors) { coverColor(cover)?.let(colors::tinted) ?: colors }, content = content)
}
