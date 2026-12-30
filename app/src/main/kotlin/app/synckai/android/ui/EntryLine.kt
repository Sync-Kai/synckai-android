package app.synckai.android.ui

import app.synckai.android.core.matching.knownStart
import app.synckai.android.core.matching.startOf
import app.synckai.android.core.matching.EntryAnswers
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import kotlinx.coroutines.launch

/** Fiche AniList de l'épisode, ou la question si elle n'est pas prouvée. Rien tant que la recherche n'a pas répondu. */
@Composable
fun EntryLine(answer: EntryAnswer?, entries: EntryAnswers, onOpen: (String) -> Unit, onSearch: suspend (EntryAnswer, String) -> List<EntryChoice>?, onChoose: (EntryAnswer, EntryChoice) -> Unit) {
    if (answer == null) return
    var choosing by remember(answer.series, answer.number) { mutableStateOf(false) }
    val entry = answer.entry
    val (text, action) = when {
        entry != null -> stringResource(R.string.entry_found, entry.title, entry.progress ?: 1) to R.string.entry_change
        answer.choices.isEmpty() -> stringResource(R.string.entry_not_found) to R.string.entry_search
        else -> stringResource(R.string.entry_question) to R.string.entry_choose
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).then(if (entry == null) Modifier else Modifier.clickable(role = Role.Button) { onOpen(aniListPage(entry.id)) }))
        SecondaryButton(onClick = { choosing = true }) { Text(stringResource(action)) }
    }
    if (choosing) {
        EntryDialog(answer, entries, onDismiss = { choosing = false }, onSearch = { onSearch(answer, it) }) { choice, choices ->
            choosing = false
            onChoose(answer.copy(choices = choices), choice)
        }
    }
}

/** La fiche, puis, si la plateforme compte plus loin qu'elle, le numéro où elle commence. */
@Composable
private fun EntryDialog(answer: EntryAnswer, entries: EntryAnswers, onDismiss: () -> Unit, onSearch: suspend (String) -> List<EntryChoice>?, onChoose: (EntryChoice, List<EntryChoice>) -> Unit) {
    var sequel by remember { mutableStateOf<Pair<EntryChoice, List<EntryChoice>>?>(null) }
    var start by remember { mutableStateOf<Int?>(null) }
    val picked = sequel
    if (picked == null) AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_question), style = MaterialTheme.typography.titleLarge) },
        text = {
            EntryPicker(answer.choices, onSearch) { choice, choices ->
                if (entries.startOf(answer, choice) == null) onChoose(choice, choices) else {
                    start = entries.knownStart(answer, choice)
                    sequel = choice to choices
                }
            }
        },
        confirmButton = { PlainButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) else AlertDialog(
        onDismissRequest = onDismiss,
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { SequelStart(answer, picked.first, entries.startOf(answer, picked.first) ?: 1, start) { start = it } } },
        confirmButton = { PrimaryButton(onClick = { start?.let { onChoose(picked.first.copy(progress = answer.number - it + 1), picked.second) } }, enabled = start != null) { Text(stringResource(R.string.action_confirm)) } },
        dismissButton = { PlainButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** « Film » dit déjà « 1 épisode ». */
internal val EntryChoice.isFilm: Boolean get() = format == "MOVIE" && episodes == 1

/** Fiches proposées, et recherche avec un autre titre : la plateforme peut en utiliser un qu'AniList ne connaît pas. */
@Composable
fun EntryPicker(proposed: List<EntryChoice>, onSearch: suspend (String) -> List<EntryChoice>?, onChoose: (EntryChoice, List<EntryChoice>) -> Unit) {
    var choices by remember { mutableStateOf(proposed) }
    var typing by remember { mutableStateOf(proposed.isEmpty()) }
    Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        if (typing) TitleSearch(onSearch) { choices = it } else SecondaryButton(onClick = { typing = true }) { Text(stringResource(R.string.entry_other_title)) }
        choices.forEach { choice ->
            Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onChoose(choice, choices) }.padding(vertical = 8.dp)) {
                Text(choice.title, style = MaterialTheme.typography.titleMedium)
                val details = listOfNotNull(
                    choice.format?.let { formatText(it) },
                    choice.year?.toString(),
                    choice.episodes?.takeUnless { choice.isFilm }?.let { pluralStringResource(R.plurals.entry_episodes, it, it) },
                    choice.progress?.takeUnless { choice.isFilm }?.let { stringResource(R.string.entry_progress, it) },
                )
                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TitleSearch(onSearch: suspend (String) -> List<EntryChoice>?, onFound: (List<EntryChoice>) -> Unit) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<Int?>(R.string.entry_search_hint) }
    var searching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val canSearch = title.isNotBlank() && !searching
    fun search() {
        searching = true
        message = R.string.entry_searching
        scope.launch {
            val found = onSearch(title)
            onFound(found.orEmpty())
            message = when {
                found == null -> R.string.entry_search_failed
                found.isEmpty() -> R.string.entry_search_empty
                else -> null
            }
            searching = false
        }
    }
    OutlinedTextField(
        title,
        onValueChange = { title = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.entry_other_title)) },
        singleLine = true,
        // Le sakura est réservé à l'action principale
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.secondary,
            focusedLabelColor = MaterialTheme.colorScheme.secondary,
            cursorColor = MaterialTheme.colorScheme.secondary,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { if (canSearch) search() }),
    )
    SecondaryButton(onClick = ::search, enabled = canSearch) { Text(stringResource(R.string.entry_search)) }
    message?.let { if (searching) KaiLoading(stringResource(it), KaiFace.SEARCHING, small = true) else Hint(stringResource(it)) }
}
