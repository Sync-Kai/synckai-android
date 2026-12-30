package app.synckai.android.service

import app.synckai.android.core.list.amended
import app.synckai.android.core.list.ListAnime
import app.synckai.android.core.list.AnimeList
import app.synckai.android.data.Account
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FRESH_MS = 90_000L

/** `lists` : `null` tant que rien n'a été lu avec ce compte. */
data class ListsState(val lists: List<AnimeList>? = null, val loading: Boolean = false, val failed: Boolean = false)

/** « Mes listes » : toutes les listes de la personne sur un service, gardées en mémoire seulement. */
class ListsReader(private val scope: CoroutineScope, private val account: StateFlow<Account?>, private val load: suspend (Account) -> List<AnimeList>?) {
    private val shown = MutableStateFlow(ListsState())
    private var readAt = 0L
    val state: StateFlow<ListsState> = shown.asStateFlow()

    init {
        // Rien d'une autre connexion ne reste
        scope.launch { account.distinctUntilChangedBy { it?.since to it?.connected }.collect { shown.value = ListsState() } }
    }

    fun refresh(force: Boolean = false) {
        val session = account.value?.takeIf { it.connected } ?: return
        val now = shown.value
        if (now.loading || (!force && now.lists != null && System.currentTimeMillis() - readAt in 0 until FRESH_MS)) return
        shown.update { it.copy(loading = true, failed = false) }
        scope.launch {
            val lists = load(session)
            // Le compte a changé pendant la lecture : la réponse n'est plus la sienne
            if (account.value?.connected != true || account.value?.since != session.since) return@launch
            if (lists != null) readAt = System.currentTimeMillis()
            shown.update { ListsState(lists ?: it.lists, failed = lists == null) }
        }
    }

    /** Ce que la personne vient de changer elle-même, sans tout relire. */
    fun amend(id: Int, change: (ListAnime) -> ListAnime) = shown.update { it.copy(lists = it.lists?.amended(id, change)) }

    /** Une entrée vient de changer : relue à la prochaine ouverture. */
    fun expire() {
        readAt = 0
    }
}
