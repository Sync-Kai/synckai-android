package app.synckai.android.ui

import app.synckai.android.core.list.ScoreFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Gap
import app.synckai.android.core.list.ListAnime
import app.synckai.android.ui.theme.Palette
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Séries proposées à la fois : de quoi avancer sans y passer la soirée. */
private const val LOT = 5

/** Années proposées d'un coup ; les plus anciennes sont derrière « Avant ». */
private const val YEARS = 11
private const val FIRST_YEAR = 1960

/** Les deux premiers rendent `false` si rien n'a été écrit. */
class FillActions(
    val onRate: suspend (ListAnime, Double) -> Boolean = { _, _ -> true },
    val onYear: suspend (ListAnime, Int) -> Boolean = { _, _ -> true },
    val onSkip: (ListAnime, Gap) -> Unit = { _, _ -> },
    val onHide: () -> Unit = {},
)

/** « À compléter » : les anciennes séries terminées sans note ou sans date de fin, cinq à la fois. Rien n'est écrit sans un appui. */
@Composable
fun FillCard(unrated: List<ListAnime>, undated: List<ListAnime>, format: ScoreFormat, actions: FillActions) {
    var open by rememberSaveable { mutableStateOf<Gap?>(null) }
    if (unrated.isEmpty() && undated.isEmpty() && open == null) return
    ActivityCard {
        for (gap in Gap.entries) {
            val left = if (gap == Gap.SCORE) unrated else undated
            if (left.isEmpty() && open != gap) continue
            val unfolded = open == gap
            FillHead(
                if (gap == Gap.SCORE) R.drawable.ic_star else R.drawable.ic_calendar,
                if (gap == Gap.SCORE) Palette.Butter else MaterialTheme.colorScheme.secondary,
                if (left.isEmpty()) stringResource(R.string.fill_nothing)
                else pluralStringResource(if (gap == Gap.SCORE) R.plurals.fill_scores else R.plurals.fill_dates, left.size, numberText(left.size)),
                unfolded,
            ) { open = if (unfolded) null else gap }
            if (unfolded) key(gap) { Lot(gap, left, format, actions) { open = null } }
        }
        if (open != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.fill_hide_text), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PlainButton(onClick = actions.onHide) { Text(stringResource(R.string.fill_hide)) }
        }
    }
}

@Composable
private fun FillHead(@DrawableRes icon: Int, tint: Color, text: String, open: Boolean, onToggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onToggle)
        .semantics { if (open) collapse { onToggle(); true } else expand { onToggle(); true } }.heightIn(min = 48.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    SmallIcon(icon, null, 20.dp, tint)
    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
    Box(Modifier.rotate(if (open) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun Lot(gap: Gap, left: List<ListAnime>, format: ScoreFormat, actions: FillActions, onClose: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    // Le même petit groupe jusqu'au bout, même quand la liste se vide derrière lui
    val lot = remember(round) { left.take(LOT) }
    val done = remember(round) { mutableStateOf(emptyMap<Int, String>()) }
    var picked by remember(round) { mutableStateOf<Int?>(null) }
    var sending by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val skipped = stringResource(R.string.fill_skipped)
    val active = lot.find { it.id == picked && it.id !in done.value } ?: lot.find { it.id !in done.value }

    fun send(anime: ListAnime, result: String, write: suspend () -> Boolean) {
        if (sending != null) return
        sending = anime.id
        failed = null
        scope.launch {
            if (write()) done.value += anime.id to result else failed = anime.id
            sending = null
        }
    }
    lot.forEach { anime ->
        key(anime.id) {
            val result = done.value[anime.id]
            if (anime == active) Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                val pass = {
                    actions.onSkip(anime, gap)
                    done.value += anime.id to skipped
                }
                if (gap == Gap.SCORE) AskScore(anime, format, sending == null, pass) { score, text -> send(anime, text) { actions.onRate(anime, score) } }
                else AskYear(anime, sending == null, pass) { year, text -> send(anime, text) { actions.onYear(anime, year) } }
                if (failed == anime.id) Text(stringResource(R.string.series_not_saved, anime.title), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            } else Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(enabled = result == null && sending == null, role = Role.Button) { picked = anime.id }.heightIn(min = 48.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                SmallCover(anime.cover, anime = anime.id, title = anime.title)
                Text(anime.title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = if (result == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                if (result != null) Text(result, style = MaterialTheme.typography.labelMedium, color = if (result == skipped) MaterialTheme.colorScheme.onSurfaceVariant else Palette.Butter)
            }
        }
    }
    if (active == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BlinkingKai(KaiFace.HAPPY, Modifier.size(56.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(stringResource(if (left.isEmpty()) R.string.fill_all_done else R.string.fill_done), style = MaterialTheme.typography.titleMedium)
                if (left.isNotEmpty()) Text(stringResource(R.string.fill_later), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
            PlainButton(onClick = onClose) { Text(stringResource(R.string.fill_stop)) }
            if (left.isNotEmpty()) SecondaryButton(onClick = { round++ }) { Text(stringResource(R.string.fill_more, numberText(minOf(left.size, LOT)))) }
        }
    }
}

@Composable
private fun Asked(anime: ListAnime, value: String, phrase: String, kai: @Composable () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    SmallCover(anime.cover, anime = anime.id, title = anime.title)
    Column(Modifier.weight(1f)) {
        Text(anime.title, style = MaterialTheme.typography.labelLarge)
        if (value.isNotEmpty()) Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(phrase, style = MaterialTheme.typography.bodySmall, color = Palette.Butter)
    }
    kai()
}

@Composable
private fun AskScore(anime: ListAnime, format: ScoreFormat, enabled: Boolean, onSkip: () -> Unit, onScore: (Double, String) -> Unit) {
    var halves by rememberSaveable { mutableIntStateOf(0) }
    val score = halves / 2.0
    val mood = scoreMood(score)
    val value = if (halves == 0) stringResource(R.string.series_not_rated) else stringResource(R.string.series_score_value, numberText(score))
    Asked(anime, value, scorePhrase(mood, R.string.fill_feeling)) { ScoreKai(mood, 56.dp) }
    Stars(halves, stringResource(R.string.rate_label, anime.title), value, format) { halves = it }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
        PlainButton(onClick = onSkip, enabled = enabled) { Text(stringResource(R.string.fill_skip)) }
        PrimaryButton(enabled = enabled && halves > 0, onClick = { onScore(score, "★ $value") }) { Text(stringResource(R.string.series_score_save)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AskYear(anime: ListAnime, enabled: Boolean, onSkip: () -> Unit, onYear: (Int, String) -> Unit) {
    var early by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    val now = remember { LocalDate.now().year }
    val years = ((anime.year ?: FIRST_YEAR).coerceAtMost(now)..now).toList()
    Asked(anime, anime.year?.let { stringResource(R.string.fill_released, it.toString()) }.orEmpty(), stringResource(R.string.fill_year)) { BlinkingKai(KaiFace.CALM, Modifier.size(56.dp)) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val cut = !early && years.size > YEARS + 1
        if (cut) ChoiceChip(stringResource(R.string.fill_before), false, Role.Button) { early = true }
        (if (cut) years.takeLast(YEARS) else years).forEach { year ->
            ChoiceChip(year.toString(), year == chosen) { chosen = year }
        }
    }
    val text = stringResource(R.string.fill_finished, chosen.toString())
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
        PlainButton(onClick = onSkip, enabled = enabled) { Text(stringResource(R.string.fill_skip)) }
        PrimaryButton(enabled = enabled && chosen != null, onClick = { chosen?.let { onYear(it, text) } }) { Text(stringResource(R.string.schedule_delay_save)) }
    }
}
