package app.synckai.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.kai.Costume
import app.synckai.android.core.kai.Holiday
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ce que Kai porte ce jour-là. Son expression est dessinée par-dessus. */
@get:DrawableRes
internal val Holiday.outfit: Int
    get() = when (this) {
        Holiday.NEW_YEAR -> R.drawable.kai_day_newyear
        Holiday.KINGS -> R.drawable.kai_day_kings
        Holiday.VALENTINE -> R.drawable.kai_day_valentine
        Holiday.CARNIVAL -> R.drawable.kai_day_carnival
        Holiday.APRIL_FOOLS -> R.drawable.kai_day_aprilfools
        Holiday.EASTER -> R.drawable.kai_day_easter
        Holiday.HANAMI -> R.drawable.kai_day_hanami
        Holiday.TANABATA -> R.drawable.kai_day_tanabata
        Holiday.SUMMER -> R.drawable.kai_day_summer
        Holiday.HALLOWEEN -> R.drawable.kai_day_halloween
        Holiday.CHRISTMAS -> R.drawable.kai_day_christmas
    }

/** Son expression quand il est content. */
internal val Holiday.face: KaiFace
    get() = when (this) {
        Holiday.VALENTINE -> KaiFace.LOVE
        Holiday.CARNIVAL -> KaiFace.AWAKE
        Holiday.APRIL_FOOLS -> KaiFace.WINK
        Holiday.KINGS, Holiday.HANAMI -> KaiFace.CALM
        Holiday.TANABATA -> KaiFace.STARS
        Holiday.HALLOWEEN -> KaiFace.PUMPKIN
        else -> KaiFace.HAPPY
    }

/** Son expression en fait partie : un vampire n'a pas les yeux d'un pirate. */
@get:DrawableRes
private val Costume.outfit: Int
    get() = when (this) {
        Costume.MAGICAL -> R.drawable.kai_genre_magical
        Costume.MECHA -> R.drawable.kai_genre_mecha
        Costume.MUSIC -> R.drawable.kai_genre_music
        Costume.SPORTS -> R.drawable.kai_genre_sports
        Costume.COOKING -> R.drawable.kai_genre_cooking
        Costume.HORROR -> R.drawable.kai_genre_horror
        Costume.MYSTERY -> R.drawable.kai_genre_mystery
        Costume.THRILLER -> R.drawable.kai_genre_thriller
        Costume.PSYCHOLOGICAL -> R.drawable.kai_genre_psychological
        Costume.SCI_FI -> R.drawable.kai_genre_scifi
        Costume.SUPERNATURAL -> R.drawable.kai_genre_supernatural
        Costume.ROMANCE -> R.drawable.kai_genre_romance
        Costume.DAILY -> R.drawable.kai_genre_daily
        Costume.FANTASY -> R.drawable.kai_genre_fantasy
        Costume.ADVENTURE -> R.drawable.kai_genre_adventure
        Costume.ACTION -> R.drawable.kai_genre_action
        Costume.DRAMA -> R.drawable.kai_genre_drama
        Costume.COMEDY -> R.drawable.kai_genre_comedy
    }

/** Kai déguisé d'après le genre d'une série. */
@Composable
internal fun DressedKai(costume: Costume, modifier: Modifier) = Kai(null, modifier, painterResource(costume.outfit))

/** Le temps de lire la bulle. */
private const val COSTUME_NAME = 3_000L

/** Kai déguisé ; toucher ouvre une bulle qui dit en quoi, quelques secondes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NamedKai(costume: Costume, modifier: Modifier) {
    val theme = if (costume == Costume.COOKING) stringResource(R.string.costume_cooking) else genreText(costume.genre)
    val name = stringResource(R.string.kai_costume, theme)
    val bubble = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    // Une bulle ordinaire ne reste qu'une seconde et demie, trop court pour la lire
    LaunchedEffect(bubble.isVisible) {
        if (!bubble.isVisible) return@LaunchedEffect
        delay(COSTUME_NAME)
        bubble.dismiss()
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = {
            PlainTooltip(
                // Material colle la bulle au bord de l'écran : la marge en fait partie
                modifier = Modifier.padding(horizontal = 8.dp).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
                shape = MaterialTheme.shapes.small,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(name, Modifier.padding(4.dp), style = MaterialTheme.typography.labelMedium)
            }
        },
        state = bubble,
    ) {
        // Sans surbrillance : la bulle répond déjà à l'appui
        DressedKai(costume, modifier.clickable(null, null, role = Role.Button) { scope.launch { bubble.show() } }.semantics { contentDescription = name })
    }
}
