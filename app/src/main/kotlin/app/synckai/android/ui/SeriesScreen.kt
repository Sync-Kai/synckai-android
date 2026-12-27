package app.synckai.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Badge
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.SeriesSort
import app.synckai.android.core.list.badge
import app.synckai.android.core.list.decode
import app.synckai.android.core.list.sortedFor
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.Account
import app.synckai.android.service.SeriesNotice
import app.synckai.android.service.SeriesState
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage
import java.text.Collator
import java.text.NumberFormat
import kotlin.math.roundToInt

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS

/** Actions de « Mes séries ». `onRate` : note sur 10. */
class SeriesActions(
    val onEdit: (Series, ListEdit) -> Unit = { _, _ -> },
    val onRate: (Series, Double) -> Unit = { _, _ -> },
    val onSort: (SeriesSort) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onSignIn: () -> Unit = {},
)

@Composable
fun SeriesScreen(state: SeriesState, account: Account?, sort: SeriesSort, now: Long, actions: SeriesActions) {
    var openId by rememberSaveable { mutableStateOf<Int?>(null) }
    val connected = account?.connected == true
    val sorted = remember(state.series, sort, now) { state.series.orEmpty().sortedFor(sort, now, Collator.getInstance()::compare) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(stringResource(R.string.series_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                if (connected) TextButton(onClick = actions.onRefresh, enabled = !state.loading) { Text(stringResource(R.string.series_refresh)) }
            }
        }
        if (account != null && !connected) item { AccountPanel(account, actions.onSignIn) }
        if (connected) {
            state.notice?.let { notice -> item { Notice(notice) } }
            if (state.failed) item { Hint(stringResource(R.string.series_failed)) }
            when {
                state.series == null -> if (!state.failed) item { Hint(stringResource(R.string.series_loading)) }
                state.series.isEmpty() -> item { Hint(stringResource(R.string.series_empty)) }
                else -> item { SortMenu(sort, actions.onSort) }
            }
        }
        if (connected) items(sorted, key = { it.id }) { series ->
            SeriesRow(series, now, busy = series.id in state.busy, onEdit = { actions.onEdit(series, it) }) { openId = series.id }
        }
    }
    sorted.find { it.id == openId }?.takeIf { connected }?.let { series ->
        SeriesDialog(series, state.format, actions) { openId = null }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Notice(notice: SeriesNotice) {
    val text = when (notice.result) {
        SeriesNotice.Result.SAVED -> return
        SeriesNotice.Result.COMPLETED -> R.string.series_completed
        SeriesNotice.Result.PAUSED -> R.string.series_paused
        SeriesNotice.Result.DROPPED -> R.string.series_dropped
        SeriesNotice.Result.RATED -> R.string.series_rated
        SeriesNotice.Result.UNCHANGED -> R.string.series_unchanged
        SeriesNotice.Result.FAILED -> R.string.series_not_saved
    }
    val failed = notice.result == SeriesNotice.Result.FAILED
    Text(
        stringResource(text, notice.title),
        style = MaterialTheme.typography.bodyMedium,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private val SeriesSort.label
    get() = when (this) {
        SeriesSort.NEXT_EPISODE -> R.string.series_sort_next
        SeriesSort.RECENT -> R.string.series_sort_recent
        SeriesSort.TITLE -> R.string.series_sort_title
        SeriesSort.REMAINING -> R.string.series_sort_remaining
    }

@Composable
private fun SortMenu(sort: SeriesSort, onSort: (SeriesSort) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(stringResource(R.string.series_sorted_by, stringResource(sort.label))) }
    DropdownMenu(open, onDismissRequest = { open = false }) {
        SeriesSort.entries.forEach { choice ->
            DropdownMenuItem(text = { Text(stringResource(choice.label)) }, onClick = {
                open = false
                onSort(choice)
            })
        }
    }
}

@Composable
private fun SeriesRow(series: Series, now: Long, busy: Boolean, onEdit: (ListEdit) -> Unit, onOpen: () -> Unit) = Panel {
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        // Décorative : le titre est écrit à côté
        AsyncImage(
            model = series.cover,
            contentDescription = null,
            modifier = Modifier.size(56.dp, 80.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop,
        )
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(series.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val badge = series.badge(now)
            Text(badgeText(badge), style = MaterialTheme.typography.bodyMedium, color = if (badge is Badge.Available) Palette.Mint else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        StepButton("−", stringResource(R.string.series_minus, series.title), !busy && series.progress > 0) { onEdit(ListEdit.Step(-1)) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
            val total = series.episodes
            Text(
                if (total == null) stringResource(R.string.series_progress, series.progress) else stringResource(R.string.series_progress_of, series.progress, total),
                style = MaterialTheme.typography.labelLarge,
            )
            if (total != null && total > 0) {
                LinearProgressIndicator(
                    progress = { (series.progress.toFloat() / total).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    drawStopIndicator = {},
                )
            }
        }
        StepButton("+", stringResource(R.string.series_plus, series.title), !busy && (series.episodes == null || series.progress < series.episodes)) { onEdit(ListEdit.Step(1)) }
    }
}

@Composable
private fun StepButton(sign: String, label: String, enabled: Boolean, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = Modifier.semantics { contentDescription = label },
) { Text(sign, style = MaterialTheme.typography.titleMedium) }

@Composable
private fun badgeText(badge: Badge): String = when (badge) {
    is Badge.Available -> stringResource(R.string.badge_available, badge.episode)
    is Badge.Upcoming -> stringResource(R.string.badge_upcoming, badge.episode, delayText(badge.inMs))
    Badge.Soon -> stringResource(R.string.badge_soon)
    Badge.Unknown -> stringResource(R.string.badge_unknown)
    Badge.Finished -> stringResource(R.string.badge_finished)
}

/** « 12 min », « 18 h », « 2 j » : arrondi à l'inférieur, au moins 1. */
@Composable
private fun delayText(ms: Long): String = when {
    ms < HOUR_MS -> stringResource(R.string.delay_minutes, (ms / MINUTE_MS).coerceAtLeast(1))
    ms < DAY_MS -> stringResource(R.string.delay_hours, ms / HOUR_MS)
    else -> stringResource(R.string.delay_days, ms / DAY_MS)
}

/** Statut, note et liens d'une série. Un changement de statut retire la série de l'écran : il est confirmé d'abord. */
@Composable
private fun SeriesDialog(series: Series, format: ScoreFormat, actions: SeriesActions, onClose: () -> Unit) {
    var asked by remember { mutableStateOf<ListStatus?>(null) }
    val status = asked
    if (status != null) {
        AlertDialog(
            onDismissRequest = { asked = null },
            title = { Text(series.title, style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(status.question), style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = {
                    onClose()
                    actions.onEdit(series, ListEdit.Status(status))
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = { TextButton(onClick = { asked = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(series.title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
                ScoreEditor(series.score?.let(format::decode)) {
                    onClose()
                    actions.onRate(series, it)
                }
                listOf(ListStatus.PAUSED, ListStatus.DROPPED, ListStatus.COMPLETED).forEach { choice ->
                    TextButton(onClick = { asked = choice }) { Text(stringResource(choice.action)) }
                }
                series.links.forEach { link ->
                    TextButton(onClick = { actions.onOpen(link.url) }) { Text(stringResource(R.string.series_open_on, link.platform.label)) }
                }
                TextButton(onClick = { actions.onOpen("https://anilist.co/anime/${series.id}") }) { Text(stringResource(R.string.series_open_on, "AniList")) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) } },
    )
}

private val ListStatus.action
    get() = when (this) {
        ListStatus.PAUSED -> R.string.series_pause
        ListStatus.DROPPED -> R.string.series_drop
        else -> R.string.series_complete
    }

private val ListStatus.question
    get() = when (this) {
        ListStatus.PAUSED -> R.string.series_pause_question
        ListStatus.DROPPED -> R.string.series_drop_question
        else -> R.string.series_complete_question
    }

/** Note sur 10, par demi-points ; rien n'est envoyé avant « Enregistrer ». */
@Composable
private fun ScoreEditor(score: Double?, onSave: (Double) -> Unit) {
    var halves by remember(score) { mutableFloatStateOf(((score ?: 0.0) * 2).toFloat()) }
    val value = halves.roundToInt() / 2.0
    val label = stringResource(R.string.series_score)
    Text(
        if (value == 0.0) stringResource(R.string.series_not_rated) else stringResource(R.string.series_score_value, NumberFormat.getInstance().format(value)),
        style = MaterialTheme.typography.titleMedium,
    )
    Slider(halves, onValueChange = { halves = it }, valueRange = 0f..20f, steps = 19, modifier = Modifier.semantics { contentDescription = label })
    TextButton(onClick = { onSave(value) }, enabled = value > 0 && value != score) { Text(stringResource(R.string.series_score_save)) }
}
