package app.synckai.android.ui

import app.synckai.android.core.matching.knownStart
import app.synckai.android.core.matching.startOf
import app.synckai.android.core.matching.EntryAnswers
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.sync.Doubt
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Watched
import app.synckai.android.ui.theme.Palette
import kotlinx.coroutines.launch

internal val Doubt.reason
    get() = when (this) {
        Doubt.SERIES -> R.string.review_no_series
        Doubt.ANIME -> R.string.review_anime
        Doubt.NOT_FOUND -> R.string.review_not_found
        Doubt.ENTRY -> R.string.review_entry
        Doubt.EPISODE -> R.string.review_episode
        Doubt.JUMP -> R.string.review_jump
        Doubt.OLD -> R.string.review_old
        Doubt.MANUAL -> R.string.review_manual
    }

/** Carte « À vérifier » de l'extension. `doubt` : `null` pour une correction demandée par la personne. */
@Composable
fun ReviewCard(watched: Watched, doubt: Doubt?, answer: EntryAnswer?, entries: EntryAnswers, actions: ActivityActions, onWhy: () -> Unit, onIgnore: () -> Unit, onConfirm: (EntryAnswer, EntryChoice) -> Unit) = ActivityCard(Palette.Butter.copy(alpha = 0.3f)) {
    Column(Modifier.asksWhy(onWhy), Arrangement.spacedBy(4.dp)) {
        Text("${episodeLabel(watched)} · ${watched.platform.label}", style = MaterialTheme.typography.labelLarge)
        if (doubt != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallIcon(R.drawable.ic_triangle, null, 14.dp, Palette.Butter)
                Text(stringResource(doubt.reason), style = MaterialTheme.typography.bodySmall, color = Palette.Butter)
            }
        }
        // Une fiche déjà remplie n'est jamais vidée : la personne le fait sur AniList
        val sent = watched.sync?.takeIf { doubt == null && it.result == SyncResult.SAVED }
        if (sent?.title != null && sent.progress != null) Hint(stringResource(R.string.review_previous, sent.title.orEmpty(), sent.progress ?: 0))
    }
    when {
        doubt == Doubt.SERIES || answer == null -> Buttons { PlainButton(onClick = onIgnore) { Text(stringResource(R.string.review_ignore)) } }
        doubt == Doubt.ANIME -> Buttons {
            PlainButton(onClick = { actions.onExclude(watched) }) { Text(stringResource(R.string.review_not_anime)) }
            PrimaryButton(onClick = { actions.onAnime(watched) }) { Text(stringResource(R.string.review_is_anime)) }
        }
        else -> Entries(watched, answer, entries, actions, onIgnore, onConfirm)
    }
}

@Composable
private fun Buttons(content: @Composable () -> Unit) = FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp, Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) { content() }

@Composable
private fun ColumnScope.Entries(watched: Watched, answer: EntryAnswer, entries: EntryAnswers, actions: ActivityActions, onIgnore: () -> Unit, onConfirm: (EntryAnswer, EntryChoice) -> Unit) {
    val proposed = remember(answer) { (listOfNotNull(answer.entry) + answer.choices).distinctBy { it.id to it.progress } }
    var found by remember(answer) { mutableStateOf<List<EntryChoice>?>(null) }
    var chosen by remember(answer) { mutableStateOf(proposed.firstOrNull()) }
    fun numberIn(choice: EntryChoice?): String {
        if (choice == null || entries.startOf(answer, choice) == null) return (choice?.progress ?: answer.number).toString()
        // Vide quand rien ne dit où elle commence : la grille le demande
        return entries.knownStart(answer, choice)?.let { (answer.number - it + 1).toString() }.orEmpty()
    }
    var number by remember(answer) { mutableStateOf(numberIn(chosen)) }
    val results = found.orEmpty().filter { it !in proposed }
    val candidates: @Composable (List<EntryChoice>) -> Unit = { choices ->
        choices.forEach { choice ->
            Candidate(choice, choice == chosen, twice = choices.count { it.id == choice.id } > 1) {
                chosen = choice
                number = numberIn(choice)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (proposed.isEmpty() && results.isEmpty()) Hint(stringResource(R.string.review_no_candidates))
        candidates(proposed)
    }
    Search({ actions.onSearch(answer, it) }) { found = it }
    if (found != null) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitle(stringResource(R.string.review_results, results.size))
        candidates(results)
    }
    val total = chosen?.episodes
    val progress = number.trim().toIntOrNull()?.takeIf { it >= 1 && it <= (total ?: Int.MAX_VALUE) }
    // La question reste ouverte pendant que la personne écrit un autre numéro
    val sequel = chosen?.let { choice -> (entries.startOf(answer, choice) ?: progress?.let { entries.startOf(answer, choice.copy(progress = it)) })?.let { choice to it } }
    if (sequel != null) SequelStart(answer, sequel.first, sequel.second, progress?.let { answer.number - it + 1 }) { number = (answer.number - it + 1).toString() }
    val wrong = progress == null && (number.isNotBlank() || sequel == null)
    val label = stringResource(R.string.review_number)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        CompactField(number, { number = it }, Modifier.width(72.dp).semantics { contentDescription = label }, isError = wrong, keyboard = KeyboardType.Number)
        if (total != null) Text("/ $total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (wrong) {
        Text(
            if (total == null) stringResource(R.string.review_number_min) else stringResource(R.string.review_number_range, total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Buttons {
        PlainButton(onClick = { actions.onExclude(watched) }) { Text(stringResource(R.string.review_exclude)) }
        PlainButton(onClick = onIgnore) { Text(stringResource(R.string.review_ignore)) }
        PrimaryButton(
            enabled = chosen != null && progress != null,
            onClick = {
                // Les fiches trouvées restent proposées pour l'épisode suivant
                chosen?.let { onConfirm(answer.copy(choices = proposed + results), it.copy(progress = progress)) }
            },
        ) { Text(stringResource(R.string.action_confirm)) }
    }
}

/** `twice` : la même fiche est proposée avec deux numéros d'épisode. */
@Composable
private fun Candidate(choice: EntryChoice, selected: Boolean, twice: Boolean, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val color = if (selected) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .border(1.dp, color, shape).selectable(selected, role = Role.RadioButton, onClick = onSelect).padding(horizontal = 8.dp, vertical = 4.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        SmallCover(choice.cover)
        Column(Modifier.weight(1f)) {
            Text(choice.title, style = MaterialTheme.typography.labelMedium)
            val details = listOfNotNull(
                choice.format?.let { formatText(it) },
                choice.episodes?.takeUnless { choice.isFilm }?.let { stringResource(R.string.review_episodes, it) },
                choice.year?.toString(),
                choice.progress?.takeIf { twice }?.let { stringResource(R.string.entry_progress, it) },
            )
            Text(details.joinToString(" · ").ifEmpty { "—" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.size(18.dp).clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.secondary else Color.Transparent).border(2.dp, if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline, CircleShape), Alignment.Center) {
            if (selected) SmallIcon(R.drawable.ic_check, null, 12.dp, MaterialTheme.colorScheme.onSecondary)
        }
    }
}

@Composable
private fun Search(onSearch: suspend (String) -> List<EntryChoice>?, onFound: (List<EntryChoice>) -> Unit) {
    var title by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val canSearch = title.isNotBlank() && !searching
    fun search() {
        searching = true
        scope.launch {
            val found = onSearch(title)
            failed = found == null
            if (found != null) onFound(found)
            searching = false
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        CompactField(title, { title = it }, Modifier.weight(1f), stringResource(R.string.review_search), action = ImeAction.Search) { if (canSearch) search() }
        RowButton(R.drawable.ic_search, stringResource(R.string.entry_search), canSearch, onClick = ::search)
    }
    if (searching) KaiLoading(stringResource(R.string.entry_searching), KaiFace.SEARCHING, small = true)
    else if (failed) Text(stringResource(R.string.entry_search_failed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
}
