package app.synckai.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.sync.SendState
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account

/** Connexion à AniList. `onSignOut` seulement dans les réglages ; à l'accueil, rien n'est affiché une fois connecté. */
@Composable
fun AccountPanel(account: Account, onSignIn: () -> Unit, onSignOut: (() -> Unit)? = null) {
    if (account.connected && onSignOut == null) return
    val text = when {
        account.connected -> R.string.account_active
        account.expired -> R.string.account_expired
        else -> R.string.account_offer
    }
    Panel {
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!account.connected) Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.account_sign_in)) }
        else if (onSignOut != null) OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.account_sign_out)) }
    }
}

/** Où en est l'envoi d'un épisode terminé, ou la question si SyncKai ne l'envoie pas seul. */
@Composable
fun ListLine(watched: Watched, state: SendState, onConfirm: () -> Unit) {
    val asked = watched.sync?.result == SyncResult.ASK
    val text = when (state) {
        SendState.NO_ENTRY -> return
        SendState.READY -> R.string.list_waiting
        SendState.TO_CONFIRM -> if (asked) R.string.list_finale_question else R.string.list_question
        SendState.DONE -> if (watched.sync?.result == SyncResult.SAVED) R.string.list_saved else R.string.list_already_there
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (state == SendState.TO_CONFIRM) TextButton(onClick = onConfirm) { Text(stringResource(R.string.list_add)) }
    }
}
