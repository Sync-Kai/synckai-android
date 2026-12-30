package app.synckai.android.ui

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.composed
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.data.malPage
import app.synckai.android.core.model.Platform
import app.synckai.android.core.list.searchable
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.Badge
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.RoundedTime
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.SeriesSort
import app.synckai.android.core.list.badge
import app.synckai.android.core.list.decode
import app.synckai.android.core.list.DORMANT_DAYS
import app.synckai.android.core.list.isDormant
import app.synckai.android.core.list.remainingMinutes
import app.synckai.android.core.list.roundedTime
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
    /** Un épisode de plus, annulable quelques secondes. */
    val onAddOne: (Series) -> Unit = {},
    val onRate: (Series, Double) -> Unit = { _, _ -> },
    val onSort: (SeriesSort) -> Unit = {},
    /** `true` : ne plus synchroniser ; `false` : réactiver. */
    val onExclude: (Series, Boolean) -> Unit = { _, _ -> },
    val onOrder: (Series) -> Unit = {},
    val onSimilar: (Series) -> Unit = {},
    val onForYou: () -> Unit = {},
    /** Adresse d'une plateforme ou d'un site. */
    val onOpen: (String) -> Unit = {},
    /** La fiche dans SyncKai. */
    val onDetails: (Series) -> Unit = {},
    val onSignIn: () -> Unit = {},
    val onNotes: (Series) -> Unit = {},
    val onRemove: (Series) -> Unit = {},
    /** Numéro de la série à regarder d'un appui long, `null` pour fermer son aperçu. */
    val onPreview: (Int?) -> Unit = {},
)

/** `previewed` : la série de l'aperçu, montré ici dans une feuille quand il n'a pas la place d'être à droite de la liste. `top` : autorisations manquantes et épisode en lecture, au-dessus de la liste. */
@Composable
fun SeriesScreen(state: SeriesState, account: Account, sort: SeriesSort, now: Long, actions: SeriesActions, excluded: Set<Int> = emptySet(), links: EntryLinks = EntryLinks(), dormantDays: Int = DORMANT_DAYS, plan: Boolean = false, onPlanned: () -> Unit = {}, previewed: Int? = null, tabs: @Composable () -> Unit = {}, top: LazyListScope.() -> Unit = {}) {
    var dormantOpen by rememberSaveable { mutableStateOf(false) }
    var rating by remember { mutableStateOf<Series?>(null) }
    var asked by remember { mutableStateOf<Pair<Series, ListStatus>?>(null) }
    var removing by remember { mutableStateOf<Series?>(null) }
    var planning by rememberSaveable { mutableStateOf(false) }
    // Demandé par le raccourci de l'icône, une fois la liste lue
    val ready = state.series != null
    LaunchedEffect(plan, ready) {
        if (plan && ready) {
            planning = true
            onPlanned()
        }
    }
    val (dormant, awake) = remember(state.series, sort, now, dormantDays) {
        state.series.orEmpty().sortedFor(sort, now, Collator.getInstance()::compare).partition { it.isDormant(now, dormantDays) }
    }
    val row: @Composable (Series) -> Unit = { series ->
        SwipeRow(series.id !in state.busy, { actions.onAddOne(series) }.takeIf { series.canWatch(now) }, { asked = series to ListStatus.PAUSED }) {
            SeriesRow(series, now, series.id in state.waiting && series.id !in state.held, series.id in state.busy, series.id in excluded, links, actions, onPreview = { actions.onPreview(series.id) }, onRate = { rating = series }, onRemove = { removing = series }, onStatus = { asked = series to it })
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            // Le même écart que dans « Mes listes » : les onglets ne bougent pas en passant de l'un à l'autre
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScreenTitle(stringResource(R.string.nav_watching)) {
                    if (account.connected && links.aniList) PlainButton(onClick = actions.onForYou) {
                        SmallIcon(R.drawable.ic_sparkles, null, 16.dp, MaterialTheme.colorScheme.secondary)
                        Text(stringResource(R.string.reco_title), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                tabs()
            }
        }
        top()
        if (!account.connected) {
            item { AccountPanel(account, actions.onSignIn, if (links.aniList) Tracker.ANILIST else Tracker.MAL) }
            return@LazyColumn
        }
        item { SeriesHeading(state, sort, now, actions) { planning = true } }
        state.notice?.let { notice -> item { Notice(notice) } }
        if (state.failed) item {
            Hint(stringResource(R.string.series_failed))
            LocalRefresh.current?.let { RetryAfterBreather(it) }
        }
        if (state.series == null && !state.failed) item { KaiLoading(stringResource(R.string.series_loading)) }
        if (state.series?.isEmpty() == true) item {
            Panel {
                Hint(stringResource(R.string.series_empty))
                if (links.aniList) SecondaryButton(onClick = actions.onForYou) { Text(stringResource(R.string.reco_find)) }
            }
        }
        if (awake.isNotEmpty()) item { RowCard(awake, Series::id, row) }
        if (dormant.isNotEmpty()) {
            item { DormantHeader(dormant.size, dormantDays, dormantOpen) { dormantOpen = !dormantOpen } }
            // La plus longtemps oubliée d'abord
            if (dormantOpen) item { RowCard(dormant.sortedBy { it.updatedAt }, Series::id, row) }
        }
    }
    previewed?.let { id ->
        // Partie de la liste entre-temps : l'aperçu se ferme
        val series = state.series.orEmpty().find { it.id == id }
        if (series == null) LaunchedEffect(id) { actions.onPreview(null) }
        else if (!twoPanes()) SeriesPreviewSheet(series, now, series.id in state.busy, actions, onRate = { rating = series }, onPause = { asked = series to ListStatus.PAUSED }) { actions.onPreview(null) }
    }
    if (planning) EveningSheet(awake, now, onDetails = {
        planning = false
        actions.onDetails(it)
    }, actions.onOpen) { planning = false }
    rating?.let { series ->
        ScoreDialog(series, series.score?.let(state.format::decode), onClose = { rating = null }) { actions.onRate(series, it) }
    }
    asked?.let { (series, status) ->
        ConfirmDialog(series.title, stringResource(status.question), stringResource(R.string.action_confirm), onClose = { asked = null }) { actions.onEdit(series, ListEdit.Status(status)) }
    }
    removing?.let { series ->
        ConfirmDialog(series.title, stringResource(R.string.series_remove_question), stringResource(R.string.series_remove_confirm), onClose = { removing = null }) { actions.onRemove(series) }
    }
}

/** Sans réseau. `waiting` : épisodes qui partiront à son retour. */
@Composable
fun OfflineCard(waiting: Int) = Panel(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallIcon(R.drawable.ic_offline, null, 24.dp, Palette.Butter)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.offline_title), style = MaterialTheme.typography.titleMedium)
            Text(
                if (waiting > 0) pluralStringResource(R.plurals.offline_episodes, waiting, waiting) else stringResource(R.string.offline_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** « Mes séries マイシリーズ », le tri, et le temps qu'il reste à rattraper. */
@Composable
private fun SeriesHeading(state: SeriesState, sort: SeriesSort, now: Long, actions: SeriesActions, onPlan: () -> Unit) = Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.series_title), style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.semantics { heading() })
        // Décor, comme dans l'extension : entier ou rien, et inutile à côté d'un titre japonais
        var fits by remember { mutableStateOf(true) }
        Text(
            if (LocalConfiguration.current.locales[0].language == "ja") "" else "マイシリーズ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            onTextLayout = { fits = !it.hasVisualOverflow },
            modifier = Modifier.weight(1f).padding(start = 8.dp).alpha(if (fits) 1f else 0f).clearAndSetSemantics {},
        )
        if ((state.series?.size ?: 0) > 1) SortMenu(SeriesSort.entries, sort, { it.label }, onSort = actions.onSort)
    }
    val left = state.series.orEmpty().map { it.remainingMinutes(now) }.filter { it > 0 }
    if (left.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Text(
                pluralStringResource(R.plurals.series_time_left, left.size, timeText(left.sum()), left.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            PlainButton(onClick = onPlan) {
                SmallIcon(R.drawable.ic_hourglass, null, 14.dp, MaterialTheme.colorScheme.secondary)
                Text(stringResource(R.string.evening_open), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
fun SmallIcon(@DrawableRes icon: Int, label: String?, size: Dp, tint: Color = LocalContentColor.current) =
    Icon(painterResource(icon), contentDescription = label, tint = tint, modifier = Modifier.size(size))

@Composable
fun Notice(notice: SeriesNotice) {
    val text = when (notice.result) {
        SeriesNotice.Result.SAVED -> return
        SeriesNotice.Result.COMPLETED -> R.string.series_completed
        SeriesNotice.Result.PAUSED -> R.string.series_paused
        SeriesNotice.Result.DROPPED -> R.string.series_dropped
        SeriesNotice.Result.RATED -> R.string.series_rated
        SeriesNotice.Result.EDITED -> R.string.entry_saved
        SeriesNotice.Result.NOTED -> R.string.notes_saved
        SeriesNotice.Result.REMOVED -> R.string.series_removed
        SeriesNotice.Result.UNCHANGED -> R.string.series_unchanged
        SeriesNotice.Result.FAILED -> R.string.series_not_saved
        SeriesNotice.Result.OTHER_FAILED -> R.string.series_other_failed
        SeriesNotice.Result.OTHER_KEPT -> R.string.series_other_kept
    }
    val failed = notice.result == SeriesNotice.Result.FAILED || notice.result == SeriesNotice.Result.OTHER_FAILED
    Text(
        stringResource(text, notice.title, notice.done, notice.missed),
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
internal fun <T> SortMenu(choices: List<T>, sort: T, label: (T) -> Int, @DrawableRes icon: Int = R.drawable.ic_clock, onSort: (T) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    PlainButton(onClick = { open = true }) {
        SmallIcon(icon, stringResource(R.string.series_sort), 14.dp)
        Text(stringResource(label(sort)), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp))
        SmallIcon(R.drawable.ic_chevron_down, null, 14.dp)
    }
    Menu(open, onDismiss = { open = false }) {
        choices.forEach { choice ->
            MenuItem(stringResource(label(choice)), trailing = { if (choice == sort) SmallIcon(R.drawable.ic_check, null, 16.dp, MaterialTheme.colorScheme.secondary) }) {
                open = false
                onSort(choice)
            }
        }
    }
}

@Composable
fun Menu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = DropdownMenu(
    expanded = open,
    onDismissRequest = onDismiss,
    modifier = Modifier.keepOpeningHeight(),
    shape = RoundedCornerShape(12.dp),
    containerColor = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    content = content,
)

/** Un sous-menu déplié défile dans le menu : s'il l'agrandissait, le menu serait replacé et une autre ligne arriverait sous le doigt. */
private fun Modifier.keepOpeningHeight() = composed {
    var height by remember { mutableIntStateOf(Constraints.Infinity) }
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(maxHeight = minOf(constraints.maxHeight, height)))
        if (height == Constraints.Infinity) height = placeable.height
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

@Composable
fun MenuItem(text: String, color: Color = MaterialTheme.colorScheme.onSurface, description: String? = null, leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) = DropdownMenuItem(
    text = {
        Column {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    },
    leadingIcon = leading,
    trailingIcon = trailing,
    onClick = onClick,
)

/** Une seule carte, les lignes séparées par un trait. */
@Composable
fun <T> RowCard(items: List<T>, id: (T) -> Int, row: @Composable (T) -> Unit) = Surface(
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column(Modifier.padding(start = 12.dp, end = 4.dp)) {
        items.forEachIndexed { index, item ->
            key(id(item)) {
                if (index > 0) HorizontalDivider(Modifier.padding(end = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                row(item)
            }
        }
    }
}

@Composable
private fun DormantHeader(count: Int, days: Int, open: Boolean, onClick: () -> Unit) = Surface(
    onClick = onClick,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Row(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Image(painterResource(R.drawable.kai_asleep), contentDescription = null, modifier = Modifier.size(36.dp))
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.series_dormant), style = MaterialTheme.typography.titleMedium)
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).padding(horizontal = 7.dp, vertical = 1.dp),
                )
            }
            Text(stringResource(R.string.series_dormant_text, numberText(days)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            painterResource(R.drawable.ic_chevron_down),
            contentDescription = stringResource(if (open) R.string.series_dormant_hide else R.string.series_dormant_show),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp).rotate(if (open) 180f else 0f),
        )
    }
}

@Composable
private fun SeriesRow(series: Series, now: Long, waiting: Boolean, busy: Boolean, excluded: Boolean, links: EntryLinks, actions: SeriesActions, onPreview: () -> Unit, onRate: () -> Unit, onRemove: () -> Unit, onStatus: (ListStatus) -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).combinedClickable(role = Role.Button, onLongClickLabel = stringResource(R.string.preview_label), onLongClick = onPreview) { actions.onDetails(series) }.highlighted(series.id).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(series)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(series.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (waiting) Text(stringResource(R.string.offline_waiting), style = MaterialTheme.typography.labelMedium, color = Palette.Butter)
            else if (excluded) Pill(stringResource(R.string.activity_excluded)) else StatusLine(series, now)
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressStepper(series, busy, actions.onEdit)
                Spacer(Modifier.weight(1f))
                series.remainingMinutes(now).takeIf { it > 0 }?.let { TimeLeft(it) }
            }
        }
        RowActions {
            series.links.firstOrNull()?.let { PlatformButton(series.title, it) { actions.onOpen(it.url) } }
            SeriesMenu(series, busy, excluded, links, actions, onRate, onRemove, onStatus)
        }
    }

/** « Ép. 5 / 28 », − et +. */
@Composable
fun RowScope.ProgressStepper(series: Series, busy: Boolean, onEdit: (Series, ListEdit) -> Unit) {
    val total = series.episodes
    Text(
        progressText(series.progress, total),
        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier.padding(end = 4.dp),
    )
    RowActions {
        StepButton(series, -1, busy, 24.dp, onEdit)
        // Un appui à côté changerait la liste : chacun a ses 40 dp
        Spacer(Modifier.width(16.dp))
        StepButton(series, 1, busy, 24.dp, onEdit)
    }
}

/** − (`delta` à -1) ou + (à 1), et quand chacun est permis. */
@Composable
internal fun StepButton(series: Series, delta: Int, busy: Boolean, size: Dp, onEdit: (Series, ListEdit) -> Unit) =
    if (delta < 0) RowButton(R.drawable.ic_minus, stringResource(R.string.series_minus, series.title), !busy && series.progress > 0, size) { onEdit(series, ListEdit.Step(delta)) }
    else RowButton(R.drawable.ic_plus, stringResource(R.string.series_plus, series.title), !busy && series.canAdvance, size) { onEdit(series, ListEdit.Step(delta)) }

@Composable
fun progressText(progress: Int, total: Int?) = if (total == null) stringResource(R.string.series_progress, progress) else stringResource(R.string.series_progress_of, progress, total)

@Composable
private fun Cover(series: Series) = Column(Modifier.width(42.dp), Arrangement.spacedBy(3.dp)) {
    // Décorative : le titre est écrit à côté
    AsyncImage(
        model = series.cover,
        contentDescription = null,
        modifier = Modifier.size(42.dp, 57.dp).perch(series.id, series.cover, color = series.color, title = series.title).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Crop,
    )
    val total = series.episodes ?: return@Column
    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.fillMaxWidth((series.progress.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)).height(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
    }
}

/** Point et texte, puis l'état de diffusion quand il apprend quelque chose. */
@Composable
private fun StatusLine(series: Series, now: Long) = Row(Modifier.heightIn(min = 20.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    val airing = series.airing?.takeUnless { it == AiringStatus.FINISHED }
    val badge = series.badge(now)
    val color = when (badge) {
        is Badge.Available -> Palette.Mint
        is Badge.Upcoming, Badge.Soon -> Palette.Lavender
        Badge.Unknown, Badge.Finished -> Palette.Muted
    }
    // « Date inconnue » et « Série terminée » n'ajoutent rien à la pastille
    if (airing == null || (badge != Badge.Unknown && badge != Badge.Finished)) {
        Row(Modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(color, CircleShape))
            Text(badgeText(badge), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    // La date passe avant : c'est la pastille qui se tronque
    if (airing != null) AiringChip(airing, Modifier.weight(1f, fill = false))
}

@Composable
fun AiringChip(airing: AiringStatus, modifier: Modifier = Modifier) {
    val (icon, text, color) = when (airing) {
        AiringStatus.RELEASING -> Triple(R.drawable.ic_play, R.string.airing_releasing, Palette.Mint)
        AiringStatus.NOT_YET_RELEASED -> Triple(R.drawable.ic_calendar, R.string.airing_upcoming, Palette.Muted)
        AiringStatus.HIATUS -> Triple(R.drawable.ic_pause, R.string.airing_hiatus, Palette.Butter)
        AiringStatus.CANCELLED -> Triple(R.drawable.ic_ban, R.string.airing_cancelled, Palette.Danger)
        AiringStatus.FINISHED -> return
    }
    Row(
        modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        SmallIcon(icon, null, 10.dp, color)
        Text(stringResource(text), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Petit à l'écran, mais Compose accepte le doigt sur 48 dp. */
@Composable
fun RowButton(@DrawableRes icon: Int, label: String, enabled: Boolean, size: Dp = 32.dp, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant, onClick: () -> Unit) = Box(
    Modifier.size(size).clip(CircleShape).clickable(enabled, onClickLabel = null, role = Role.Button, onClick = onClick),
    Alignment.Center,
) { SmallIcon(icon, label, 16.dp, tint.copy(alpha = if (enabled) 1f else 0.4f)) }

@Composable
private fun TimeLeft(minutes: Int) {
    val spoken = stringResource(R.string.series_time_left_spoken, timeText(minutes))
    Row(Modifier.clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        SmallIcon(R.drawable.ic_hourglass, null, 12.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.series_about, timeText(minutes)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun timeText(minutes: Int): String = when (val time = roundedTime(minutes)) {
    is RoundedTime.Minutes -> stringResource(R.string.time_minutes, time.value)
    is RoundedTime.Hours -> stringResource(R.string.time_hours, NumberFormat.getInstance().format(time.value))
}

@Composable
fun PlatformButton(title: String, link: PlatformLink, onClick: () -> Unit) {
    val label = stringResource(R.string.series_open_title_on, title, link.platform.label)
    Box(
        Modifier.padding(start = 8.dp).size(32.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        Alignment.Center,
    ) { PlatformLogo(link.platform, 18.dp) }
}

@Composable
private fun SeriesMenu(series: Series, busy: Boolean, excluded: Boolean, links: EntryLinks, actions: SeriesActions, onRate: () -> Unit, onRemove: () -> Unit, onStatus: (ListStatus) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> () -> Unit = { action -> { open = false; action() } }
    RowButton(R.drawable.ic_more, stringResource(R.string.series_menu, series.title), !busy) { open = true }
    Menu(open, onDismiss = { open = false }) {
        val ink = MaterialTheme.colorScheme.onSurface
        val item: @Composable (Int, String, Color, Color, () -> Unit) -> Unit = { icon, text, tint, color, action ->
            MenuItem(text, color, leading = { SmallIcon(icon, null, 16.dp, tint) }, onClick = close(action))
        }
        item(R.drawable.ic_pause, stringResource(ListStatus.PAUSED.action), Palette.Butter, ink) { onStatus(ListStatus.PAUSED) }
        item(R.drawable.ic_close, stringResource(ListStatus.DROPPED.action), Palette.Danger, ink) { onStatus(ListStatus.DROPPED) }
        item(R.drawable.ic_check, stringResource(ListStatus.COMPLETED.action), Palette.Mint, ink) { onStatus(ListStatus.COMPLETED) }
        MenuDivider()
        item(R.drawable.ic_star, stringResource(R.string.series_rate), Palette.Butter, ink, onRate)
        item(R.drawable.ic_pencil, stringResource(R.string.notes_menu), Palette.Lavender, ink) { actions.onNotes(series) }
        if (links.aniList && series.id > 0) {
            item(R.drawable.ic_list, stringResource(R.string.order_title), ink, ink) { actions.onOrder(series) }
            item(R.drawable.ic_sparkles, stringResource(R.string.similar_title), ink, ink) { actions.onSimilar(series) }
        }
        MenuDivider()
        SubMenu(R.drawable.ic_external, stringResource(R.string.series_open_entry)) {
            val aniList = if (series.id > 0) Tracker.ANILIST to aniListPage(series.id) else null
            val mal = series.malId?.takeIf { links.mal }?.let { Tracker.MAL to malPage(it) }
            (if (links.malFirst) listOfNotNull(mal, aniList) else listOfNotNull(aniList, mal)).forEach { (service, page) ->
                MenuItem(service.label, leading = { TrackerLogo(service, 20.dp) }, onClick = close { actions.onOpen(page) })
            }
            // La première plateforme a déjà son bouton
            series.links.drop(1).forEach { link -> MenuItem(link.platform.label, leading = { PlatformLogo(link.platform, 20.dp) }, onClick = close { actions.onOpen(link.url) }) }
        }
        val searchable = series.searchable(links.followed)
        if (searchable.isNotEmpty()) SubMenu(R.drawable.ic_search, stringResource(R.string.series_search)) {
            searchable.forEach { platform -> MenuItem(platform.label, leading = { PlatformLogo(platform, 20.dp) }, onClick = close { actions.onOpen(searchPage(platform, series.title)) }) }
        }
        MenuDivider()
        item(if (excluded) R.drawable.ic_sync else R.drawable.ic_ban, stringResource(if (excluded) R.string.series_reactivate else R.string.review_exclude), if (excluded) Palette.Mint else ink, ink) { actions.onExclude(series, !excluded) }
        item(R.drawable.ic_trash, stringResource(R.string.series_remove), Palette.Danger, Palette.Danger, onRemove)
    }
}

/** Fiches et recherches proposées par le menu d'une série. `mal` : compte MyAnimeList connecté ; `malFirst` : sa fiche passe devant. `aniList` : sans ce compte, ni « Pour toi », ni ordre de visionnage, ni séries similaires. */
class EntryLinks(val mal: Boolean = false, val malFirst: Boolean = false, val followed: Set<Platform> = Platform.entries.toSet(), val aniList: Boolean = true)

@Composable
private fun MenuDivider() = HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

/** Le sous-menu de l'extension, déplié sur place : un second menu flottant ne tiendrait pas à côté sur un téléphone. */
@Composable
private fun SubMenu(@DrawableRes icon: Int, text: String, content: @Composable ColumnScope.() -> Unit) {
    var open by remember { mutableStateOf(false) }
    MenuItem(
        text,
        leading = { SmallIcon(icon, null, 16.dp) },
        trailing = { Box(Modifier.rotate(if (open) 0f else -90f)) { SmallIcon(R.drawable.ic_chevron_down, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant) } },
    ) { open = !open }
    if (open) {
        val shown = remember { BringIntoViewRequester() }
        LaunchedEffect(Unit) { shown.bringIntoView() }
        Column(Modifier.bringIntoViewRequester(shown).padding(horizontal = 12.dp).background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small), content = content)
    }
}


@Composable
fun badgeText(badge: Badge): String = when (badge) {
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

/** Un changement de statut ou un retrait fait partir la série de l'écran : il est confirmé d'abord. */
@Composable
internal fun ConfirmDialog(title: String, question: String, action: String, onClose: () -> Unit, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = { Text(question, style = MaterialTheme.typography.bodyLarge) },
    confirmButton = {
        SecondaryButton(onClick = {
            onClose()
            onConfirm()
        }) { Text(action) }
    },
    dismissButton = { PlainButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } },
)

/** Note sur 10, par demi-points ; rien n'est envoyé avant « Enregistrer ». */
@Composable
internal fun ScoreDialog(series: Series, score: Double?, onClose: () -> Unit, onSave: (Double) -> Unit) {
    var halves by remember { mutableFloatStateOf(((score ?: 0.0) * 2).toFloat()) }
    val value = halves.roundToInt() / 2.0
    val label = stringResource(R.string.series_score)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(series.title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val mood = scoreMood(value)
                Box(Modifier.fillMaxWidth(), Alignment.Center) { ScoreKai(mood, 72.dp) }
                Text(
                    if (value == 0.0) stringResource(R.string.series_not_rated) else stringResource(R.string.series_score_value, NumberFormat.getInstance().format(value)),
                    style = MaterialTheme.typography.titleMedium,
                )
                // Sans note, la ligne reste vide : la série n'est pas forcément terminée
                Text(mood?.let { stringResource(it.phrase) }.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(halves, onValueChange = { halves = it }, valueRange = 0f..20f, steps = 19, colors = sliderColors(), modifier = Modifier.semantics { contentDescription = label })
            }
        },
        confirmButton = {
            PrimaryButton(enabled = value > 0 && value != score, onClick = {
                onClose()
                onSave(value)
            }) { Text(stringResource(R.string.series_score_save)) }
        },
        dismissButton = { PlainButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } },
    )
}

internal val ListStatus.action
    get() = when (this) {
        ListStatus.PAUSED -> R.string.series_pause
        ListStatus.DROPPED -> R.string.series_drop
        else -> R.string.series_complete
    }

internal val ListStatus.question
    get() = when (this) {
        ListStatus.PAUSED -> R.string.series_pause_question
        ListStatus.DROPPED -> R.string.series_drop_question
        else -> R.string.series_complete_question
    }
