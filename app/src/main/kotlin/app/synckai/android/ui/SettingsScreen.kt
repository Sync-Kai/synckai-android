package app.synckai.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.BuildConfig
import app.synckai.android.R
import app.synckai.android.core.model.Platform
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Settings
import app.synckai.android.service.Permissions
import kotlin.math.roundToInt

/** Actions de l'écran Réglages. */
class SettingsActions(
    val onSignIn: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onChange: ((Settings) -> Settings) -> Unit = {},
    val onNotification: (Boolean) -> Unit = {},
    val onShowAgain: (AnimeAnswer) -> Unit = {},
    val onClearHistory: () -> Unit = {},
    val onShareJournal: () -> Unit = {},
    val onClearJournal: () -> Unit = {},
)

@Composable
fun SettingsScreen(settings: Settings, permissions: Permissions, notAnime: List<AnimeAnswer>, account: Account?, actions: SettingsActions) = Column(
    modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        TextButton(onClick = actions.onBack) { Text(stringResource(R.string.settings_back)) }
    }

    if (account != null) {
        SectionTitle(stringResource(R.string.account_title))
        AccountPanel(account, actions.onSignIn, actions.onSignOut)
    }

    SectionTitle(stringResource(R.string.settings_platforms))
    Panel {
        for (platform in Platform.entries) {
            SwitchRow(platform.label, checked = platform !in settings.ignored, logo = { PlatformLogo(platform, 24.dp) }) { on ->
                actions.onChange { it.copy(ignored = if (on) it.ignored - platform else it.ignored + platform) }
            }
        }
    }

    SectionTitle(stringResource(R.string.settings_threshold))
    Panel { ThresholdSlider(settings.thresholdPercent) { value -> actions.onChange { it.copy(thresholdPercent = value) } } }

    SectionTitle(stringResource(R.string.settings_notification))
    Panel {
        SwitchRow(stringResource(R.string.settings_notification_switch), settings.notification && permissions.notifications, onChange = actions.onNotification)
        Text(stringResource(R.string.settings_notification_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (notAnime.isNotEmpty()) {
        SectionTitle(stringResource(R.string.settings_not_anime))
        Panel {
            Text(stringResource(R.string.settings_not_anime_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            notAnime.forEach { HiddenSeriesRow(it) { actions.onShowAgain(it) } }
        }
    }

    SectionTitle(stringResource(R.string.settings_permissions))
    PermissionCards(permissions)

    SectionTitle(stringResource(R.string.settings_history))
    ClearHistoryButton(actions.onClearHistory)

    SectionTitle(stringResource(R.string.settings_diagnostic))
    Panel {
        SwitchRow(stringResource(R.string.settings_diagnostic), settings.diagnostic) { on -> actions.onChange { it.copy(diagnostic = on) } }
        Text(stringResource(R.string.settings_diagnostic_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = actions.onShareJournal, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_share_journal)) }
        TextButton(onClick = actions.onClearJournal, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_clear_journal)) }
    }

    Text(
        stringResource(R.string.settings_version, BuildConfig.VERSION_NAME) + "\n" + stringResource(R.string.settings_affiliation),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, logo: @Composable () -> Unit = {}, onChange: (Boolean) -> Unit) = Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    logo()
    Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = null)
}

@Composable
private fun HiddenSeriesRow(hidden: AnimeAnswer, onShowAgain: () -> Unit) = Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    PlatformLogo(hidden.platform, 24.dp)
    Text(hidden.series, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    val label = stringResource(R.string.settings_show_again_label, hidden.series)
    TextButton(onClick = onShowAgain, modifier = Modifier.semantics { contentDescription = label }) { Text(stringResource(R.string.settings_show_again)) }
}

/** N'enregistre la valeur qu'au relâchement. */
@Composable
private fun ThresholdSlider(value: Int, onChange: (Int) -> Unit) {
    var shown by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val label = stringResource(R.string.settings_threshold)
    Text(stringResource(R.string.settings_threshold_text, shown.roundToInt()), style = MaterialTheme.typography.bodyMedium)
    Slider(
        value = shown,
        onValueChange = { shown = it },
        onValueChangeFinished = { onChange(shown.roundToInt()) },
        valueRange = 70f..95f,
        steps = 4,
        modifier = Modifier.semantics { contentDescription = label },
    )
}

@Composable
private fun ClearHistoryButton(onClear: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { asking = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_clear_history)) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text(stringResource(R.string.settings_clear_history_confirm), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onClear()
                }) { Text(stringResource(R.string.action_clear), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
