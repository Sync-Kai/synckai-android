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

/** Un bandeau en bas de l'écran : la nouvelle version, et l'appui suivant. */
@Composable
internal fun UpdateBar(step: UpdateStep, onNext: () -> Unit, onLater: () -> Unit) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).padding(start = 16.dp),
    Arrangement.spacedBy(4.dp),
    Alignment.CenterVertically,
) {
    Text(stringResource(step.text), Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
    step.button?.let { PlainButton(onNext) { Text(stringResource(it), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) } }
    RowButton(R.drawable.ic_close, stringResource(R.string.update_later), true, 48.dp, onClick = onLater)
}

/** Dans « Aide & à propos », sous le numéro de version. */
@Composable
internal fun UpdateLine(step: UpdateStep, onNext: () -> Unit) {
    if (step == UpdateStep.NONE) return
    Hint(stringResource(step.text))
    step.button?.let { SecondaryButton(onNext, Modifier.fillMaxWidth()) { Text(stringResource(if (step == UpdateStep.NEW) R.string.update_now else it)) } }
}

private val UpdateStep.text
    get() = when (this) {
        UpdateStep.NONE, UpdateStep.NEW -> R.string.update_new
        UpdateStep.DOWNLOADING -> R.string.update_downloading
        UpdateStep.READY -> R.string.update_ready
        UpdateStep.FAILED -> R.string.update_failed
    }

private val UpdateStep.button
    get() = when (this) {
        UpdateStep.NEW -> R.string.update_start
        UpdateStep.READY -> R.string.update_install
        UpdateStep.FAILED -> R.string.update_retry
        UpdateStep.NONE, UpdateStep.DOWNLOADING -> null
    }
