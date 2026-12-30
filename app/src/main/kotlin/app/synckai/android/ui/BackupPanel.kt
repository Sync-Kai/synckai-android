package app.synckai.android.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.IOException
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import android.content.Context
import android.content.ActivityNotFoundException
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import app.synckai.android.data.BACKUP_MAX_BYTES
import app.synckai.android.data.BACKUP_TYPE
import app.synckai.android.service.AutoCopyState
import app.synckai.android.service.CopyProblem
import app.synckai.android.service.write
import app.synckai.android.data.readBackup
import app.synckai.android.data.BackupReading
import app.synckai.android.AppContainer
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.matching.chosen
import app.synckai.android.data.Backup
import app.synckai.android.data.BackupError
import java.text.DateFormat
import java.util.Date

/** `note` : issue du dernier export ou import ; `pending` : fichier lu, à confirmer. */
data class BackupState(@param:StringRes val note: Int? = null, val failed: Boolean = false, val pending: Backup? = null)

/** `onRestore` : avec ou sans les réglages du fichier ; `onAuto` : copie automatique, `true` demande toujours un dossier. */
class BackupActions(val onExport: () -> Unit = {}, val onImport: () -> Unit = {}, val onRestore: (Boolean) -> Unit = {}, val onCancel: () -> Unit = {}, val onAuto: (Boolean) -> Unit = {})

val BackupError.message
    get() = when (this) {
        BackupError.TOO_LARGE -> R.string.backup_too_large
        BackupError.INVALID -> R.string.backup_invalid
        BackupError.OTHER_FILE -> R.string.backup_other_file
        BackupError.VERSION -> R.string.backup_version
        BackupError.CORRUPTED -> R.string.backup_corrupted
    }

@Composable
fun BackupPanel(state: BackupState, actions: BackupActions, auto: AutoCopyState = AutoCopyState()) {
    Panel {
        Hint(stringResource(R.string.backup_help))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(onClick = actions.onExport, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.backup_export)) }
            SecondaryButton(onClick = actions.onImport, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.backup_import)) }
        }
        BackupResult(state, actions)
    }
    SettingsCard {
        val text = if (auto.on && auto.last > 0) stringResource(R.string.auto_copy_last, DateFormat.getDateInstance(DateFormat.LONG).format(Date(auto.last))) else stringResource(R.string.auto_copy_text)
        SwitchRow(stringResource(R.string.auto_copy), auto.on, text, onChange = actions.onAuto)
        if (auto.on && auto.problem != null) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            Notice(stringResource(if (auto.problem == CopyProblem.LOST) R.string.auto_copy_lost else R.string.auto_copy_failed), MaterialTheme.colorScheme.error)
            SecondaryButton(onClick = { actions.onAuto(true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.auto_copy_folder)) }
        }
    }
}

/** Issue de l'export ou de l'import, et confirmation du fichier lu. */
@Composable
internal fun BackupResult(state: BackupState, actions: BackupActions) {
    state.note?.let { Notice(stringResource(it), if (state.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) }
    state.pending?.let { RestoreDialog(it, actions) }
}

@Composable
private fun RestoreDialog(backup: Backup, actions: BackupActions) {
    var withSettings by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = actions.onCancel,
        title = { Text(stringResource(R.string.backup_contents), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.backup_exported_at, DateFormat.getDateInstance(DateFormat.LONG).format(Date(backup.exportedAt)), backup.app), style = MaterialTheme.typography.bodyMedium)
                listOf(
                    R.string.settings_matches to backup.entries.chosen().size,
                    R.string.settings_not_anime to backup.settings.excluded.size + backup.animes.values.count { !it.anime },
                    R.string.settings_history to backup.history.size,
                ).forEach { (label, count) -> Text("${stringResource(label)} · ${numberText(count)}", style = MaterialTheme.typography.bodyMedium) }
                Hint(stringResource(R.string.backup_merge))
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(withSettings, role = Role.Checkbox) { withSettings = it }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Checkbox(withSettings, null, colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.secondary, checkmarkColor = MaterialTheme.colorScheme.onSecondary))
                    Text(stringResource(R.string.backup_with_settings), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        confirmButton = { PlainButton(onClick = { actions.onRestore(withSettings) }) { Text(stringResource(R.string.backup_import), color = MaterialTheme.colorScheme.primary) } },
        dismissButton = { PlainButton(onClick = actions.onCancel) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Choix du fichier par Android : SyncKai n'a accès à aucun autre. */
@Composable
fun rememberBackup(container: AppContainer, onState: (BackupState) -> Unit): BackupActions {
    val context = LocalContext.current
    val show by rememberUpdatedState(onState)
    val pending = remember { mutableStateOf<Backup?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_TYPE)) { uri ->
        if (uri != null) container.scope.launch {
            val text = container.backup()
            val written = withContext(Dispatchers.IO) { context.write(uri, text) }
            show(BackupState(if (written) R.string.backup_exported else R.string.backup_export_failed, failed = !written))
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) container.scope.launch {
            val reading = withContext(Dispatchers.IO) { context.readText(uri)?.let(::readBackup) }
            pending.value = (reading as? BackupReading.Found)?.backup
            show(
                when (reading) {
                    is BackupReading.Found -> BackupState(pending = reading.backup)
                    is BackupReading.Failed -> BackupState(reading.error.message, failed = true)
                    null -> BackupState(R.string.backup_unreadable, failed = true)
                },
            )
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) container.autoCopy.choose(uri.toString(), System.currentTimeMillis())
    }
    val name = stringResource(R.string.backup_file, LocalDate.now().toString())
    return BackupActions(
        onExport = { export.open(name) { show(BackupState(R.string.backup_export_failed, failed = true)) } },
        // Certains gestionnaires de fichiers ne donnent pas son type à un .json
        onImport = { import.open(arrayOf("*/*")) { show(BackupState(R.string.backup_unreadable, failed = true)) } },
        onRestore = { withSettings ->
            val backup = pending.value
            show(BackupState())
            if (backup != null) container.scope.launch {
                val done = try {
                    container.restore(backup, withSettings)
                    true
                } catch (_: IOException) {
                    false
                }
                show(BackupState(if (done) R.string.backup_done else R.string.backup_failed, failed = !done))
            }
        },
        onCancel = { show(BackupState()) },
        onAuto = { on -> if (on) folder.open(null) { show(BackupState(R.string.backup_export_failed, failed = true)) } else container.autoCopy.stop() },
    )
}

/** Un appareil peut n'avoir aucun sélecteur de fichiers. */
private fun <T> ActivityResultLauncher<T>.open(input: T, onMissing: () -> Unit) = try {
    launch(input)
} catch (_: ActivityNotFoundException) {
    onMissing()
}

/** Pas plus d'un octet au-delà de la limite : `readBackup` refuse alors le fichier. */
private fun Context.readText(uri: Uri): String? = try {
    contentResolver.openInputStream(uri)?.use { it.readUpTo(BACKUP_MAX_BYTES + 1).decodeToString() }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

private fun InputStream.readUpTo(max: Int): ByteArray {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (bytes.size() < max) {
        val count = read(buffer, 0, minOf(buffer.size, max - bytes.size()))
        if (count < 0) break
        bytes.write(buffer, 0, count)
    }
    return bytes.toByteArray()
}
