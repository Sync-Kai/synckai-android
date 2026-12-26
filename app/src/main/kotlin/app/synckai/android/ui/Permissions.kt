package app.synckai.android.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.service.Permissions

/** Les deux autorisations, avec leur utilité et leur état. L'accessibilité passe d'abord par un consentement séparé. */
@Composable
fun PermissionCards(permissions: Permissions) {
    val context = LocalContext.current
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PermissionCard(stringResource(R.string.permission_playback_title), stringResource(R.string.permission_playback_text), permissions.playback) {
            context.open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        PermissionCard(stringResource(R.string.permission_screen_title), stringResource(R.string.permission_screen_text), permissions.screen) { asking = true }
        if (!permissions.all) {
            Text(stringResource(R.string.permission_restricted_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (asking) {
        ScreenReadingConsent(
            onAccept = {
                asking = false
                context.open(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            },
            onRefuse = { asking = false },
        )
    }
}

@Composable
fun ScreenReadingConsent(onAccept: () -> Unit, onRefuse: () -> Unit) = AlertDialog(
    onDismissRequest = onRefuse,
    title = { Text(stringResource(R.string.consent_title), style = MaterialTheme.typography.titleLarge) },
    text = { Text(stringResource(R.string.consent_text), style = MaterialTheme.typography.bodyMedium) },
    confirmButton = { Button(onClick = onAccept) { Text(stringResource(R.string.consent_accept)) } },
    dismissButton = { TextButton(onClick = onRefuse) { Text(stringResource(R.string.consent_refuse)) } },
)

private fun Context.open(action: String) = try {
    startActivity(Intent(action))
} catch (_: ActivityNotFoundException) {
    startActivity(Intent(Settings.ACTION_SETTINGS))
}
