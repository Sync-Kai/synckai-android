package app.synckai.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.data.FoundAnime
import app.synckai.android.R
import app.synckai.android.service.SearchState

class SearchActions(val onBack: () -> Unit = {}, val onType: (String) -> Unit = {}, val onSearch: () -> Unit = {}, val onOpen: (String) -> Unit = {})

/** Recherche d'un anime ; chaque résultat ouvre sa fiche. */
@Composable
fun SearchScreen(state: SearchState, actions: SearchActions) {
    val field = remember { FocusRequester() }
    // Le clavier s'ouvre à l'arrivée, pas au retour sur des résultats
    LaunchedEffect(Unit) { if (state.query.isEmpty()) field.requestFocus() }
    val list = rememberLazyListState()
    val focus = LocalFocusManager.current
    // Le clavier couvre la liste : il se ferme dès qu'on la fait défiler
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) focus.clearFocus() }
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime)),
        contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { BackLine(stringResource(R.string.nav_watching), stringResource(R.string.entry_search), actions.onBack) }
        item {
            val label = stringResource(R.string.search_anime)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CompactField(state.query, actions.onType, Modifier.weight(1f).focusRequester(field).semantics { contentDescription = label }, label, action = ImeAction.Search, icon = R.drawable.ic_search) {
                    focus.clearFocus()
                    actions.onSearch()
                }
                if (state.query.isNotEmpty()) RowButton(R.drawable.ic_close, stringResource(R.string.action_clear), true, 48.dp) {
                    actions.onType("")
                    field.requestFocus()
                }
            }
        }
        val results = state.results
        when {
            state.failed -> item { StateCard(stringResource(R.string.entry_search_failed), actions.onSearch) }
            !results.isNullOrEmpty() -> item { RowCard(results, FoundAnime::id) { FoundRow(it) { actions.onOpen(aniListPage(it.id)) } } }
            state.searching -> item { Hint(stringResource(R.string.entry_searching)) }
            results != null -> item { Hint(stringResource(R.string.entry_search_empty)) }
            else -> item { Hint(stringResource(R.string.entry_search_hint)) }
        }
    }
}

@Composable
private fun FoundRow(anime: FoundAnime, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).highlighted(anime.id).padding(vertical = 8.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    SmallCover(anime.cover)
    Column(Modifier.weight(1f)) {
        val small = MaterialTheme.typography.bodySmall
        Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        anime.english?.let { Text(it, style = small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        val episodes = anime.episodes?.takeIf { it > 1 }?.let { pluralStringResource(R.plurals.entry_episodes, it, it) }
        Text(listOfNotNull(anime.format?.let { formatText(it) }, anime.year?.toString(), episodes, anime.score?.let { "★ ${numberText(it / 10.0)}" }).joinToString(" · "), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    anime.listed?.let { Pill(stringResource(it.label), Modifier.padding(end = 12.dp)) }
}
