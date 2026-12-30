package app.synckai.android.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import app.synckai.android.service.PlaybackListenerService

/** Les deux autorisations, avec leur utilité et leur état. L'accessibilité passe d'abord par un consentement séparé. */
@Composable
fun PermissionCards(permissions: Permissions) {
    val context = LocalContext.current
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PermissionCard(stringResource(R.string.permission_playback_title), stringResource(R.string.permission_playback_text), permissions.playback, primary = true, onOpen = { context.openPlaybackAccess() })
        PermissionCard(stringResource(R.string.permission_screen_title), stringResource(R.string.permission_screen_text), permissions.screen, primary = permissions.playback, onOpen = { context.open(Settings.ACTION_ACCESSIBILITY_SETTINGS) }) { asking = true }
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
    confirmButton = { PrimaryButton(onClick = onAccept) { Text(stringResource(R.string.consent_accept)) } },
    dismissButton = { PlainButton(onClick = onRefuse) { Text(stringResource(R.string.consent_refuse)) } },
)

/** La page de SyncKai directement (Android 11 et plus), sinon la liste des applications. */
private fun Context.openPlaybackAccess() {
    if (Build.VERSION.SDK_INT < 30) return open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    val service = ComponentName(this, PlaybackListenerService::class.java).flattenToString()
    try {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, service))
    } catch (_: ActivityNotFoundException) {
        open(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }
}

internal fun Context.open(action: String) = try {
    startActivity(Intent(action))
} catch (_: ActivityNotFoundException) {
    startActivity(Intent(Settings.ACTION_SETTINGS))
}
