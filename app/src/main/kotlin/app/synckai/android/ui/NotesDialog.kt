package app.synckai.android.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.synckai.android.R
import app.synckai.android.core.list.Series
import app.synckai.android.service.SeriesNotes

/** AniList refuse un commentaire plus long ; MyAnimeList n'annonce pas de limite. */
private const val NOTES_MAX = 6000

/** Commentaire d'une série, ouvert depuis « Mes séries » ou depuis sa fiche. */
@Composable
fun NotesDialog(notes: SeriesNotes, onSave: (Series, String) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable(notes.series.id, notes.text, notes.draft) { mutableStateOf(notes.draft ?: notes.text.orEmpty()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(notes.series.title, style = MaterialTheme.typography.titleLarge) },
        text = {
            when {
                notes.failed -> Text(stringResource(R.string.notes_failed), style = MaterialTheme.typography.bodyMedium)
                notes.text == null -> Text(stringResource(R.string.notes_loading), style = MaterialTheme.typography.bodyMedium)
                else -> OutlinedTextField(
                    text,
                    onValueChange = { text = it.take(NOTES_MAX) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.notes_title)) },
                    minLines = 3,
                    maxLines = 8,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.secondary,
                        focusedLabelColor = MaterialTheme.colorScheme.secondary,
                        cursorColor = MaterialTheme.colorScheme.secondary,
                    ),
                )
            }
        },
        confirmButton = { if (notes.text != null) PrimaryButton(enabled = text.trim() != notes.text.trim(), onClick = { onSave(notes.series, text) }) { Text(stringResource(R.string.schedule_delay_save)) } },
        dismissButton = { PlainButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } },
    )
}
