package app.synckai.android.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.synckai.android.R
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
        else if (onSignOut != null) SecondaryButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.account_sign_out)) }
    }
}
