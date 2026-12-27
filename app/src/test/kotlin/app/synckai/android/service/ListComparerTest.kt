package app.synckai.android.service

import app.synckai.android.core.list.ListSide
import kotlinx.coroutines.CompletableDeferred
import app.synckai.android.core.list.Comparison
import app.synckai.android.core.list.Difference
import app.synckai.android.core.list.ListDiff
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.Account
import app.synckai.android.data.CopyResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListComparerTest {
    private fun diff(id: Int, progress: Int = 2, onAniList: Boolean = true) = ListDiff(id, "Série $id", null, ListEntry(ListStatus.CURRENT, 3).takeIf { onAniList }, ListEntry(ListStatus.CURRENT, progress), setOf(if (onAniList) Difference.PROGRESS else Difference.ONLY_MAL))
    private val accounts = MutableStateFlow<List<Account?>>(listOf(Account(), Account()))
    private var lists: Comparison? = null
    private val results = mutableMapOf<Int, CopyResult>()
    private val written = mutableListOf<Int>()
    private val sources = mutableSetOf<ListSide>()
    private val service = object : ListsToCompare {
        override suspend fun compare() = lists
        override suspend fun copy(diff: ListDiff, source: ListSide) = (results[diff.malId] ?: CopyResult.DONE).also {
            written += diff.malId
            sources += source
        }
    }

    private var between: suspend () -> Unit = {}
    private val comparer = ListComparer(CoroutineScope(Dispatchers.Unconfined), accounts, service) { between() }

    private fun compared(vararg items: ListDiff) = Comparison(items.toList(), 10, 0)

    @Test fun writesOnlyWhatWasShown() {
        lists = compared(diff(1), diff(2), diff(3), diff(4, onAniList = false))
        comparer.analyze()
        val shown = comparer.state.value.comparison!!.items
        assertTrue("l'analyse n'écrit rien", written.isEmpty())
        // La série 2 a avancé entre-temps
        lists = compared(diff(1), diff(2, progress = 1), diff(3), diff(4, onAniList = false))
        results[3] = CopyResult.CHANGED
        comparer.align(shown, ListSide.ANILIST)
        assertEquals("ni la 2, ni celle absente d'AniList", listOf(1, 3), written)
        assertEquals(Aligned(1, 2, 0, stopped = false), comparer.state.value.aligned)
        assertEquals(listOf(2, 3, 4), comparer.state.value.comparison!!.items.map { it.malId })
    }

    @Test fun theOtherWay() {
        val items = listOf(diff(1), diff(2, onAniList = false))
        lists = compared(*items.toTypedArray())
        comparer.align(items, ListSide.MAL)
        assertEquals("celle absente d'AniList aussi", listOf(1, 2), written)
        assertEquals(setOf(ListSide.MAL), sources)
    }

    @Test fun stops() {
        val items = (1..5).map { diff(it) }
        lists = compared(*items.toTypedArray())
        between = { comparer.stop() }
        comparer.align(items, ListSide.ANILIST)
        assertEquals("celle en cours se termine", listOf(1), written)
        assertTrue(comparer.state.value.aligned!!.stopped)
        written.clear()
        between = {}
        items.forEach { results[it.malId] = CopyResult.FAILED }
        comparer.align(items, ListSide.ANILIST)
        assertEquals("trois échecs de suite suffisent", listOf(1, 2, 3), written)
    }

    @Test fun nothingIsWrittenWithoutReadingAgain() {
        comparer.align(listOf(diff(1)), ListSide.ANILIST)
        assertTrue(comparer.state.value.failed && written.isEmpty())
    }

    @Test fun anotherAccountStartsAgain() {
        lists = compared(diff(1), diff(2))
        comparer.analyze()
        val pause = CompletableDeferred<Unit>()
        between = { pause.await() }
        comparer.align(listOf(diff(1), diff(2)), ListSide.ANILIST)
        accounts.value = listOf(Account(token = "x", since = 5), Account())
        pause.complete(Unit)
        assertNull(comparer.state.value.comparison)
        assertEquals("l'alignement s'arrête avec l'ancien compte", listOf(1), written)
    }
}
