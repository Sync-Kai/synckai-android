package app.synckai.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice

/** Fiche AniList de l'épisode, ou la question si elle n'est pas prouvée. Rien tant que la recherche n'a pas répondu. */
@Composable
fun EntryLine(answer: EntryAnswer?, onChoose: (EntryAnswer, EntryChoice) -> Unit) {
    if (answer == null) return
    var choosing by remember(answer.series, answer.number) { mutableStateOf(false) }
    val entry = answer.entry
    val text = when {
        entry != null -> stringResource(R.string.entry_found, entry.title, entry.progress ?: 1)
        answer.choices.isEmpty() -> stringResource(R.string.entry_not_found)
        else -> stringResource(R.string.entry_question)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (answer.choices.size > 1 || (entry == null && answer.choices.isNotEmpty())) {
            TextButton(onClick = { choosing = true }) { Text(stringResource(if (entry == null) R.string.entry_choose else R.string.entry_change)) }
        }
    }
    if (choosing) {
        EntryDialog(answer.choices, onDismiss = { choosing = false }) {
            choosing = false
            onChoose(answer, it)
        }
    }
}

@Composable
private fun EntryDialog(choices: List<EntryChoice>, onDismiss: () -> Unit, onChoose: (EntryChoice) -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.entry_question), style = MaterialTheme.typography.titleLarge) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            choices.forEach { choice ->
                Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onChoose(choice) }.padding(vertical = 8.dp)) {
                    Text(choice.title, style = MaterialTheme.typography.titleMedium)
                    val details = listOfNotNull(
                        choice.format,
                        choice.year?.toString(),
                        choice.episodes?.let { pluralStringResource(R.plurals.entry_episodes, it, it) },
                        choice.progress?.let { stringResource(R.string.entry_progress, it) },
                    )
                    Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
)
