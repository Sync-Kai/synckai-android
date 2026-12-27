package app.synckai.android.service

import app.synckai.android.data.FoundAnime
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

/** `results` : `null` tant que rien n'est cherché ou pendant la première lecture. */
data class SearchState(val query: String = "", val results: List<FoundAnime>? = null, val searching: Boolean = false, val failed: Boolean = false)

/** Recherche d'un anime sur AniList. La demande n'est ni gardée ni notée. `find` : `null` en cas d'échec. */
class AnimeSearch(private val scope: CoroutineScope, private val find: suspend (String) -> List<FoundAnime>?) {
    private val shown = MutableStateFlow(SearchState())
    private var job: Job? = null
    val state = shown.asStateFlow()

    fun type(text: String) {
        val same = text.trim() == shown.value.query.trim()
        shown.update { it.copy(query = text) }
        if (!same) search(TYPING_MS)
    }

    /** Touche « Chercher » du clavier, ou « Réessayer ». */
    fun now() = search(0)

    private fun search(wait: Long) {
        job?.cancel()
        val words = shown.value.query.trim()
        if (words.length < MIN_LETTERS) {
            shown.update { SearchState(it.query) }
            return
        }
        // Les résultats d'avant restent visibles pendant la recherche
        shown.update { it.copy(searching = true, failed = false) }
        job = scope.launch {
            delay(wait)
            val found = find(words)
            shown.update { it.copy(results = found, searching = false, failed = found == null) }
        }
    }
}
