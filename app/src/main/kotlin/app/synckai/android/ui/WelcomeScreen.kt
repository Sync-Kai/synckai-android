package app.synckai.android.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.service.Permissions

@Composable
fun WelcomeScreen(permissions: Permissions, onMove: () -> Unit = {}, onContinue: () -> Unit) = Column(
    modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(FORM_WIDTH, menu = false), vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
) {
    Image(painterResource(R.drawable.kai), contentDescription = null, modifier = Modifier.size(80.dp))
    Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    Text(stringResource(R.string.welcome_intro), style = MaterialTheme.typography.bodyLarge)
    PermissionCards(permissions)
    if (!permissions.notifications) Text(stringResource(R.string.welcome_notifications), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (permissions.all) {
        PrimaryButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_continue)) }
    } else {
        PlainButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_later)) }
    }
    PlainButton(onClick = onMove, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_copy)) }
}
