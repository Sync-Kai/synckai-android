package app.synckai.android.ui

import androidx.compose.runtime.remember
import app.synckai.android.ui.theme.Palette
import app.synckai.android.core.list.doubt
import app.synckai.android.core.list.CopyDoubt
import app.synckai.android.core.list.ListSide
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Difference
import app.synckai.android.core.list.ListDiff
import app.synckai.android.core.list.toCopy
import app.synckai.android.service.Aligned
import app.synckai.android.service.CompareState

/** Lignes montrées d'un coup. */
private const val SHOWN = 30

private val ListSide.tracker get() = if (this == ListSide.ANILIST) Tracker.ANILIST else Tracker.MAL

private val ListSide.other get() = if (this == ListSide.ANILIST) ListSide.MAL else ListSide.ANILIST

/** Actions de « Écarts AniList ↔ MAL ». */
class CompareActions(val onAnalyze: () -> Unit = {}, val onAlign: (List<ListDiff>, ListSide) -> Unit = { _, _ -> }, val onStop: () -> Unit = {})

/** Écarts entre les deux listes. Tous les boutons suivent le sens choisi, AniList vers MyAnimeList au départ. */
@Composable
fun CompareLists(state: CompareState, connected: Boolean, actions: CompareActions) {
    if (!connected) {
        Panel { Hint(stringResource(R.string.compare_not_connected)) }
        return
    }
    val comparison = state.comparison
    var filter by rememberSaveable { mutableStateOf<Difference?>(null) }
    var source by rememberSaveable { mutableStateOf(ListSide.ANILIST) }
    var confirming by remember { mutableStateOf<List<ListDiff>?>(null) }
    var limit by rememberSaveable { mutableIntStateOf(SHOWN) }
    Panel {
        if (comparison == null) Hint(stringResource(R.string.compare_intro)) else {
            Text(
                listOfNotNull(
                    pluralStringResource(R.plurals.compare_compared, comparison.compared, comparison.compared),
                    pluralStringResource(R.plurals.compare_diffs, comparison.items.size, comparison.items.size),
                    comparison.skipped.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_not_comparable, it, it) },
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
            )
            if (comparison.skipped > 0) Hint(stringResource(R.string.compare_not_comparable_hint))
        }
        if (state.failed) Notice(stringResource(R.string.compare_failed), MaterialTheme.colorScheme.error)
        state.aligned?.let { Notice(alignedText(it), MaterialTheme.colorScheme.onSurface) }
        val aligning = state.aligning
        if (aligning != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.compare_running, aligning.done, aligning.total), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            SecondaryButton(onClick = actions.onStop) { Text(stringResource(R.string.compare_stop)) }
        } else {
            val label = if (state.reading) R.string.compare_analyzing else if (comparison == null) R.string.compare_analyze else R.string.compare_rerun
            if (comparison == null) PrimaryButton(onClick = actions.onAnalyze, enabled = !state.busy) { Text(stringResource(label)) }
            else SecondaryButton(onClick = actions.onAnalyze, enabled = !state.busy) { Text(stringResource(label)) }
        }
    }
    if (comparison == null) return
    if (comparison.items.isEmpty()) {
        Panel { Hint(stringResource(R.string.compare_none)) }
        return
    }
    Direction(source, !state.busy) { source = source.other }
    Filters(comparison.items, filter) {
        filter = it
        limit = SHOWN
    }
    val items = comparison.items.filter { filter == null || filter in it.differences }
    val writable = items.filter { it.toCopy(source) != null }
    val (doubtful, safe) = writable.partition { it.doubt(source) != null }
    if (doubtful.isNotEmpty()) Hint(stringResource(R.string.compare_doubtful, numberText(doubtful.size)))
    if (safe.isNotEmpty()) PrimaryButton(onClick = { confirming = safe }, modifier = Modifier.fillMaxWidth(), enabled = !state.busy) {
        val texts = if (source == ListSide.ANILIST) R.string.compare_all to R.string.compare_all_filtered else R.string.compare_all_mal to R.string.compare_all_filtered_mal
        Text(stringResource(if (filter == null) texts.first else texts.second))
    }
    if (items.isEmpty()) Panel { Hint(stringResource(R.string.compare_filter_empty)) } else Panel {
        items.take(limit).forEach { diff -> DiffRow(diff, source, state.busy) { if (diff.doubt(source) == null) actions.onAlign(listOf(diff), source) else confirming = listOf(diff) } }
        if (items.size > limit) PlainButton(onClick = { limit += SHOWN }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.compare_more, items.size - limit)) }
    }
    confirming?.let { asked ->
        Confirm(asked, source, onCancel = { confirming = null }) {
            confirming = null
            actions.onAlign(asked, source)
        }
    }
}

/** Annoncé par le lecteur d'écran dès qu'il paraît. */
@Composable
internal fun Notice(text: String, color: Color) = Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })

@Composable
private fun alignedText(result: Aligned) = listOfNotNull(
    stringResource(if (result.stopped) R.string.compare_stopped else R.string.compare_done),
    result.updated.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_updated, it, it) },
    result.changed.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_changed, it, it) },
    result.failed.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_failures, it, it) },
).joinToString(" · ")

private val Difference.label
    get() = when (this) {
        Difference.ONLY_ANILIST -> R.string.compare_filter_only_anilist
        Difference.ONLY_MAL -> R.string.compare_filter_only_mal
        Difference.PROGRESS -> R.string.compare_filter_progress
        Difference.STATUS -> R.string.compare_filter_status
        Difference.SCORE -> R.string.compare_filter_score
    }

/** La référence à gauche, le service modifié à droite, et de quoi les inverser. */
@Composable
private fun Direction(source: ListSide, enabled: Boolean, onSwap: () -> Unit) = Panel {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Side(source, Modifier.weight(1f))
        RowButton(R.drawable.ic_swap, stringResource(R.string.compare_swap), enabled, 48.dp, onSwap)
        Side(source.other, Modifier.weight(1f))
    }
    Notice(stringResource(R.string.compare_direction, source.tracker.label, source.other.tracker.label), MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Side(side: ListSide, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
    TrackerLogo(side.tracker, 24.dp)
    Text(side.tracker.short, style = MaterialTheme.typography.labelLarge)
}

/** Les types d'écart présents, et celui qui est choisi même vidé. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filters(items: List<ListDiff>, filter: Difference?, onFilter: (Difference?) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    (listOf(null) + Difference.entries).forEach { difference ->
        val count = items.count { difference == null || difference in it.differences }
        if (count == 0 && difference != filter) return@forEach
        val on = difference == filter
        Box(
            Modifier.heightIn(min = 36.dp).clip(CircleShape)
                .background(if (on) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                .border(1.dp, if (on) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .selectable(on, role = Role.RadioButton) { onFilter(difference) }.padding(horizontal = 12.dp),
            Alignment.Center,
        ) {
            Text(
                "${stringResource(difference?.label ?: R.string.compare_filter_all)} · ${numberText(count)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val CopyDoubt.text
    get() = when (this) {
        CopyDoubt.SETBACK -> R.string.compare_setback
        CopyDoubt.SPLIT -> R.string.compare_split
        CopyDoubt.TWIN -> R.string.compare_twin
    }

@Composable
private fun DiffRow(diff: ListDiff, source: ListSide, busy: Boolean, onKeep: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Portrait(diff.cover, Modifier.size(36.dp, 52.dp))
    Column(Modifier.weight(1f)) {
        Text(diff.title, style = MaterialTheme.typography.labelLarge)
        differences(diff).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        diff.doubt(source)?.let { Text(stringResource(it.text, source.other.tracker.label), style = MaterialTheme.typography.bodySmall, color = Palette.Butter) }
    }
    if (diff.toCopy(source) != null) {
        val label = stringResource(R.string.compare_keep_label, diff.title, source.tracker.label, source.other.tracker.label)
        PlainButton(onClick = onKeep, modifier = Modifier.semantics { contentDescription = label }, enabled = !busy) { Text(stringResource(if (source == ListSide.ANILIST) R.string.compare_keep else R.string.compare_keep_mal)) }
    }
}

@Composable
private fun differences(diff: ListDiff): List<String> {
    val here = diff.aniList
    val there = diff.mal
    if (here == null || there == null) {
        val entry = here ?: there ?: return emptyList()
        val missing = stringResource(if (there == null) R.string.compare_missing_mal else R.string.compare_missing_anilist)
        return listOf(missing, stringResource(R.string.compare_entry, if (there == null) Tracker.ANILIST.label else Tracker.MAL.label, stringResource(entry.status.label), entry.progress))
    }
    return listOfNotNull(
        if (Difference.PROGRESS in diff.differences) stringResource(R.string.compare_progress, here.progress, there.progress) else null,
        if (Difference.STATUS in diff.differences) stringResource(R.string.compare_status, stringResource(here.status.label), stringResource(there.status.label)) else null,
        if (Difference.SCORE in diff.differences) stringResource(R.string.compare_score, scoreOrDash(here.score), scoreOrDash(there.score)) else null,
    )
}

private fun scoreOrDash(score: Double) = if (score == 0.0) "–" else numberText(score)

/** Ce qui va changer sur l'autre service, avant tout alignement en lot. */
@Composable
private fun Confirm(items: List<ListDiff>, source: ListSide, onCancel: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onCancel,
    text = {
        val target = source.other.tracker.label
        val isNew = { diff: ListDiff -> (if (source == ListSide.ANILIST) diff.mal else diff.aniList) == null }
        val created = items.count(isNew)
        val changed = { difference: Difference -> items.count { !isNew(it) && difference in it.differences && (difference != Difference.SCORE || it.toCopy(source)?.score != null) } }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pluralStringResource(R.plurals.compare_question, items.size, items.size, source.tracker.label, target), style = MaterialTheme.typography.bodyLarge)
            listOfNotNull(
                created.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_created, it, it, target) },
                changed(Difference.PROGRESS).takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_changed_progress, it, it) },
                changed(Difference.STATUS).takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_changed_status, it, it) },
                changed(Difference.SCORE).takeIf { it > 0 }?.let { pluralStringResource(R.plurals.compare_changed_score, it, it) },
            ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            items.singleOrNull()?.doubt(source)?.let { Text(stringResource(it.text, target), style = MaterialTheme.typography.bodyMedium, color = Palette.Butter) }
        }
    },
    confirmButton = { PlainButton(onClick = onConfirm) { Text(stringResource(R.string.compare_align), color = MaterialTheme.colorScheme.primary) } },
    dismissButton = { PlainButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) } },
)
