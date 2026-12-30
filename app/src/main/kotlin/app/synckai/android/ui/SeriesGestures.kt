package app.synckai.android.ui

import app.synckai.android.core.list.Badge
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.badge
import app.synckai.android.core.list.decode
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.service.SeriesState
import app.synckai.android.service.SeriesUndo
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Il reste un épisode à marquer. */
internal val Series.canAdvance get() = episodes.let { it == null || progress < it }

/** Et il est sorti, pour ce qu'on en sait : le bouton « + » reste là pour une avant-première. */
internal fun Series.canWatch(now: Long) = canAdvance && badge(now) !is Badge.Upcoming

/** Vers la droite : un épisode de plus, `null` s'il n'en reste pas ; vers la gauche : mettre en pause. Rien avant 72 dp, et un geste plus long n'en fait pas plus. */
@Composable
internal fun SwipeRow(enabled: Boolean, onAdd: (() -> Unit)?, onPause: () -> Unit, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reach = with(LocalDensity.current) { 72.dp.toPx() }
    var shift by remember { mutableFloatStateOf(0f) }
    var back by remember { mutableStateOf<Job?>(null) }
    val side by remember { derivedStateOf { if (shift > 0f) 1 else if (shift < 0f) -1 else 0 } }
    val reached by remember(reach) { derivedStateOf { abs(shift) >= reach } }
    LaunchedEffect(reached) { if (reached) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    Box {
        if (side != 0) Row(
            Modifier.matchParentSize().background(if (side > 0) Palette.Mint else Palette.Butter, MaterialTheme.shapes.small).padding(horizontal = 16.dp),
            if (side > 0) Arrangement.Start else Arrangement.End,
            Alignment.CenterVertically,
        ) {
            if (side > 0) Text("+1", style = MaterialTheme.typography.titleMedium, color = Palette.OnFill) else SmallIcon(R.drawable.ic_pause, null, 24.dp, Palette.OnFill)
        }
        Box(
            Modifier.offset { IntOffset(shift.roundToInt(), 0) }
                .then(if (side != 0) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier)
                .draggable(
                    rememberDraggableState { shift = (shift + it).coerceIn(-1.25f * reach, if (onAdd == null) 0f else 1.25f * reach) },
                    Orientation.Horizontal,
                    enabled,
                    onDragStarted = { back?.cancel() },
                    onDragStopped = {
                        val end = shift
                        back = scope.launch { animate(end, 0f) { value, _ -> shift = value } }
                        if (end >= reach) onAdd?.invoke() else if (end <= -reach) onPause()
                    },
                ),
        ) { content() }
    }
}

/** « Épisode 8 de Frieren ajouté », « Annuler ». */
@Composable
internal fun UndoBar(undo: SeriesUndo, onUndo: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).padding(start = 16.dp, end = 4.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Text(
        stringResource(if (undo.removed) R.string.series_back else R.string.series_added, undo.episode, undo.series.title),
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
    PlainButton(onUndo) { Text(stringResource(R.string.reco_undo), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeriesPreviewSheet(series: Series, now: Long, busy: Boolean, actions: SeriesActions, onRate: () -> Unit, onPause: () -> Unit, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { SeriesPreview(series, now, busy, actions, onRate, onPause, onClose) }

/** L'appui long : où en est la série, et les gestes les plus courants. Chacun appelle d'abord `onClose`, qui referme la feuille. */
@Composable
internal fun SeriesPreview(series: Series, now: Long, busy: Boolean, actions: SeriesActions, onRate: () -> Unit, onPause: () -> Unit, onClose: () -> Unit) =
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            // Décorative : le titre est écrit à côté
            AsyncImage(series.cover, null, Modifier.size(84.dp, 120.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(series.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                Text(
                    listOfNotNull(progressText(series.progress, series.episodes), series.minutes?.let { stringResource(R.string.time_minutes, it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(badgeText(series.badge(now)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }
        val item: @Composable (Int, String, Color, () -> Unit) -> Unit = { icon, text, tint, action ->
            PreviewAction(icon, text, tint) {
                onClose()
                action()
            }
        }
        series.links.forEach { link -> MenuItem(stringResource(R.string.preview_on, link.platform.label), leading = { PlatformLogo(link.platform, 20.dp) }) { onClose(); actions.onOpen(link.url) } }
        if (!busy) {
            if (series.canWatch(now)) item(R.drawable.ic_plus, stringResource(R.string.preview_add), Palette.Mint) { actions.onAddOne(series) }
            item(R.drawable.ic_star, stringResource(R.string.series_rate), Palette.Butter, onRate)
            item(R.drawable.ic_pencil, stringResource(R.string.notes_menu), Palette.Lavender) { actions.onNotes(series) }
            item(R.drawable.ic_pause, stringResource(ListStatus.PAUSED.action), Palette.Butter, onPause)
        }
    }

/** L'aperçu à droite de la liste. Il n'y cache rien : il reste ouvert après un geste, jusqu'à la croix ou « retour ». */
@Composable
internal fun SeriesPreviewPane(series: Series, state: SeriesState, now: Long, actions: SeriesActions, onClose: () -> Unit) = key(series.id) {
    var rating by remember { mutableStateOf(false) }
    var pausing by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    // Les 16 dp de chaque côté sont déjà dans `SeriesPreview`
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = sideMargin() - 16.dp)) {
        Box(Modifier.padding(16.dp)) { PageTop(null, R.string.preview_label, onClose) }
        SeriesPreview(series, now, series.id in state.busy, actions, onRate = { rating = true }, onPause = { pausing = true }) {}
    }
    if (rating) ScoreDialog(series, series.score?.let(state.format::decode), onClose = { rating = false }) { actions.onRate(series, it) }
    if (pausing) ConfirmDialog(series.title, stringResource(ListStatus.PAUSED.question), stringResource(R.string.action_confirm), onClose = { pausing = false }) { actions.onEdit(series, ListEdit.Status(ListStatus.PAUSED)) }
}

@Composable
private fun PreviewAction(@DrawableRes icon: Int, text: String, tint: Color, onClick: () -> Unit) = MenuItem(text, leading = { SmallIcon(icon, null, 20.dp, tint) }, onClick = onClick)
