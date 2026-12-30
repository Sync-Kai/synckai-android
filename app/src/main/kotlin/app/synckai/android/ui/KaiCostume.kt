package app.synckai.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.synckai.android.R
import app.synckai.android.core.kai.Costume
import app.synckai.android.core.kai.Holiday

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

/** Kai déguisé d'après le genre d'une série. Décoratif : le genre est écrit à côté. */
@Composable
internal fun DressedKai(costume: Costume, modifier: Modifier) = Kai(null, modifier, painterResource(costume.outfit))
