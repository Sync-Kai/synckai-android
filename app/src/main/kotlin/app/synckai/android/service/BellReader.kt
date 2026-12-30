package app.synckai.android.service

import androidx.datastore.core.DataStore
import app.synckai.android.core.list.BellItem
import app.synckai.android.core.list.BellPage
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.parseNotifications
import app.synckai.android.data.parseUnread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Le nombre n'est relu qu'après ce délai, quand l'application est à l'écran. */
private const val COUNT_MS = 5 * 60_000L
private const val MAX_KEPT = 50

/** Notifications d'un service. `null` : échec. */
interface BellSource {
    suspend fun unread(): Int?

    /** La première page les marque comme lues. */
    suspend fun read(page: Int): BellPage?
}

class AniListBell(private val account: AniListAccount, private val api: AniListList, private val me: suspend () -> Int?) : BellSource {
    override suspend fun unread(): Int? = account.readSigned(api::unread)?.let(::parseUnread)
    override suspend fun read(page: Int): BellPage? {
        val me = me()
        return account.readSigned { api.notifications(it, page, open = page == 1) }?.let { parseNotifications(it, me) }
    }
}

/** Épisodes sortis et suites annoncées, notés par SyncKai. `unread` : pas encore ouverts. */
@Serializable
data class KeptBell(val items: List<BellItem> = emptyList(), val unread: Int = 0)

/** MyAnimeList ne donne pas ses notifications : ce que SyncKai a annoncé lui-même en tient lieu. */
class OwnBell(private val store: DataStore<KeptBell>) : BellSource {
    override suspend fun unread(): Int = store.data.first().unread
    override suspend fun read(page: Int): BellPage = BellPage(store.updateData { it.copy(unread = 0) }.items)

    suspend fun add(new: List<BellItem>) {
        store.updateData { kept ->
            val fresh = new.filter { item -> kept.items.none { it.kind == item.kind && it.id == item.id } }
            KeptBell((fresh.sortedByDescending { it.at } + kept.items).take(MAX_KEPT), (kept.unread + fresh.size).coerceAtMost(MAX_KEPT))
        }
    }

    suspend fun clear() {
        store.updateData { KeptBell() }
    }
}

/** `fresh` : les premières, pas encore lues à l'ouverture. `items` : `null` pendant la première lecture. `next` : page suivante, `null` à la fin. */
data class BellState(val unread: Int = 0, val open: Boolean = false, val fresh: Int = 0, val items: List<BellItem>? = null, val next: Int? = null, val loading: Boolean = false, val failed: Boolean = false)

/** La cloche, en haut de chaque section. `source` : `null` tant que rien n'est connecté. */
class BellReader(private val scope: CoroutineScope, private val clock: () -> Long = System::currentTimeMillis, private val source: () -> BellSource?) {
    private val shown = MutableStateFlow(BellState())
    private var countedAt = 0L
    private var counting: Job? = null
    private var reading: Job? = null
    val state = shown.asStateFlow()

    fun refresh() {
        val from = source() ?: return
        if (counting?.isActive == true || shown.value.open || clock() - countedAt in 0 until COUNT_MS) return
        counting = scope.launch {
            val count = from.unread() ?: return@launch
            countedAt = clock()
            shown.update { if (it.open) it else it.copy(unread = count) }
        }
    }

    fun open() {
        shown.update { BellState(it.unread, open = true, fresh = it.unread) }
        read(1)
    }

    fun more() {
        val now = shown.value
        if (!now.loading) read(now.next ?: 1)
    }

    fun close() {
        // Fermée avant la réponse, qui remet le nombre à zéro chez AniList : à recompter
        if (reading?.isActive == true) countedAt = 0
        reading?.cancel()
        shown.update { BellState(it.unread) }
    }

    /** Autre compte. */
    fun clear() {
        reading?.cancel()
        counting?.cancel()
        countedAt = 0
        shown.value = BellState()
    }

    private fun read(page: Int) {
        val from = source() ?: return
        reading?.cancel()
        shown.update { it.copy(loading = true, failed = false) }
        reading = scope.launch {
            val found = from.read(page)
            shown.update { now ->
                if (found == null) now.copy(loading = false, failed = true)
                else now.copy(unread = 0, items = (now.items.orEmpty() + found.items).distinctBy { it.kind to it.id }, next = (page + 1).takeIf { found.more }, loading = false)
            }
        }
    }
}
