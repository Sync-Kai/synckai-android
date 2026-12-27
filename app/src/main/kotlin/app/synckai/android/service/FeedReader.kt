package app.synckai.android.service

import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Le fil global change à chaque seconde : il n'est relu qu'à la demande, ou après ce délai. */
private const val FRESH_MS = 2 * 60_000L

/** `items` : `null` pendant la première lecture. `before` : la suite commence là, `null` à la fin. */
data class FeedState(val global: Boolean = false, val items: List<FeedItem>? = null, val before: Long? = null, val loading: Boolean = false, val failed: Boolean = false)

/** Fil d'activité d'AniList, jamais gardé sur le téléphone. `read` : `null` en cas d'échec. */
class FeedReader(private val scope: CoroutineScope, private val clock: () -> Long = System::currentTimeMillis, private val read: suspend (global: Boolean, before: Long?) -> FeedPage?) {
    private val shown = MutableStateFlow(FeedState())
    private var readAt = 0L
    private var reading: Job? = null
    val state = shown.asStateFlow()

    fun open(global: Boolean, force: Boolean = false) {
        val now = shown.value
        val same = now.global == global
        if (same && !force && (now.loading || (now.items != null && clock() - readAt < FRESH_MS))) return
        load(FeedState(global, now.items.takeIf { same }, now.before.takeIf { same }, loading = true), null)
    }

    fun more() {
        val now = shown.value
        if (now.loading || now.before == null) return
        load(now.copy(loading = true, failed = false), now.before)
    }

    /** Compte changé : son fil n'est plus à montrer. */
    fun clear() {
        reading?.cancel()
        shown.value = FeedState()
    }

    private fun load(start: FeedState, before: Long?) {
        reading?.cancel()
        shown.value = start
        reading = scope.launch {
            val page = read(start.global, before)
            if (page != null && before == null) readAt = clock()
            shown.update {
                when {
                    page == null -> it.copy(loading = false, failed = true)
                    before == null -> it.copy(items = page.items, before = page.before, loading = false)
                    // Rien de plus ancien : ne pas redemander sans fin
                    else -> it.copy(items = (it.items.orEmpty() + page.items).distinctBy(FeedItem::id), before = page.before?.takeIf { next -> next < before }, loading = false)
                }
            }
        }
    }
}
