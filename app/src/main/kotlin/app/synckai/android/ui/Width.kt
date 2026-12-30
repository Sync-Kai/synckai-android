package app.synckai.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val WIDE = 840.dp
private val PAGE_WIDTH = 720.dp
private val TWO_PANES = 1200.dp
private const val LIST_SHARE = 0.42f

/** Pages d'un seul bloc : bienvenue et connexion. */
val FORM_WIDTH = 480.dp

val MENU_WIDTH = 88.dp

/** Tablette, ou téléphone couché : le menu passe à gauche. D'après la fenêtre, pas l'appareil : l'écran partagé suit. */
@Composable
fun isWide(): Boolean = LocalWindowInfo.current.containerDpSize.width >= WIDE

/** Assez large pour la liste et la fiche côte à côte. */
@Composable
fun twoPanes(): Boolean = LocalWindowInfo.current.containerDpSize.width >= TWO_PANES

/** Marge de chaque côté, qui centre le contenu sur un écran large. Une marge plutôt qu'une largeur : le doigt fait défiler la page de partout. */
@Composable
fun sideMargin(max: Dp = PAGE_WIDTH, menu: Boolean = true): Dp = maxOf(16.dp, (paneWidth(menu) - max) / 2)

/** Largeur laissée à la page, à côté du menu et de l'autre volet. */
@Composable
fun paneWidth(menu: Boolean = true): Dp = LocalPaneWidth.current ?: (LocalWindowInfo.current.containerDpSize.width - if (menu && isWide()) MENU_WIDTH else 0.dp)

/** Largeur du volet, `null` quand la page occupe tout l'écran. */
private val LocalPaneWidth = compositionLocalOf<Dp?> { null }

/** Fiche ouverte à côté de la liste. */
private val LocalOpenAnime = compositionLocalOf<Int?> { null }

/** La liste, et à sa droite la fiche ouverte, ou un aperçu. `anime` : celui qu'on y voit, pour marquer sa ligne. Trop étroit pour les deux : la fiche prend la place de la liste. */
@Composable
fun ListAndPage(open: Boolean, anime: Int?, flight: CoverFlight = remember { CoverFlight() }, list: @Composable () -> Unit, page: @Composable (beside: Boolean) -> Unit) = CompositionLocalProvider(LocalCoverFlight provides flight) {
    val window = LocalWindowInfo.current.containerDpSize.width
    val beside = open && twoPanes()
    val listWidth = (window - MENU_WIDTH) * LIST_SHARE
    val waits = remember { mutableIntStateOf(0) }
    val yields = remember { { if (waits.intValue > 0) 1f else 0f } }
    Box {
        Row {
            // Une seule place pour chacune : tourner la tablette ne perd rien
            if (!open || beside) Box(if (beside) Modifier.width(listWidth).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.End)) else Modifier.weight(1f).graphicsLayer { alpha = flight.fade(page = false) }) {
                CompositionLocalProvider(LocalPaneWidth provides listWidth.takeIf { beside }, LocalOpenAnime provides anime, LocalPull provides yields, content = list)
            }
            if (beside) VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (open) Box(if (beside) Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier.weight(1f).graphicsLayer { alpha = flight.fade(page = true) }) {
                CompositionLocalProvider(LocalPaneWidth provides (window - MENU_WIDTH - listWidth).takeIf { beside }, LocalPageWaits provides waits) { page(beside) }
            }
        }
        FlyingCover(flight)
    }
}

@Composable
fun isOpen(id: Int) = LocalOpenAnime.current == id

/** Fond de la ligne dont la fiche est ouverte à côté. Il déborde vers le bord de la carte. */
@Composable
fun Modifier.highlighted(id: Int): Modifier {
    if (!isOpen(id)) return this
    val color = MaterialTheme.colorScheme.surfaceVariant
    val border = MaterialTheme.colorScheme.outline
    return drawBehind {
        val (start, area, radius) = Triple(Offset(-8.dp.toPx(), 4.dp.toPx()), Size(size.width + 8.dp.toPx(), size.height - 8.dp.toPx()), CornerRadius(10.dp.toPx()))
        drawRoundRect(color, start, area, radius)
        drawRoundRect(border, start, area, radius, Stroke(1.dp.toPx()))
    }
}
