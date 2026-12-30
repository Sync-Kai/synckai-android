package app.synckai.android.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import java.time.ZoneId
import java.time.LocalDate
import java.time.Instant
import java.text.Collator
import app.synckai.android.ui.theme.Palette
import app.synckai.android.core.list.sorts
import app.synckai.android.core.list.sortedBy
import app.synckai.android.core.list.genres
import app.synckai.android.core.list.ListSort
import coil3.compose.AsyncImage
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import app.synckai.android.data.ListFormat
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.matching
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.remember
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.AnimeList
import app.synckai.android.core.list.ListAnime
import app.synckai.android.service.ListsState

/** « Mes séries » ou « Mes listes », sous le titre de « En cours ». */
@Composable
fun WatchingTabs(lists: Boolean, bubble: Bubble = remember { Bubble(if (lists) 1 else 0) }, onSelect: (Boolean) -> Unit) =
    Segmented(listOf(stringResource(R.string.series_title), stringResource(R.string.lists_title)), if (lists) 1 else 0, bubble = bubble) { onSelect(it == 1) }

/** Les mêmes onglets, puis le service dont les listes sont montrées, quand les deux comptes sont connectés. */
@Composable
fun ListsTabs(shown: Tracker, both: Boolean, onService: (Tracker) -> Unit, bubble: Bubble = remember { Bubble(1) }, serviceBubble: Bubble = remember { Bubble(shown.ordinal) }, onSelect: (Boolean) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    WatchingTabs(true, bubble, onSelect)
    if (both) Segmented(Tracker.entries.map { it.label }, shown.ordinal, bubble = serviceBubble) { onService(Tracker.entries[it]) }
}

/** Comment les listes se montrent. `pinned` : « À voir en premier », dans « À regarder » seulement. */
data class ListView(val format: ListFormat = ListFormat.ROWS, val sort: ListSort = ListSort.SCORE, val pinned: Set<Int> = emptySet())

/** Les listes de la personne : les siennes d'abord, qui n'existent que sur AniList, puis une par statut. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListsScreen(state: ListsState, onOpen: (Int) -> Unit, view: ListView = ListView(), onView: ((ListView) -> ListView) -> Unit = {}, tabs: @Composable () -> Unit) = BoxWithConstraints {
    val format = view.format
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val lists = state.lists.orEmpty()
    // « En cours » tant que rien n'est choisi. Une liste a pu être supprimée ou vidée depuis
    val open = lists.find { it.key == chosen } ?: lists.find { it.status == ListStatus.CURRENT } ?: lists.firstOrNull()
    var filtering by rememberSaveable { mutableStateOf(false) }
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    val genres = remember(open) { open?.animes.orEmpty().genres() }
    val sorts = remember(open) { open?.animes.orEmpty().sorts() }
    // Un tri ou un genre que la liste ouverte ne permet pas attend la suivante
    val sort = view.sort.takeIf { it in sorts } ?: ListSort.SCORE
    val only = genre?.takeIf { it in genres }
    val pins = if (open?.status == ListStatus.PLANNING) view.pinned else emptySet()
    val shown = remember(open, query, sort, only, pins) {
        open?.animes.orEmpty().filter { only == null || only in it.genres }.matching(query).sortedBy(sort, pins, Collator.getInstance()::compare)
    }
    val first = shown.takeWhile { it.id in pins }
    val scroll = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val scrolled by remember { derivedStateOf { scroll.firstVisibleItemIndex > 0 } }
    // Autant de colonnes que la largeur en permet, une fiche ouverte à côté comprise
    val room = maxWidth - sideMargin() * 2
    val columns = when (format) {
        ListFormat.ROWS -> 1
        ListFormat.COVERS -> (room / 120.dp).toInt().coerceAtLeast(3)
        ListFormat.MOSAIC -> (room / 72.dp).toInt().coerceAtLeast(5)
    }
    LazyColumn(
        state = scroll,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.nav_watching)) }
        item { tabs() }
        if (state.failed) item {
            Hint(stringResource(R.string.series_failed))
            LocalRefresh.current?.let { RetryAfterBreather(it) }
        }
        if (state.lists == null && !state.failed) item { KaiLoading(stringResource(R.string.lists_loading)) }
        if (state.lists?.isEmpty() == true) item { Panel { Hint(stringResource(R.string.lists_none)) } }
        val (custom, statuses) = lists.partition { it.name != null }
        listOf(R.string.lists_custom to custom, R.string.profile_statuses to statuses).forEach { (title, group) ->
            if (group.isNotEmpty()) item(title) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(title), Modifier.padding(top = 8.dp))
                    FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                        group.forEach { list -> ChoiceChip("${nameOf(list)} · ${numberText(list.animes.size)}", list == open) { chosen = list.key } }
                    }
                }
            }
        }
        if (open != null) {
            // Reste en haut d'une longue liste, avec le retour au choix des listes
            stickyHeader("name") {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(nameOf(open), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (scrolled) PlainButton(onClick = { scope.launch { scroll.animateScrollToItem(0) } }) { Text(stringResource(R.string.lists_change)) }
                    if (genres.size > 1) RowButton(
                        R.drawable.ic_filter,
                        only?.let { stringResource(R.string.lists_filtered, genreText(it)) } ?: stringResource(R.string.lists_filter),
                        true, 48.dp, if (filtering || only != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        filtering = !filtering
                        // Le bouton reste sous la main en bas d'une longue liste, mais pas les genres
                        if (filtering && scrolled) scope.launch { scroll.animateScrollToItem(0) }
                    }
                    if (open.animes.isNotEmpty()) FormatMenu(format) { choice -> onView { it.copy(format = choice) } }
                }
            }
            if (open.animes.size > 1) item("sort") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // La durée ne dit rien s'il en manque beaucoup
                    val lengths = shown.mapNotNull { it.length }
                    val total = if (lengths.isNotEmpty() && lengths.size * 2 >= shown.size) stringResource(R.string.series_about, timeText(lengths.sum())) else null
                    Text(
                        listOfNotNull(pluralStringResource(R.plurals.lists_titles, shown.size, numberText(shown.size)), total).joinToString(" · "),
                        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SortMenu(sorts, sort, { it.label }, R.drawable.ic_sort) { choice -> onView { it.copy(sort = choice) } }
                }
            }
            if (filtering && genres.size > 1) item("genres") {
                Panel {
                    FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                        val names = genres.keys.associateWith { genreText(it) }
                        names.entries.sortedWith { a, b -> Collator.getInstance().compare(a.value, b.value) }.forEach { (key, name) ->
                            ChoiceChip("$name · ${numberText(genres.getValue(key))}", key == only) { genre = key.takeIf { it != only } }
                        }
                    }
                }
            }
            if (open.animes.isEmpty()) item { Hint(stringResource(R.string.lists_empty)) } else item("search") {
                val label = stringResource(R.string.lists_search)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CompactField(query, { query = it }, Modifier.weight(1f).semantics { contentDescription = label }, label, action = ImeAction.Search, icon = R.drawable.ic_search) { focus.clearFocus() }
                    if (query.isNotEmpty()) RowButton(R.drawable.ic_close, stringResource(R.string.action_clear), true, 48.dp) { query = "" }
                }
            }
            if (shown.isEmpty() && open.animes.isNotEmpty()) item { Hint(stringResource(R.string.lists_no_match)) }
            val openAnime = { anime: ListAnime ->
                // Sinon le clavier reste par-dessus la fiche
                focus.clearFocus()
                onOpen(anime.id)
            }
            val pin = if (open.status != ListStatus.PLANNING) null else { anime: ListAnime -> onView { now -> now.copy(pinned = if (anime.id in now.pinned) now.pinned - anime.id else now.pinned + anime.id) } }
            if (format == ListFormat.ROWS && first.isNotEmpty()) item("first") {
                Panel {
                    Text(stringResource(R.string.lists_first), style = MaterialTheme.typography.labelLarge, color = Palette.Butter, modifier = Modifier.semantics { heading() })
                    first.forEach { anime -> ListedRow(anime, sort, true, pin) { openAnime(anime) } }
                }
            }
            if (format == ListFormat.ROWS) items(shown.drop(first.size), key = { it.id }) { anime -> ListedRow(anime, sort, false, pin) { openAnime(anime) } }
            else items(shown.chunked(columns), key = { it.first().id }) { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(if (format == ListFormat.COVERS) 8.dp else 4.dp)) {
                    line.forEach { anime -> ListedCover(anime, format == ListFormat.COVERS, Modifier.weight(1f)) { openAnime(anime) } }
                    // La dernière rangée garde la taille des autres
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val ListFormat.label
    get() = when (this) {
        ListFormat.ROWS -> R.string.lists_rows
        ListFormat.COVERS -> R.string.lists_covers
        ListFormat.MOSAIC -> R.string.lists_mosaic
    }

private val ListFormat.icon
    get() = when (this) {
        ListFormat.ROWS -> R.drawable.ic_list
        ListFormat.COVERS -> R.drawable.ic_covers
        ListFormat.MOSAIC -> R.drawable.ic_mosaic
    }

@Composable
private fun FormatMenu(format: ListFormat, onFormat: (ListFormat) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    RowButton(format.icon, stringResource(R.string.lists_format), true, 48.dp) { open = true }
    Menu(open, { open = false }) {
        ListFormat.entries.forEach { choice ->
            MenuItem(stringResource(choice.label), leading = { SmallIcon(choice.icon, null, 20.dp) }, trailing = { if (choice == format) SmallIcon(R.drawable.ic_check, null, 16.dp, MaterialTheme.colorScheme.secondary) }) {
                open = false
                onFormat(choice)
            }
        }
    }
}

/** L'affiche seule ; `score` : avec la note de la personne. Le titre reste dit à voix haute, et écrit s'il n'y a pas d'affiche. */
@Composable
private fun ListedCover(anime: ListAnime, score: Boolean, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.aspectRatio(5f / 7).perch(anime.id, anime.cover, title = anime.title).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        .clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = anime.title },
) {
    if (anime.cover == null) Text(anime.title, Modifier.padding(4.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall, overflow = TextOverflow.Ellipsis)
    else AsyncImage(anime.cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    if (score && anime.score > 0) Text(
        stringResource(R.string.series_score_value, numberText(anime.score)),
        Modifier.align(Alignment.BottomEnd).padding(4.dp).background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f), CircleShape).padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
    )
}

@Composable
private fun nameOf(list: AnimeList): String = list.name ?: list.status?.let { stringResource(it.label) }.orEmpty()

private val ListSort.label
    get() = when (this) {
        ListSort.SCORE -> R.string.lists_sort_score
        ListSort.ADDED -> R.string.lists_sort_added
        ListSort.SHORTEST -> R.string.lists_sort_shortest
        ListSort.AVERAGE -> R.string.lists_sort_average
        ListSort.TITLE -> R.string.series_sort_title
    }

/** Ce qui range la liste, à droite : la note de la personne, sinon la date d'ajout ou la note d'AniList. */
@Composable
private fun ListAnime.value(sort: ListSort): String? = when (sort) {
    ListSort.ADDED -> if (added > 0) dateFormatter("dMMM").withZone(ZoneId.systemDefault()).let { short ->
        val day = Instant.ofEpochMilli(added).atZone(ZoneId.systemDefault())
        if (day.year == LocalDate.now().year) short.format(day) else dateFormatter("MMMyyyy").format(day)
    } else null
    ListSort.AVERAGE -> average?.let { stringResource(R.string.percent, it) }
    else -> if (score > 0) stringResource(R.string.series_score_value, numberText(score)) else null
}

/** `onPin` : garde l'anime en haut de la liste, ou le rend à sa place. */
@Composable
private fun ListedRow(anime: ListAnime, sort: ListSort, pinned: Boolean, onPin: ((ListAnime) -> Unit)?, onClick: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Row(Modifier.weight(1f).clickable(role = Role.Button, onClick = onClick), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        // Décorative : le titre est écrit à côté
        SmallCover(anime.cover, anime = anime.id, title = anime.title)
        Column(Modifier.weight(1f)) {
            Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // Pas commencé : de quoi choisir, un film ou combien d'épisodes, et la durée
            val facts = if (anime.progress > 0) progressText(anime.progress, anime.episodes) else listOfNotNull(
                if (anime.format == "MOVIE" && anime.episodes == 1) stringResource(R.string.format_movie) else anime.episodes?.let { stringResource(R.string.review_episodes, it) },
                anime.length?.let { stringResource(R.string.series_about, timeText(it)) },
            ).joinToString(" · ")
            if (facts.isNotEmpty()) Text(facts, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        anime.value(sort)?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (onPin != null) RowButton(
        if (pinned) R.drawable.ic_pin_filled else R.drawable.ic_pin,
        stringResource(if (pinned) R.string.lists_unpin else R.string.lists_pin, anime.title), true, 48.dp, if (pinned) Palette.Butter else MaterialTheme.colorScheme.onSurfaceVariant,
    ) { onPin(anime) }
}
