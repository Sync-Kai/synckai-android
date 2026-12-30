package app.synckai.android.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import coil3.compose.AsyncImage
import kotlin.math.roundToInt

private const val FLIGHT_MS = 320

/** Le temps que l'écran d'arrivée pose son affiche. Il n'en a pas : rien ne vole. */
private const val WAIT_FRAMES = 3

/** Affiche posée à l'écran. `page` : celle de la fiche, sinon celle d'une liste. */
internal class Perch(val anime: Int, val cover: String, val page: Boolean, val color: String? = null, val title: String? = null) {
    var at: LayoutCoordinates? = null

    /** Sa place dans la fenêtre, `null` si plus de la moitié est hors de l'écran. */
    fun bounds(): Rect? {
        val at = at?.takeIf { it.isAttached } ?: return null
        val whole = Rect(at.positionInWindow(), at.size.toSize())
        return whole.takeIf { at.boundsInWindow().height >= it.height / 2 }
    }
}

/** `toPage` : de la liste vers la fiche, sinon le retour. */
internal class Flying(val anime: Int, val cover: String, val from: Rect, val toPage: Boolean) {
    /** Dernière arrivée connue : l'écran d'arrivée peut se recomposer en plein vol. */
    var to = from
}

/** L'affiche touchée dans une liste rejoint sa place dans la fiche, et y revient. Un seul écran existe à la fois : c'est une copie qui vole. */
class CoverFlight {
    internal val perches = mutableSetOf<Perch>()
    private val covers = HashMap<Int, Perch>()
    internal var flying by mutableStateOf<Flying?>(null)
    internal var progress by mutableFloatStateOf(1f)

    /** Juste avant de changer d'écran. La même série deux fois dans la liste : on ne sait pas laquelle, rien ne vole. */
    fun depart(anime: Int?, fromPage: Boolean) {
        flying = null
        progress = 1f
        val perches = perches.filter { it.anime == anime && it.page == fromPage }
        val perch = perches.firstOrNull() ?: return
        if (!fromPage) covers[perch.anime] = perch
        val from = perch.takeIf { perches.size == 1 }?.bounds() ?: return
        progress = 0f
        flying = Flying(perch.anime, perch.cover, from, !fromPage)
    }

    /** Affiche déjà vue dans une liste, avec son titre, et sa couleur si la liste la donne : la fiche s'ouvre avec eux. */
    internal fun known(anime: Int) = covers[anime]

    internal fun landing(flying: Flying) = perches.singleOrNull { it.anime == flying.anime && it.page == flying.toPage }?.bounds()

    internal fun hides(perch: Perch) = flying?.let { it.anime == perch.anime && it.toPage == perch.page } == true

    /** Opacité de l'écran d'arrivée. */
    internal fun fade(page: Boolean) = if (flying?.toPage == page) progress else 1f
}

internal val LocalCoverFlight = staticCompositionLocalOf<CoverFlight?> { null }

/** Affiche d'où part, ou bien où arrive, celle qui vole. */
@Composable
internal fun Modifier.perch(anime: Int?, cover: String?, page: Boolean = false, color: String? = null, title: String? = null): Modifier {
    val flight = LocalCoverFlight.current
    if (flight == null || anime == null || cover == null) return this
    val perch = remember(anime, cover, page, color, title) { Perch(anime, cover, page, color, title) }
    DisposableEffect(flight, perch) {
        flight.perches += perch
        onDispose { flight.perches -= perch }
    }
    return onPlaced { perch.at = it }.graphicsLayer { alpha = if (flight.hides(perch)) 0f else 1f }
}

/** L'affiche en vol, par-dessus les deux écrans. */
@Composable
internal fun FlyingCover(flight: CoverFlight) {
    val flying = flight.flying ?: return
    LaunchedEffect(flying) {
        try {
            var waited = 0
            while (flight.landing(flying) == null && waited++ < WAIT_FRAMES) withFrameNanos {}
            // Sans animations dans les réglages d'Android, elle arrive aussitôt
            if (flight.landing(flying) != null) animate(0f, 1f, animationSpec = tween(FLIGHT_MS)) { value, _ -> flight.progress = value }
        } finally {
            if (flight.flying === flying) {
                flight.flying = null
                flight.progress = 1f
            }
        }
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onPlaced { origin = it.positionInWindow() }) {
        AsyncImage(
            flying.cover,
            null,
            Modifier.layout { measurable, _ ->
                val progress = flight.progress
                val place = lerp(flying.from, flight.landing(flying)?.also { flying.to = it } ?: flying.to, progress)
                val cover = measurable.measure(Constraints.fixed(place.width.roundToInt(), place.height.roundToInt()))
                layout(cover.width, cover.height) { cover.place((place.topLeft - origin).round()) }
            }.clip(RoundedCornerShape(6.dp)),
            contentScale = ContentScale.Crop,
        )
    }
}
