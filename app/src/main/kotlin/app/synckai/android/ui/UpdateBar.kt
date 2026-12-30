package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.service.UpdateStep

/** « La nouvelle version est prête », « Redémarrer ». */
@Composable
internal fun UpdateBar(onRestart: () -> Unit, onLater: () -> Unit) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).padding(start = 16.dp),
    Arrangement.spacedBy(4.dp),
    Alignment.CenterVertically,
) {
    Text(stringResource(R.string.update_ready), Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
    PlainButton(onRestart) { Text(stringResource(R.string.update_restart), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
    RowButton(R.drawable.ic_close, stringResource(R.string.update_later), true, 48.dp, onClick = onLater)
}

/** Dans « Aide & à propos », sous le numéro de version. */
@Composable
internal fun UpdateLine(step: UpdateStep, onUpdate: () -> Unit) = when (step) {
    UpdateStep.NONE -> Unit
    UpdateStep.DOWNLOADING -> Hint(stringResource(R.string.update_downloading))
    UpdateStep.NEW, UpdateStep.READY -> SecondaryButton(onUpdate, Modifier.fillMaxWidth()) { Text(stringResource(if (step == UpdateStep.NEW) R.string.update_now else R.string.update_restart_long)) }
}
