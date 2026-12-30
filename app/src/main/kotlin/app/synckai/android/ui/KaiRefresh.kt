package app.synckai.android.ui

import java.time.LocalTime
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import app.synckai.android.R
import app.synckai.android.core.kai.holidayOn
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** « Actualiser » pour un lecteur d'écran, qui ne tire pas la liste : action du titre de la page. */
internal val LocalRefresh = staticCompositionLocalOf<(() -> Unit)?> { null }

/** De 0 à 1 : où en est le Kai qui descend quand on tire la page. Celui d'un premier chargement s'efface d'autant. */
internal val LocalPull = staticCompositionLocalOf<() -> Float> { { 0f } }

/** Nombre de Kai qui attendent dans la fiche ouverte à côté de la liste : celui de la liste s'efface pendant ce temps. */
internal val LocalPageWaits = staticCompositionLocalOf<MutableIntState?> { null }

/** Place faite à Kai au-dessus de la page. */
private val GAP = 64.dp

/** Avec sa phrase en dessous. */
private val LATE_GAP = 92.dp

/** Jusqu'à 5 h, Kai dort. */
private const val MORNING = 5

/** Une lecture qui ne commence pas dans ce délai n'aura pas lieu : rien à relire. */
private const val START_MS = 500L

/** Le temps de voir comment la lecture s'est terminée. */
private const val OUTCOME_MS = 600L

/** Une attente plus courte se passe de Kai : il ne ferait que clignoter. */
private const val LATE_MS = 200
private const val ARRIVAL_MS = 120

/** Kai cligne des yeux pendant une longue lecture. */
private const val IDLE_MS = 900L
private val WAITING = setOf(KaiFace.BUSY, KaiFace.SEARCHING)

/**
 * Tirer la page vers le bas la relit. Kai descend avec elle, sourit quand on peut lâcher, regarde sa flèche pendant la
 * lecture, puis fait un clin d'œil, ou grimace en cas d'échec. Tard dans la nuit, il dort et le dit ; un jour de fête, il est déguisé. `onRefresh` : `null` quand il n'y a rien à relire.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KaiRefresh(loading: Boolean, failed: Boolean, onRefresh: (() -> Unit)?, time: LocalTime = LocalTime.now(), today: LocalDate = LocalDate.now(), content: @Composable () -> Unit) {
    if (onRefresh == null) return content()
    val state = rememberPullToRefreshState()
    val late = time.hour < MORNING
    val holiday = remember(today) { holidayOn(today) }
    val gap = if (late) LATE_GAP else GAP
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val isLoading by rememberUpdatedState(loading)
    val hasFailed by rememberUpdatedState(failed)
    // Une lecture lancée à l'ouverture de l'écran ne fait pas descendre Kai : seulement celle qu'on demande
    var asked by remember { mutableStateOf(false) }
    var outcome by remember { mutableStateOf<KaiFace?>(null) }
    val refresh = {
        if (!asked) {
            asked = true
            outcome = null
            onRefresh()
            scope.launch {
                withTimeoutOrNull(START_MS) { snapshotFlow { isLoading }.first { it } }
                snapshotFlow { isLoading }.first { !it }
                outcome = if (hasFailed) KaiFace.HURT else KaiFace.WINK
                delay(OUTCOME_MS)
                asked = false
                snapshotFlow { state.distanceFraction }.first { it == 0f }
                outcome = null
            }
        }
    }
    val reached by remember { derivedStateOf { state.distanceFraction >= 1f } }
    val visible by remember { derivedStateOf { state.distanceFraction > 0f } }
    LaunchedEffect(reached) { if (reached && !asked && outcome == null) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    PullToRefreshBox(asked, refresh, Modifier.fillMaxSize().clipToBounds(), state, indicator = {
        if (visible || asked) {
            val label = stringResource(R.string.series_refresh)
            BlinkingKai(
                outcome ?: if (late) KaiFace.DREAMING else if (asked) KaiFace.BUSY else if (reached) holiday?.face ?: KaiFace.HAPPY else KaiFace.AWAKE,
                Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 12.dp).size(48.dp).graphicsLayer {
                    val shown = state.distanceFraction.coerceIn(0f, 1f)
                    // Au milieu de la place faite par la page
                    translationY = (state.distanceFraction - 1f) * gap.toPx() / 2
                    scaleX = 0.5f + shown / 2
                    scaleY = scaleX
                    alpha = shown
                }.then(if (asked) Modifier.semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    liveRegion = LiveRegionMode.Polite
                } else Modifier),
                holiday?.let { painterResource(it.outfit) },
            )
            if (late) Text(
                stringResource(R.string.kai_late, time.format(clock())),
                Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 64.dp).graphicsLayer {
                    translationY = (state.distanceFraction - 1f) * gap.toPx() / 2
                    alpha = state.distanceFraction.coerceIn(0f, 1f)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }) {
        Box(Modifier.graphicsLayer { translationY = state.distanceFraction * gap.toPx() }) {
            val beside = LocalPull.current
            CompositionLocalProvider(LocalRefresh provides refresh, LocalPull provides remember(state, beside) { { maxOf(beside(), state.distanceFraction) } }, content = content)
        }
    }
}

/** Kai ferme les yeux pour changer d'expression. */
@Composable
internal fun BlinkingKai(face: KaiFace, modifier: Modifier, costume: Painter? = null) {
    var shown by remember { mutableStateOf(face) }
    val open = remember { Animatable(1f) }
    val context = LocalContext.current
    LaunchedEffect(face) {
        if (face != shown) open.animateTo(0.1f, tween(BLINK_MS))
        shown = face
        open.animateTo(1f, tween(BLINK_MS))
        while (face in WAITING && context.hasAnimations()) {
            delay(IDLE_MS)
            open.animateTo(0.1f, tween(BLINK_MS))
            open.animateTo(1f, tween(BLINK_MS))
        }
    }
    Kai(shown, modifier, costume) { open.value }
}

/** Attente d'un écran ou d'une feuille ; `small` : d'un panneau, d'un en-tête ou d'une petite fenêtre. Un lecteur d'écran n'en dit que le texte. Sa place est prise dès le début : rien ne bouge quand il arrive. */
@Composable
internal fun KaiLoading(text: String, face: KaiFace = KaiFace.BUSY, small: Boolean = false) {
    val spoken = Modifier.late().semantics(mergeDescendants = true) {
        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        liveRegion = LiveRegionMode.Polite
    }
    if (small) Row(spoken, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        WaitingKai(face, Modifier.size(40.dp))
        Hint(text)
    } else Column(spoken.fillMaxWidth().padding(vertical = 48.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        WaitingKai(face, Modifier.size(96.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Invisible le temps d'une attente courte. */
@Composable
internal fun Modifier.late(): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(ARRIVAL_MS, delayMillis = LATE_MS)) }
    return graphicsLayer { alpha = shown.value }
}

/** S'efface quand on tire la page, ou quand la fiche d'à côté attend aussi : un seul Kai à la fois. */
@Composable
internal fun WaitingKai(face: KaiFace, modifier: Modifier) {
    val pull = LocalPull.current
    val waits = LocalPageWaits.current
    if (waits != null) DisposableEffect(waits) {
        waits.intValue++
        onDispose { waits.intValue-- }
    }
    BlinkingKai(face, modifier.graphicsLayer { alpha = 1f - pull().coerceIn(0f, 1f) })
}
