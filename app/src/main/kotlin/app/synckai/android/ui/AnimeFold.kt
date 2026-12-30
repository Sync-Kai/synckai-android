package app.synckai.android.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.synckai.android.R
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.Resume
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.partAt
import app.synckai.android.core.list.preferring
import app.synckai.android.service.AnimePageState
import app.synckai.android.service.SeriesNotice
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val BAR_MS = 180
private val BAR = 60.dp

/** Marge en haut de la fiche, et entre deux parties. */
internal val PART_GAP = 16.dp

/** Ce qui a pu suivre un appui sur − ou +, loin du bloc « Ta liste ». */
private val STEP_TROUBLE = setOf(SeriesNotice.Result.UNCHANGED, SeriesNotice.Result.FAILED, SeriesNotice.Result.OTHER_FAILED)

/** Parties de la fiche, dans l'ordre. `label` : leur nom dans le sommaire, `null` si elles n'y sont pas. Les petits blocs vont ensemble : jamais plus de dix cases. */
internal enum class PagePart(@get:StringRes val label: Int?) {
    HEADING(null),
    ADD(null),
    LIST(R.string.page_list),
    FRIENDS(null),
    TALKS(null),
    WATCH(R.string.reco_where),
    /** Sans plateforme. */
    TRAILER(R.string.page_trailer),
    ORIGIN(R.string.origin_title),
    SYNOPSIS(R.string.page_synopsis),
    TAGS(R.string.page_tags),
    CHARACTERS(R.string.page_characters),
    RELATED(R.string.page_related),
    STAFF(R.string.page_staff),
    /** Avec les statuts des membres. */
    SCORES(R.string.profile_scores),
    /** Sans note : un anime annoncé. */
    STATUSES(R.string.profile_statuses),
    REVIEWS(R.string.page_reviews),
    INFO(R.string.page_info),
}

/** Où sont les parties affichées, pour savoir laquelle on lit et y aller. `bar` et `gap` : hauteur de la barre et `PART_GAP`, en pixels. */
@Stable
internal class PageParts(private val scroll: ScrollState, private val bar: Int, private val gap: Int) {
    /** Haut et bas de chacune, depuis le haut de la page. */
    private val places = mutableStateMapOf<PagePart, IntRange>()

    /** Partie choisie dans le sommaire, tant que la page n'a pas bougé depuis : une des dernières ne remonte pas toujours jusqu'à la barre. */
    private var chosen by mutableStateOf<Pair<PagePart, Int>?>(null)

    val named: List<PagePart> get() = places.keys.filter { it.label != null }.sorted()

    val current: PagePart?
        get() = chosen?.takeIf { it.second == scroll.value }?.first
            ?: partAt(named.mapNotNull { part -> places[part]?.let { part to it.first } }, scroll.value + bar + gap, scroll.value >= scroll.maxValue)

    /** `null` : pas encore placée. */
    private fun behind(part: PagePart): Boolean? = places[part]?.let { it.last <= scroll.value + bar }

    /** Entièrement remontée derrière la barre du haut. Au retour d'une rotation, vaut ce qu'on savait jusqu'à ce que la page soit placée : la barre du bas, absente un instant, ferait remonter la page. */
    @Composable
    fun isPassed(part: PagePart): Boolean {
        val passed by remember(this, part) { derivedStateOf { behind(part) } }
        var known by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(passed) { passed?.let { known = it } }
        return passed ?: known
    }

    suspend fun goTo(part: PagePart) {
        val top = places[part]?.first ?: return
        scroll.animateScrollTo(top - bar - gap / 2)
        chosen = part to scroll.value
    }

    /** Pose une partie dans la page. */
    @Composable
    fun Part(part: PagePart, content: @Composable ColumnScope.() -> Unit) {
        DisposableEffect(part) { onDispose { places.remove(part) } }
        Column(
            Modifier.onPlaced {
                val top = it.positionInParent().y.roundToInt() + gap
                places[part] = top..top + it.size.height
            },
            Arrangement.spacedBy(PART_GAP),
            content = content,
        )
    }
}

@Composable
internal fun rememberPageParts(scroll: ScrollState): PageParts {
    val density = LocalDensity.current
    return remember(scroll, density) { with(density) { PageParts(scroll, BAR.roundToPx(), PART_GAP.roundToPx()) } }
}

/** L'en-tête passé, son titre reste en haut et ouvre le sommaire. À poser par-dessus la page. */
@Composable
internal fun FoldedHeading(page: AnimePage, parent: String?, parts: PageParts, onBack: () -> Unit) {
    val folded = parts.isPassed(PagePart.HEADING)
    var opened by rememberSaveable { mutableStateOf(false) }
    // Un écran tourné peut ramener l'en-tête
    LaunchedEffect(folded) { if (!folded) opened = false }
    val open = opened && folded
    val scope = rememberCoroutineScope()
    BackHandler(open) { opened = false }
    val close = stringResource(R.string.page_contents_close)
    if (open) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(interactionSource = null, indication = null) { opened = false }.semantics { contentDescription = close })
    AnimatedVisibility(folded, enter = fadeIn(tween(BAR_MS)), exit = fadeOut(tween(BAR_MS))) {
        // `Surface` arrête aussi le doigt : rien ne s'ouvre dessous
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                val density = LocalDensity.current
                // Hauteur fixe, comme le menu : au-delà de 1,3, les deux lignes n'y tiendraient plus
                CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
                    Row(Modifier.fillMaxWidth().height(BAR).padding(start = sideMargin() - 12.dp, end = sideMargin()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        if (parent == null) RowButton(R.drawable.ic_close, stringResource(R.string.page_close), true, 40.dp, onClick = onBack)
                        else Box(Modifier.rotate(90f)) { RowButton(R.drawable.ic_chevron_down, stringResource(R.string.settings_back, parent), true, 40.dp, onClick = onBack) }
                        Portrait(page.cover, Modifier.size(32.dp, 44.dp))
                        Row(
                            Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.small).clickable(onClickLabel = if (open) close else stringResource(R.string.page_contents), role = Role.Button) { opened = !open },
                            Arrangement.spacedBy(8.dp),
                            Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                val current by remember(parts) { derivedStateOf { parts.current?.label } }
                                Text(page.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                current?.let { Text(stringResource(it), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                            Box(Modifier.rotate(if (open) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 20.dp, MaterialTheme.colorScheme.secondary) }
                        }
                    }
                }
                if (open) Contents(parts) { part ->
                    opened = false
                    scope.launch { parts.goTo(part) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** Les parties de cette fiche, sur deux colonnes : tout se voit sans rien faire défiler de côté. */
@Composable
private fun Contents(parts: PageParts, onChoose: (PagePart) -> Unit) {
    val title = stringResource(R.string.page_contents)
    Column(Modifier.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(horizontal = sideMargin()).padding(top = 4.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
        parts.named.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { part -> part.label?.let { ContentsCell(stringResource(it), part == parts.current, Modifier.weight(1f)) { onChoose(part) } } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ContentsCell(text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
        .background(if (on) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
        .border(1.dp, if (on) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
        .selectable(on, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 4.dp),
    Alignment.CenterStart,
) { Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }

/** Les boutons de la liste, au pouce une fois ceux de la page passés. `addable` : pas encore dans la liste, et on peut l'y mettre. À poser sous la page. */
@Composable
internal fun ThumbBar(state: AnimePageState, page: AnimePage, series: Series?, addable: Boolean, busy: Boolean, notice: SeriesNotice?, now: Long, resume: Resume?, parts: PageParts, actions: AnimeActions) {
    // La plateforme de « Où j'en étais ? », sinon la préférée
    val link = if (series == null || !series.canWatch(now)) null else page.links.find { it.platform == resume?.platform } ?: page.links.preferring(LocalPreferred.current).firstOrNull()
    val passed = parts.isPassed(if (addable) PagePart.ADD else if (link != null) PagePart.WATCH else PagePart.LIST)
    AnimatedVisibility(passed && (addable || series != null), enter = fadeIn(tween(BAR_MS)), exit = fadeOut(tween(BAR_MS))) {
        DisposableEffect(Unit) { onDispose { actions.onFoot(0) } }
        Surface(Modifier.fillMaxWidth().onSizeChanged { actions.onFoot(it.height) }) {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.padding(horizontal = sideMargin(), vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
                    if (series != null) {
                        notice?.takeIf { it.result in STEP_TROUBLE }?.let { Notice(it) }
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                            val total = series.episodes
                            val spoken = progressText(series.progress, total)
                            Row(Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape), verticalAlignment = Alignment.CenterVertically) {
                                StepButton(series, -1, busy, 40.dp, actions.onEdit)
                                Text(if (total == null) "${series.progress}" else "${series.progress} / $total", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), maxLines = 1, modifier = Modifier.semantics { contentDescription = spoken })
                                StepButton(series, 1, busy, 40.dp, actions.onEdit)
                            }
                            if (link != null) {
                                val label = stringResource(R.string.page_watch, series.progress + 1)
                                val where = "$label · ${link.platform.label}"
                                PrimaryButton(onClick = { actions.onOpen(link.url) }, Modifier.weight(1f).semantics { contentDescription = where }) {
                                    SmallIcon(R.drawable.ic_play, null, 16.dp)
                                    Text(label, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp), modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    } else if (addable) AddToList(state, page, notice, actions)
                }
            }
        }
    }
}
