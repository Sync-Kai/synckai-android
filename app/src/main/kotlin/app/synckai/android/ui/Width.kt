package app.synckai.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val WIDE = 840.dp
private val PAGE_WIDTH = 720.dp

/** Pages d'un seul bloc : bienvenue et connexion. */
val FORM_WIDTH = 480.dp

val MENU_WIDTH = 88.dp

/** Tablette, ou téléphone couché : le menu passe à gauche. D'après la fenêtre, pas l'appareil : l'écran partagé suit. */
@Composable
fun isWide(): Boolean = LocalWindowInfo.current.containerDpSize.width >= WIDE

/** Marge de chaque côté, qui centre le contenu sur un écran large. Une marge plutôt qu'une largeur : le doigt fait défiler la page de partout. */
@Composable
fun sideMargin(max: Dp = PAGE_WIDTH, menu: Boolean = true): Dp {
    val width = LocalWindowInfo.current.containerDpSize.width - if (menu && isWide()) MENU_WIDTH else 0.dp
    return maxOf(16.dp, (width - max) / 2)
}
