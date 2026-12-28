package app.synckai.android.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.synckai.android.R

/** AniList ne permet pas à une application de signaler : `onOpen` ouvre sa page. Masquer ne vaut que dans SyncKai. */
@Composable
internal fun ReportDialog(name: String, onOpen: () -> Unit, onHide: () -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(stringResource(R.string.report_member, name), style = MaterialTheme.typography.titleLarge) },
    text = { Text(stringResource(R.string.report_text), style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
        PrimaryButton(onClick = {
            onClose()
            onOpen()
        }) { Text(stringResource(R.string.talk_open)) }
    },
    dismissButton = {
        PlainButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) }
        PlainButton(onClick = {
            onClose()
            onHide()
        }) { Text(stringResource(R.string.member_hide)) }
    },
)
