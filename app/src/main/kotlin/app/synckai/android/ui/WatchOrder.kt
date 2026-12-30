package app.synckai.android.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.statusBarsPadding
import app.synckai.android.core.list.preferring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.Franchise
import app.synckai.android.core.list.FranchiseEntry
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.list.foldWatched
import app.synckai.android.core.list.progress
import app.synckai.android.core.list.releaseOrder
import app.synckai.android.core.list.shortTitle
import app.synckai.android.core.list.watched
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.service.AnnouncedState
import app.synckai.android.service.OrderState
import app.synckai.android.ui.theme.Palette

class OrderActions(val onRetry: () -> Unit = {}, val onOpen: (String) -> Unit = {}, val onAdd: (Announced) -> Unit = {})

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchOrderSheet(state: OrderState, announced: AnnouncedState, actions: OrderActions, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { WatchOrder(state, announced, actions) }

/** « Ordre de visionnage » : ce qui est vu, la suite, puis la frise dans l'ordre des sorties. */
@Composable
fun WatchOrder(state: OrderState, announced: AnnouncedState, actions: OrderActions) = Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
    Text(stringResource(R.string.order_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    Text(state.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    val franchise = state.franchise
    when {
        state.failed -> Box(Modifier.padding(vertical = 16.dp)) { StateCard(stringResource(R.string.order_failed), actions.onRetry) }
        franchise == null -> Box(Modifier.padding(vertical = 16.dp)) { Hint(stringResource(R.string.order_loading)) }
        franchise.main.size + franchise.extras.size < 2 -> Box(Modifier.padding(vertical = 16.dp)) { Hint(stringResource(R.string.order_alone)) }
        else -> Timeline(state, franchise, announced, actions)
    }
}

@Composable
private fun Timeline(state: OrderState, franchise: Franchise, announced: AnnouncedState, actions: OrderActions) {
    // Ouverte depuis une histoire parallèle : elle doit être visible
    var view by remember(franchise) { mutableIntStateOf(if (state.id in franchise.main) 0 else 1) }
    var unfolded by remember(franchise) { mutableStateOf(emptySet<Int>()) }
    val main = remember(franchise) { franchise.releaseOrder() }
    // Une suite ajoutée ici même est à regarder sans relire la liste
    val added = announced.items.orEmpty().mapNotNull { item -> item.status?.let { item.anime.id to ListEntry(it) } }.toMap()
    val list = state.list?.let { added + it }
    val groups = franchise.releaseOrder(all = view == 1).foldWatched(list.orEmpty(), state.id)
        .flatMap { group -> if (group.first().id in unfolded) group.map(::listOf) else listOf(group) }
    if (list != null) Summary(main, list)
    if (franchise.extras.isNotEmpty()) Box(Modifier.padding(top = 12.dp)) {
        Segmented(listOf(stringResource(R.string.order_main), stringResource(R.string.order_all)), view) { view = it }
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 12.dp)) {
        itemsIndexed(groups, key = { _, group -> group.first().id }) { index, group ->
            val entry = group.first()
            val last = index == groups.lastIndex
            if (group.size > 1) TimelineRow(ListStatus.COMPLETED, main = true, announced = false, last) {
                Text(
                    pluralStringResource(R.plurals.order_watched_run, group.size, group.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { unfolded = unfolded + entry.id }.padding(bottom = 16.dp),
                )
            } else {
                EntryRow(entry, main.first().title, entry.id in franchise.main, entry.id == state.id, list?.get(entry.id), announced, last, actions)
            }
        }
        if (franchise.capped) item { Hint(stringResource(R.string.order_too_long, franchise.main.size)) }
        item { Text(stringResource(R.string.order_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** « 3 / 5 vus », une case par fiche principale, « Ensuite : … ». */
@Composable
private fun Summary(main: List<FranchiseEntry>, list: Map<Int, ListEntry>) = Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
    val progress = main.progress(list)
    if (progress.total > 0) Text(
        pluralStringResource(R.plurals.order_watched, progress.watched, progress.watched, progress.total),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(Modifier.fillMaxWidth().height(6.dp), Arrangement.spacedBy(2.dp)) {
        main.filter { it.status != AiringStatus.CANCELLED }.forEach { entry ->
            val status = list[entry.id]?.status
            val cell = Modifier.weight(1f).height(6.dp).clip(CircleShape)
            Box(
                when {
                    entry.status == AiringStatus.NOT_YET_RELEASED -> cell.border(1.dp, Palette.Field, CircleShape)
                    status?.watched == true -> cell.background(Palette.Mint)
                    status == ListStatus.CURRENT -> cell.background(half(Palette.Lavender, Palette.Line))
                    else -> cell.background(Palette.Line)
                },
            )
        }
    }
    if (progress.allWatched) Text(stringResource(R.string.order_all_watched), style = MaterialTheme.typography.bodySmall, color = Palette.Mint)
    progress.next?.let {
        Text(stringResource(R.string.order_next, shortTitle(main.first().title, it.title)), style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun half(left: Color, right: Color) = Brush.horizontalGradient(0f to left, 0.5f to left, 0.5f to right, 1f to right)

@Composable
private fun EntryRow(entry: FranchiseEntry, root: String, main: Boolean, current: Boolean, listed: ListEntry?, announced: AnnouncedState, last: Boolean, actions: OrderActions) =
    TimelineRow(listed?.status, main, entry.status == AiringStatus.NOT_YET_RELEASED, last) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.onOpen(aniListPage(entry.id)) }.padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val period = if (entry.season != null && entry.seasonYear != null) periodText(entry.season, entry.seasonYear) else entry.year?.toString()
                    Text(
                        listOfNotNull(entry.format?.let { formatText(it) }, period).joinToString(" · ").uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (main) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (current) Pill(stringResource(R.string.order_here))
                }
                Text(
                    shortTitle(root, entry.title),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // « Vu » est porté par la coche
                if (listed != null && !listed.status.watched) Text(
                    if (listed.status == ListStatus.CURRENT) stringResource(R.string.series_progress, listed.progress) else stringResource(listed.status.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (main && (entry.status == AiringStatus.NOT_YET_RELEASED || entry.status == AiringStatus.RELEASING)) Sequel(entry, announced, actions)
            }
            if (entry.status != AiringStatus.NOT_YET_RELEASED) entry.links.preferring(LocalPreferred.current).firstOrNull()?.let { RowActions { PlatformButton(entry.title, it) { actions.onOpen(it.url) } } }
        }
    }

/** « Annoncée · date », et « + À regarder » pour une suite absente de la liste. */
@Composable
private fun Sequel(entry: FranchiseEntry, announced: AnnouncedState, actions: OrderActions) {
    val airing = entry.status == AiringStatus.RELEASING
    val unlisted = announced.sequels.find { it.anime.id == entry.id }
    if (!airing || unlisted != null) {
        val anime = Upcoming(entry.id, entry.title, null, entry.format.orEmpty(), airing, entry.year, entry.month, entry.day, entry.season, entry.seasonYear)
        val date = LocalResources.current.releaseText(anime)
        Text(if (airing) date else stringResource(R.string.order_announced, date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (unlisted != null) RowActions(Modifier.padding(top = 8.dp)) { AddButton(unlisted, announced, onAdd = actions.onAdd) }
    if (entry.id in announced.notAdded) Text(stringResource(R.string.announced_not_added), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
}

/** Nœud de la frise et trait vers la ligne suivante. */
@Composable
private fun TimelineRow(status: ListStatus?, main: Boolean, announced: Boolean, last: Boolean, content: @Composable () -> Unit) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.fillMaxWidth().drawBehind {
            val x = 8.dp.toPx()
            if (!last) drawLine(line, Offset(x, 20.dp.toPx()), Offset(x, size.height), 1.dp.toPx())
        },
        Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(16.dp).height(16.dp), Alignment.Center) { Node(status, main, announced) }
        content()
    }
}

/** La forme porte l'état, jamais la couleur seule : coche, demi-disque, pointillés, carré pour une série abandonnée. */
@Composable
private fun Node(status: ListStatus?, main: Boolean, announced: Boolean) {
    val size = Modifier.size(if (main) 16.dp else 10.dp)
    val seen = stringResource(R.string.schedule_seen)
    when {
        status?.watched == true -> Box(size.background(Palette.Mint, CircleShape).clearAndSetSemantics { contentDescription = seen }, Alignment.Center) {
            if (main) SmallIcon(R.drawable.ic_check, null, 10.dp, Palette.OnFill)
        }
        status == ListStatus.CURRENT -> Box(size.background(half(Palette.Lavender, Color.Transparent), CircleShape).border(2.dp, Palette.Lavender, CircleShape))
        status == ListStatus.DROPPED -> Box(size.border(2.dp, Palette.Muted, RoundedCornerShape(4.dp)), Alignment.Center) { if (main) SmallIcon(R.drawable.ic_close, null, 8.dp, Palette.Muted) }
        status == null && announced -> Box(
            size.drawBehind {
                val dash = 2.5.dp.toPx()
                drawCircle(Palette.Field, this.size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))))
            },
        )
        else -> Box(size.border(2.dp, Palette.Field, CircleShape), Alignment.Center) {
            if (main && status == ListStatus.PLANNING) SmallIcon(R.drawable.ic_clock, null, 8.dp, Palette.Muted)
            if (main && status == ListStatus.PAUSED) SmallIcon(R.drawable.ic_pause, null, 8.dp, Palette.Muted)
        }
    }
}
