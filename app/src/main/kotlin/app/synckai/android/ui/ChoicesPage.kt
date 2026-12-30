package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.profile.AccountChoices
import app.synckai.android.core.profile.NoticeGroup
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.service.ChoicesState
import app.synckai.android.ui.theme.Palette

class ChoicesActions(val onOpen: () -> Unit = {}, val onChange: ((AccountChoices) -> AccountChoices) -> Unit = {}, val onUndo: () -> Unit = {})

private val PUBLISHED = listOf(ListStatus.CURRENT to R.string.nav_watching, ListStatus.COMPLETED to R.string.status_completed, ListStatus.PLANNING to R.string.status_planning, ListStatus.PAUSED to R.string.status_paused, ListStatus.DROPPED to R.string.status_dropped)

private val NoticeGroup.texts
    get() = when (this) {
        NoticeGroup.TALK -> R.string.choices_talk to R.string.choices_talk_text
        NoticeGroup.LIKES -> R.string.choices_likes to R.string.choices_likes_text
        NoticeGroup.FOLLOWERS -> R.string.choices_followers to R.string.choices_followers_text
        NoticeGroup.ANIME -> R.string.choices_anime to R.string.choices_anime_text
    }

/** Réglages du compte AniList. Rien ne change sans un appui, et chaque appui s'annule. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoicesPage(state: ChoicesState, actions: ChoicesActions) {
    LaunchedEffect(Unit) { actions.onOpen() }
    val choices = state.choices
    if (choices == null) {
        if (state.failed) StateCard(stringResource(R.string.entry_search_failed), actions.onOpen) else KaiLoading(stringResource(R.string.choices_loading))
        return
    }
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIcon(R.drawable.ic_globe, null, 20.dp, MaterialTheme.colorScheme.secondary)
            Text(stringResource(R.string.choices_account), style = MaterialTheme.typography.bodyMedium)
        }
    }
    Saved(state, actions.onUndo)
    SectionTitle(stringResource(R.string.choices_publish))
    Panel {
        Hint(stringResource(R.string.choices_publish_text))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PUBLISHED.forEach { (status, label) ->
                val on = choices.publishes(status)
                CheckChip(stringResource(label), on, !state.busy) { actions.onChange { it.publishing(status, !on) } }
            }
        }
        Hint(stringResource(if (choices.publishes(ListStatus.CURRENT)) R.string.choices_published else R.string.choices_quiet))
    }
    SectionTitle(stringResource(R.string.choices_bell))
    SettingsCard {
        NoticeGroup.entries.forEachIndexed { index, group ->
            if (index > 0) RowDivider()
            val (label, text) = group.texts
            SwitchRow(stringResource(label), choices.rings(group), stringResource(text)) { on -> if (!state.busy) actions.onChange { it.ringing(group, on) } }
        }
    }
    SectionTitle(stringResource(R.string.choices_write))
    Segmented(listOf(stringResource(R.string.choices_everyone), stringResource(R.string.choices_followed)), if (choices.followedOnly) 1 else 0, !state.busy) { choice -> actions.onChange { it.copy(followedOnly = choice == 1) } }
}

/** « Enregistré sur AniList », « Annuler ». Un choix refusé est déjà revenu à sa place. */
@Composable
private fun Saved(state: ChoicesState, onUndo: () -> Unit) {
    if (state.refused) Text(stringResource(R.string.choices_refused), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    if (state.undo != null) Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).padding(start = 16.dp, end = 4.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.choices_saved), Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        PlainButton(onUndo) { Text(stringResource(R.string.reco_undo), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
    }
}

@Composable
private fun CheckChip(text: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 44.dp).clip(CircleShape)
        .background(if (on) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
        .border(1.dp, if (on) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, CircleShape)
        .toggleable(on, enabled, Role.Checkbox) { onClick() }.padding(horizontal = 12.dp),
    Alignment.Center,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallIcon(if (on) R.drawable.ic_check else R.drawable.ic_close, null, 16.dp, if (on) Palette.Mint else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
