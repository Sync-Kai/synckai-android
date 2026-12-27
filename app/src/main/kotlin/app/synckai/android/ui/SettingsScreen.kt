package app.synckai.android.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.BuildConfig
import app.synckai.android.R
import app.synckai.android.core.model.Platform
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.Settings
import app.synckai.android.service.Permissions
import app.synckai.android.ui.theme.Palette
import kotlin.math.roundToInt

/** Actions de l'écran Réglages. */
class SettingsActions(
    val onSignIn: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onChange: ((Settings) -> Settings) -> Unit = {},
    val onNotification: (Boolean) -> Unit = {},
    val onSyncNotification: (Boolean) -> Unit = {},
    val onSequelNotification: (Boolean) -> Unit = {},
    val onShowAgain: (AnimeAnswer) -> Unit = {},
    /** Série exclue par sa fiche AniList. */
    val onReactivate: (Int) -> Unit = {},
    val onClearHistory: () -> Unit = {},
    val onShareJournal: () -> Unit = {},
    val onClearJournal: () -> Unit = {},
)

/** Pages des réglages, comme dans l'extension. `parent` : où ramène la flèche. */
private enum class Page(@StringRes val title: Int, val parent: Page? = null) {
    HOME(R.string.settings_title),
    ACCOUNTS(R.string.settings_accounts, HOME),
    SYNC(R.string.settings_sync, HOME),
    EXCLUDED(R.string.settings_not_anime, SYNC),
    PLATFORMS(R.string.settings_platforms, HOME),
    PERMISSIONS(R.string.settings_permissions, HOME),
    DATA(R.string.settings_data, HOME),
    HELP(R.string.settings_help, HOME),
}

@Composable
fun SettingsScreen(settings: Settings, permissions: Permissions, notAnime: List<AnimeAnswer>, account: Account, actions: SettingsActions) {
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    val parent = page.parent
    BackHandler(enabled = parent != null) { page = parent ?: Page.HOME }
    key(page) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (parent == null) ScreenTitle(stringResource(page.title)) else BackLine(stringResource(parent.title), stringResource(page.title)) { page = parent }
            when (page) {
                Page.HOME -> Home(settings, permissions, account, actions) { page = it }
                Page.ACCOUNTS -> {
                    SectionTitle(stringResource(R.string.account_title))
                    AccountPanel(account, actions.onSignIn, actions.onSignOut)
                }
                Page.SYNC -> {
                    SectionTitle(stringResource(R.string.settings_threshold))
                    Panel { ThresholdSlider(settings.thresholdPercent) { value -> actions.onChange { it.copy(thresholdPercent = value) } } }
                    SectionTitle(stringResource(R.string.settings_per_series))
                    SettingsCard { SettingsRow(stringResource(R.string.settings_not_anime), stringResource(R.string.settings_excluded_row), summary = (notAnime.size + settings.excluded.size).toString()) { page = Page.EXCLUDED } }
                }
                Page.EXCLUDED -> {
                    SectionTitle(stringResource(R.string.settings_never_synced))
                    if (notAnime.isEmpty() && settings.excluded.isEmpty()) Panel { Hint(stringResource(R.string.settings_excluded_empty)) } else Panel {
                        Hint(stringResource(R.string.settings_not_anime_text))
                        notAnime.forEach { ExcludedRow(it.series, it.platform) { actions.onShowAgain(it) } }
                        settings.excluded.forEach { (id, title) -> ExcludedRow(title, null) { actions.onReactivate(id) } }
                    }
                }
                Page.PLATFORMS -> SettingsCard {
                    Platform.entries.forEachIndexed { index, platform ->
                        if (index > 0) RowDivider()
                        SwitchRow(platform.label, checked = platform !in settings.ignored, logo = { PlatformLogo(platform, 28.dp) }) { on ->
                            actions.onChange { it.copy(ignored = if (on) it.ignored - platform else it.ignored + platform) }
                        }
                    }
                }
                Page.PERMISSIONS -> PermissionCards(permissions)
                Page.DATA -> {
                    SectionTitle(stringResource(R.string.settings_history))
                    ClearHistoryButton(actions.onClearHistory)
                }
                Page.HELP -> Help(settings, actions)
            }
        }
    }
}

/** Carte du compte, accès rapide, puis les catégories. */
@Composable
private fun Home(settings: Settings, permissions: Permissions, account: Account, actions: SettingsActions, onOpen: (Page) -> Unit) {
    val (summary, tone) = when {
        account.connected -> R.string.settings_connected to Palette.Mint
        account.expired -> R.string.settings_expired to MaterialTheme.colorScheme.error
        else -> R.string.settings_no_account to MaterialTheme.colorScheme.onSurfaceVariant
    }
    SettingsCard { SettingsRow(stringResource(Page.ACCOUNTS.title), stringResource(summary), R.drawable.ic_user, tone, dot = true) { onOpen(Page.ACCOUNTS) } }
    SettingsCard {
        SwitchRow(stringResource(R.string.settings_notification_switch), settings.notification && permissions.notifications, stringResource(R.string.settings_notification_text), onChange = actions.onNotification)
        RowDivider()
        SwitchRow(stringResource(R.string.settings_sync_notification), settings.syncNotification && permissions.notifications, stringResource(R.string.settings_sync_notification_text), onChange = actions.onSyncNotification)
        RowDivider()
        SwitchRow(stringResource(R.string.settings_sequel_notification), settings.sequelNotification && permissions.notifications, stringResource(R.string.settings_sequel_notification_text), onChange = actions.onSequelNotification)
    }
    SettingsCard {
        SettingsRow(stringResource(Page.SYNC.title), stringResource(R.string.settings_sync_summary, settings.thresholdPercent), R.drawable.ic_sync, Palette.Lavender) { onOpen(Page.SYNC) }
        RowDivider()
        val active = Platform.entries.count { it !in settings.ignored }
        SettingsRow(stringResource(Page.PLATFORMS.title), pluralStringResource(R.plurals.settings_platforms_summary, active, active, Platform.entries.size), R.drawable.ic_monitor, Palette.Mint) { onOpen(Page.PLATFORMS) }
        RowDivider()
        val allowed = permissions.all
        SettingsRow(
            stringResource(Page.PERMISSIONS.title),
            stringResource(if (allowed) R.string.settings_permissions_all else R.string.settings_permissions_missing),
            if (allowed) R.drawable.ic_check else R.drawable.ic_triangle,
            if (allowed) Palette.Mint else Palette.Butter,
        ) { onOpen(Page.PERMISSIONS) }
    }
    SettingsCard {
        SettingsRow(stringResource(Page.DATA.title), stringResource(R.string.settings_history), R.drawable.ic_folder, Palette.Muted) { onOpen(Page.DATA) }
        RowDivider()
        SettingsRow(stringResource(Page.HELP.title), stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), R.drawable.ic_help, Palette.Muted) { onOpen(Page.HELP) }
    }
}

@Composable
private fun Help(settings: Settings, actions: SettingsActions) {
    SectionTitle(stringResource(R.string.settings_diagnostic))
    SettingsCard {
        SwitchRow(stringResource(R.string.settings_diagnostic), settings.diagnostic) { on -> actions.onChange { it.copy(diagnostic = on) } }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            Hint(stringResource(R.string.settings_diagnostic_text))
            SecondaryButton(onClick = actions.onShareJournal, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_share_journal)) }
            PlainButton(onClick = actions.onClearJournal, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_clear_journal)) }
        }
    }
    SectionTitle(stringResource(R.string.settings_about))
    Panel {
        Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium)
        Hint(stringResource(R.string.settings_affiliation))
    }
}

/** « ← Réglages », le titre de la page au milieu. */
@Composable
private fun BackLine(parent: String, title: String, onBack: () -> Unit) = Box(Modifier.fillMaxWidth().heightIn(min = 40.dp), Alignment.Center) {
    val label = stringResource(R.string.settings_back, parent)
    Row(
        Modifier.align(Alignment.CenterStart).heightIn(min = 40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack).clearAndSetSemantics { contentDescription = label }.padding(end = 12.dp),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp).rotate(90f))
        Text(parent, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 100.dp).semantics { heading() })
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) { Column(content = content) }

@Composable
private fun RowDivider() = HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)

/** Ligne qui ouvre une page. `tone` : teinte de l'icône ; `dot` : la rappelle devant la description. */
@Composable
private fun SettingsRow(title: String, description: String, @DrawableRes icon: Int? = null, tone: Color = Palette.Lavender, dot: Boolean = false, summary: String? = null, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    if (icon != null) Box(Modifier.size(32.dp).background(tone.copy(alpha = 0.16f), RoundedCornerShape(8.dp)), Alignment.Center) { SmallIcon(icon, null, 16.dp, tone) }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dot) Box(Modifier.size(6.dp).background(tone, CircleShape))
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (summary != null) Text(summary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp).rotate(-90f))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, description: String? = null, logo: (@Composable () -> Unit)? = null, onChange: (Boolean) -> Unit) = Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    logo?.invoke()
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(
        checked = checked,
        onCheckedChange = null,
        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary, checkedThumbColor = MaterialTheme.colorScheme.onSecondary),
    )
}

@Composable
private fun ExcludedRow(series: String, platform: Platform?, onReactivate: () -> Unit) = Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (platform == null) SmallIcon(R.drawable.ic_ban, null, 24.dp, MaterialTheme.colorScheme.onSurfaceVariant) else PlatformLogo(platform, 24.dp)
    Text(series, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    val label = stringResource(R.string.settings_show_again_label, series)
    PlainButton(onClick = onReactivate, modifier = Modifier.semantics { contentDescription = label }) { Text(stringResource(R.string.settings_show_again)) }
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
        colors = sliderColors(),
    )
}

@Composable
private fun ClearHistoryButton(onClear: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    SecondaryButton(onClick = { asking = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_clear_history)) }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text(stringResource(R.string.settings_clear_history_confirm), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                PlainButton(onClick = {
                    asking = false
                    onClear()
                }) { Text(stringResource(R.string.action_clear), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { PlainButton(onClick = { asking = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
