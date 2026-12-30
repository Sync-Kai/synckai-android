package app.synckai.android.ui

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
fun ListsTabs(shown: Tracker, both: Boolean, onService: (Tracker) -> Unit, bubble: Bubble = remember { Bubble(1) }, onSelect: (Boolean) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    WatchingTabs(true, bubble, onSelect)
    if (both) Segmented(Tracker.entries.map { it.label }, shown.ordinal) { onService(Tracker.entries[it]) }
}

/** Les listes de la personne : les siennes d'abord, qui n'existent que sur AniList, puis une par statut. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListsScreen(state: ListsState, onOpen: (Int) -> Unit, tabs: @Composable () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val lists = state.lists.orEmpty()
    // « En cours » tant que rien n'est choisi. Une liste a pu être supprimée ou vidée depuis
    val open = lists.find { it.key == chosen } ?: lists.find { it.status == ListStatus.CURRENT } ?: lists.firstOrNull()
    val shown = remember(open, query) { open?.animes.orEmpty().matching(query) }
    val scroll = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val scrolled by remember { derivedStateOf { scroll.firstVisibleItemIndex > 0 } }
    LazyColumn(
        state = scroll,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.nav_watching)) }
        item { tabs() }
        if (state.failed) item { Hint(stringResource(R.string.series_failed)) }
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
            items(shown, key = { it.id }) { anime ->
                ListedRow(anime) {
                    // Sinon le clavier reste par-dessus la fiche
                    focus.clearFocus()
                    onOpen(anime.id)
                }
            }
        }
    }
}

@Composable
private fun nameOf(list: AnimeList): String = list.name ?: list.status?.let { stringResource(it.label) }.orEmpty()

@Composable
private fun ListedRow(anime: ListAnime, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    // Décorative : le titre est écrit à côté
    SmallCover(anime.cover, anime = anime.id, title = anime.title)
    Column(Modifier.weight(1f)) {
        Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (anime.progress > 0) Text(progressText(anime.progress, anime.episodes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (anime.score > 0) Text(stringResource(R.string.series_score_value, numberText(anime.score)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
