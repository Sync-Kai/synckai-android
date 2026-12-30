package app.synckai.android.ui

import androidx.compose.runtime.remember
import app.synckai.android.core.profile.guess
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.profile.Guess
import app.synckai.android.core.profile.GuessGame
import app.synckai.android.core.profile.MAX_HINTS
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import java.time.LocalDate

/** `load` : toute la liste AniList, `null` en cas d'échec. `game` : la partie gardée. */
class GuessActions(val load: suspend () -> List<YearEntry>?, val game: GuessGame, val onChange: ((GuessGame) -> GuessGame) -> Unit, val onAnime: (Int) -> Unit)

/** Largeur en pixels de l'affiche floutée, à chaque indice : agrandie, elle reste floue sur tous les Android. */
private val BLURRED = listOf(7, 12, 22)

/** Entrée du jeu dans le profil. La liste n'est lue qu'à l'ouverture. */
@Composable
fun GuessCard(today: LocalDate, actions: GuessActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    val day = today.toEpochDay()
    val streak = actions.game.streakOn(day)
    val won = actions.game.guess?.let { it.day == day && it.won } == true
    Panel {
        val title = stringResource(R.string.guess_title)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Kai(if (won) KaiFace.HAPPY else KaiFace.SEARCHING, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    if (won) stringResource(R.string.guess_tomorrow) else if (streak > 0) stringResource(R.string.guess_streak, streak) else stringResource(R.string.guess_open),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Trouvé, le jeu du jour se revoit ; il n'attire plus l'œil
            if (won) PlainButton(onClick = { open = true }) { Text(stringResource(R.string.guess_again)) }
            else PrimaryButton(onClick = { open = true }) { Text(stringResource(R.string.guess_play)) }
        }
    }
    if (open) ListDialog(R.string.guess_title, actions.load, { open = false }) { list ->
        LaunchedEffect(list, day) { actions.onChange { it.on(day, list) } }
        val guess = actions.game.guess?.takeIf { it.day == day }
        // Le jeu du jour s'enregistre : ne pas dire entre-temps qu'il n'y en a pas
        if (guess == null && remember(list, day) { list.guess(day) } != null) return@ListDialog
        GuessPage(guess, list.find { it.id == guess?.anime }, streak, { actions.onChange(GuessGame::hint) }, { id -> actions.onChange { it.answer(id) } }, {
            open = false
            actions.onAnime(it)
        }) { open = false }
    }
}

/** `guess` : `null` sans assez d'animes terminés. */
@Composable
internal fun GuessPage(guess: Guess?, anime: YearEntry?, streak: Int, onHint: () -> Unit, onAnswer: (Int) -> Unit, onAnime: (Int) -> Unit, onClose: () -> Unit) = Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp)) {
        BackLine(stringResource(R.string.nav_profile), stringResource(R.string.guess_title), onClose)
        if (guess == null || anime == null) {
            Panel { Hint(stringResource(R.string.guess_none)) }
            return@Column
        }
        if (streak > 0) Text(stringResource(R.string.guess_streak, streak), style = MaterialTheme.typography.labelMedium, color = Palette.Butter)
        Poster(anime.cover, guess)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Kai(if (guess.won) KaiFace.HAPPY else if (guess.tried.isEmpty()) KaiFace.SEARCHING else KaiFace.MEH, Modifier.size(48.dp))
            Text(
                when {
                    guess.won && anime.score > 0 -> stringResource(R.string.guess_won_score, numberText(anime.score))
                    guess.won -> stringResource(R.string.guess_won)
                    guess.tried.isNotEmpty() -> stringResource(R.string.guess_wrong)
                    else -> stringResource(R.string.guess_ask)
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        guess.choices.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                row.forEach { choice ->
                    val right = guess.won && choice.id == guess.anime
                    val open = !guess.won && choice.id !in guess.tried
                    SecondaryButton(onClick = { onAnswer(choice.id) }, Modifier.weight(1f).heightIn(min = 56.dp), enabled = open) {
                        if (right) SmallIcon(R.drawable.ic_check, null, 16.dp, Palette.Mint)
                        // Le gris d'un bouton désactivé (1,8 pour 1 en clair) rendrait les autres titres illisibles
                        Text(choice.title, style = MaterialTheme.typography.labelMedium, color = if (right) Palette.Mint else if (open) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = if (right) 8.dp else 0.dp))
                    }
                }
            }
        }
        if (guess.won) PrimaryButton(onClick = { onAnime(guess.anime) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.series_open_entry)) }
        else PlainButton(onClick = onHint, Modifier.fillMaxWidth(), enabled = guess.hints < MAX_HINTS) { Text(stringResource(if (guess.hints < MAX_HINTS) R.string.guess_hint else R.string.guess_no_hint)) }
    }
}

@Composable
private fun Poster(cover: String?, guess: Guess) = Box(Modifier.fillMaxWidth(), Alignment.Center) {
    val width = BLURRED[guess.hints].takeUnless { guess.won }
    val request = ImageRequest.Builder(LocalContext.current).data(cover).crossfade(true).apply { if (width != null) size(width, width * 10 / 7).precision(Precision.EXACT) }.build()
    val label = stringResource(if (guess.won) R.string.guess_cover else R.string.guess_blurred)
    AsyncImage(
        request, label,
        Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(0.7f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).then(if (width == null) Modifier else Modifier.blur(12.dp)),
        contentScale = ContentScale.Crop,
    )
}
