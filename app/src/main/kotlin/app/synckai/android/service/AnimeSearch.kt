package app.synckai.android.service

import app.synckai.android.core.list.SearchFilters
import app.synckai.android.data.FoundAnime
import app.synckai.android.data.FoundPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** AniList accepte peu de requêtes par minute : la recherche attend une pause dans la frappe. */
internal const val TYPING_MS = 400L
private const val MIN_LETTERS = 2

/** `offered` : les tags de la fiche d'où l'on vient. `results` : `null` tant que rien n'est cherché ou pendant la première lecture. `next` : page suivante, `null` à la fin. */
data class SearchState(val query: String = "", val filters: SearchFilters = SearchFilters(), val results: List<FoundAnime>? = null, val next: Int? = null, val searching: Boolean = false, val failed: Boolean = false, val offered: List<String> = emptyList())

/** Recherche d'un anime sur AniList, par son titre, par des filtres ou les deux. La demande n'est ni gardée ni notée. `find` : `null` en cas d'échec. */
class AnimeSearch(private val scope: CoroutineScope, private val find: suspend (words: String, filters: SearchFilters, page: Int) -> FoundPage?) {
    private val shown = MutableStateFlow(SearchState())
    private var job: Job? = null

    /** Ce qui était cherché avant chaque tag ouvert depuis une fiche. */
    private val before = ArrayDeque<SearchState>()
    val state = shown.asStateFlow()

    fun type(text: String) {
        val same = text.trim() == shown.value.query.trim()
        shown.update { it.copy(query = text) }
        if (!same) search(TYPING_MS)
    }

    fun filter(filters: SearchFilters) {
        if (filters == shown.value.filters) return
        shown.update { it.copy(filters = filters) }
        // Plusieurs genres se cochent à la suite
        search(TYPING_MS)
    }

    /** Les animes qui ont ce tag, à la place de la recherche en cours, que `goBack` remet. */
    fun openTag(tag: String, offered: List<String>) {
        before += shown.value.copy(searching = false)
        shown.value = SearchState(filters = SearchFilters(tags = setOf(tag)), offered = offered)
        search(0)
    }

    fun goBack() {
        job?.cancel()
        shown.value = before.removeLastOrNull() ?: SearchState()
        if (shown.value.results == null) search(0)
    }

    /** La personne est partie ailleurs : plus de retour. */
    fun forget() = before.clear()

    fun clear() {
        job?.cancel()
        before.clear()
        shown.value = SearchState()
    }

    /** Touche « Chercher » du clavier, ou « Réessayer ». */
    fun now() = search(0)

    fun more() {
        val now = shown.value
        val page = now.next ?: return
        if (now.searching) return
        shown.update { it.copy(searching = true, failed = false) }
        job = scope.launch {
            val found = find(now.query.trim(), now.filters, page)
            shown.update {
                if (found == null) it.copy(searching = false, failed = true)
                else it.copy(results = (it.results.orEmpty() + found.items).distinctBy(FoundAnime::id), next = (page + 1).takeIf { found.more }, searching = false)
            }
        }
    }

    private fun search(wait: Long) {
        job?.cancel()
        val (query, filters) = shown.value
        val words = query.trim()
        // Une seule lettre ne cherche rien, sauf si elle vient d'être effacée devant des filtres
        if (words.length < MIN_LETTERS && (words.isNotEmpty() || filters == SearchFilters())) {
            shown.update { SearchState(it.query, it.filters, offered = it.offered) }
            return
        }
        // Les résultats d'avant restent visibles pendant la recherche
        shown.update { it.copy(searching = true, failed = false) }
        job = scope.launch {
            delay(wait)
            val found = find(words, filters, 1)
            shown.update { it.copy(results = found?.items, next = 2.takeIf { found?.more == true }, searching = false, failed = found == null) }
        }
    }
}
