package app.synckai.android.service

import app.synckai.android.core.list.Franchise
import app.synckai.android.core.list.MAX_ROUNDS
import app.synckai.android.core.list.finished
import app.synckai.android.core.list.with
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.FRANCHISE_PER_PAGE
import app.synckai.android.data.Journal
import app.synckai.android.data.parseFranchise
import app.synckai.android.data.parseListEntries
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val FRESH_MS = 24 * 3_600_000L

/** `franchise` : `null` pendant la lecture. `list` : entrées de la personne, `null` si elles n'ont pas pu être lues. */
data class OrderState(val id: Int, val title: String, val franchise: Franchise? = null, val list: Map<Int, ListEntry>? = null, val failed: Boolean = false)

/** « Ordre de visionnage » : relations publiques d'AniList, gardées un jour en mémoire, et la liste de la personne relue à chaque ouverture. */
class FranchiseReader(private val scope: CoroutineScope, private val account: AniListAccount, private val list: AniListList, private val journal: Journal) {
    private class Known(val at: Long, val franchise: Franchise)

    private val known = mutableMapOf<Int, Known>()
    private val shown = MutableStateFlow<OrderState?>(null)
    private var reading: Job? = null

    /** `null` : fermé. */
    val state = shown.asStateFlow()

    fun open(id: Int, title: String) {
        reading?.cancel()
        shown.value = OrderState(id, title)
        reading = scope.launch {
            val franchise = known[id]?.takeIf { System.currentTimeMillis() - it.at in 0 until FRESH_MS }?.franchise ?: read(id)
            val entries = franchise?.let { entries((it.main + it.extras).distinct()) }
            shown.value = OrderState(id, title, franchise, entries, failed = franchise == null)
            journal.log("liste", "Ordre de visionnage · fiche $id : ${franchise?.let { "${it.main.size} + ${it.extras.size}" } ?: "échec"}")
        }
    }

    fun close() {
        reading?.cancel()
        shown.value = null
    }

    private suspend fun read(id: Int): Franchise? {
        var franchise = Franchise(id)
        repeat(MAX_ROUNDS) {
            if (franchise.pending.isEmpty()) return@repeat
            val pages = (list.franchise(franchise.pending) as? ApiReply.Data)?.data?.let(::parseFranchise) ?: return null
            franchise = franchise.with(pages)
        }
        val whole = franchise.copy(capped = franchise.capped || franchise.pending.isNotEmpty()).finished()
        // Fiche qu'AniList ne renvoie plus
        if (id !in whole.entries) return null
        // La même franchise vaut pour toute sa chaîne, sauf quand elle dépend de la fiche de départ
        val ids = if (whole.capped || whole.keepsRecapRoot) listOf(id) else whole.main + id
        val now = Known(System.currentTimeMillis(), whole)
        ids.forEach { known[it] = now }
        return whole
    }

    private suspend fun entries(ids: List<Int>): Map<Int, ListEntry>? {
        val session = account.account.value?.takeIf { it.connected } ?: return null
        val token = account.open(session) ?: return null
        val entries = mutableMapOf<Int, ListEntry>()
        for (part in ids.chunked(FRANCHISE_PER_PAGE)) {
            val reply = list.entries(token, part)
            if (reply == ApiReply.InvalidToken) account.reject(session)
            entries += (reply as? ApiReply.Data)?.data?.let(::parseListEntries) ?: return null
        }
        return entries
    }
}
