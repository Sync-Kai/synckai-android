package app.synckai.android.service

import androidx.test.core.app.ApplicationProvider
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.KeptAnswers
import app.synckai.android.data.apiJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

private const val DAY_MS = 24 * 3_600_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class KeptPagesTest {
    @get:Rule val folder = TemporaryFolder()
    private val kept by lazy { KeptAnswers(folder.root) }
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val journal = Journal(ApplicationProvider.getApplicationContext()) { false }
    private var wroteAt = 0L
    private var online = true
    private val asked = mutableListOf<Any>()

    private fun json(text: String): JsonObject = apiJson.parseToJsonElement(text).jsonObject

    private fun pages() = AnimePageReader(scope, kept, journal, { wroteAt }, { null }) { id ->
        asked += id
        if (online) json("""{"Media":{"id":$id,"title":{"userPreferred":"Série $id"}}}""") else null
    }

    private fun AnimePageReader.read(id: Int): AnimePageState = runBlocking {
        open(id)
        withTimeout(5_000) { state.first { it?.id == id && (it.page != null || it.failed) }!! }
    }

    /** Revenir sur une fiche ne la redemande pas, sauf si la liste a changé entre-temps. */
    @Test fun goingBackAsksNothing() {
        val reader = pages()
        reader.read(1)
        reader.read(2)
        assertEquals("Série 1", reader.read(1).page?.title)
        assertEquals(listOf<Any>(1, 2), asked)
        wroteAt = System.currentTimeMillis() + 1
        reader.read(1)
        assertEquals(listOf<Any>(1, 2, 1), asked)
    }

    /** Relue, elle redevient modifiable. */
    @Test fun aKeptPageIsReadAgain() = runBlocking {
        pages().read(1)
        withTimeout(5_000) { while (kept.read("page-1", JsonObject.serializer()) == null) kotlinx.coroutines.delay(10) }
        val restarted = pages()
        restarted.open(1)
        withTimeout(5_000) { restarted.state.first { it?.page != null && !it.kept } }
        assertEquals(listOf<Any>(1, 1), asked)
    }

    /** Après un redémarrage sans réseau, une fiche déjà ouverte s'affiche encore ; les autres échouent. */
    @Test fun alreadyOpenedPagesShowOffline() = runBlocking {
        pages().read(1)
        withTimeout(5_000) { while (kept.read("page-1", JsonObject.serializer()) == null) kotlinx.coroutines.delay(10) }
        online = false
        val restarted = pages()
        assertEquals("gardée : son entrée ne se modifie pas", "Série 1" to true, restarted.read(1).let { it.page?.title to it.kept })
        assertEquals(true, restarted.read(2).failed)
        // Autre compte : plus rien
        restarted.clear()
        withTimeout(5_000) { while (kept.read("page-1", JsonObject.serializer()) != null) kotlinx.coroutines.delay(10) }
        assertEquals(true, pages().read(1).failed)
    }

    @Test fun nothingIsKeptForLong() = runBlocking {
        repeat(32) {
            kept.write("page-$it", JsonObject.serializer(), json("""{"id":$it}"""))
            File(folder.root, "page-$it").setLastModified(System.currentTimeMillis() - (32 - it) * 60_000L)
        }
        kept.write("page-last", JsonObject.serializer(), json("{}"))
        assertEquals(30, folder.root.list()!!.size)
        assertNull("la plus ancienne", kept.read("page-0", JsonObject.serializer()))
        File(folder.root, "page-31").setLastModified(System.currentTimeMillis() - 4 * DAY_MS)
        assertNull("vieille de quatre jours", kept.read("page-31", JsonObject.serializer()))
        File(folder.root, "page-30").writeText("{")
        assertNull("illisible", kept.read("page-30", JsonObject.serializer()))
    }

    private fun schedule() = ReleaseSchedule(scope, kept, journal) { ids, from, _, _ ->
        asked += from
        if (online) ApiReply.Data(json("""{"Page":{"pageInfo":{"hasNextPage":false},"airingSchedules":[{"id":9,"mediaId":${ids.first()},"episode":3,"airingAt":1000}]}}""")) else ApiReply.Failed
    }

    private fun ReleaseSchedule.read(ids: Set<Int>, force: Boolean = false): ReleaseWeek = runBlocking {
        refresh(ids, 0, 7 * DAY_MS, force)
        withTimeout(5_000) { weeks.first { it[0]?.loading == false }.getValue(0) }
    }

    /** L'agenda rouvert dans le quart d'heure ne redemande rien, même après un redémarrage ; tirer la page relit. */
    @Test fun theWeekIsKept() = runBlocking {
        assertEquals(3, schedule().read(setOf(1)).releases?.single()?.episode)
        withTimeout(5_000) { while (kept.read("week-0", ReleaseWeek.serializer()) == null) kotlinx.coroutines.delay(10) }
        online = false
        val restarted = schedule()
        assertEquals(1, restarted.read(setOf(1)).releases?.size)
        assertEquals(listOf<Any>(0L), asked)
        val forced = restarted.read(setOf(1), force = true)
        assertEquals("reste affiché sans réseau", 1 to true, forced.releases?.size to forced.failed)
        assertEquals(listOf<Any>(0L, 0L), asked)
        // Une série de plus : la semaine gardée ne la connaît pas
        assertNull(schedule().read(setOf(1, 2)).releases)
    }
}
