package app.synckai.android.data

import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.Franchise
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.finished
import app.synckai.android.core.list.progress
import app.synckai.android.core.list.releaseOrder
import app.synckai.android.core.list.with
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** `franchises.json` : réponses d'AniList capturées pour l'extension, un tableau de fiches par tour. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AniListFranchiseTest {
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
    private val captures = json(javaClass.getResource("/franchises.json")!!.readText())

    private fun walk(name: String, start: Int): Franchise {
        var franchise = Franchise(start)
        for (round in captures.getValue(name).jsonArray) {
            val pages = parseFranchise(JsonObject(mapOf("Page" to JsonObject(mapOf("media" to round)))))!!
            assertEquals(franchise.pending.toSet(), pages.map { it.entry.id }.toSet())
            franchise = franchise.with(pages)
        }
        assertTrue(franchise.pending.isEmpty())
        return franchise.finished()
    }

    @Test fun attackOnTitan() {
        val franchise = walk("aot", 16498)
        val titles = listOf(
            "Shingeki no Kyojin", "Shingeki no Kyojin Gaiden: Kuinaki Sentaku", "Shingeki no Kyojin Season 2", "Shingeki no Kyojin Season 3", "Shingeki no Kyojin Season 3 Part 2",
            "Shingeki no Kyojin: The Final Season", "Shingeki no Kyojin: The Final Season Part 2", "Shingeki no Kyojin: The Final Season - Kanketsu-hen Zenpen", "Shingeki no Kyojin: The Final Season - Kanketsu-hen Kouhen",
        )
        assertEquals(titles, franchise.releaseOrder().map { it.title })
        assertTrue(franchise.releaseOrder(all = true).size > titles.size)
        // Relié par « OTHER »
        assertFalse(19391 in franchise.extras)
    }

    /** Les films de montage sont hors de la chaîne : après la série vient Zeta. */
    @Test fun gundam() {
        val franchise = walk("gundam", 80)
        assertFalse(franchise.capped)
        listOf(1090, 1091, 1092, 14007).forEach { assertTrue(it !in franchise.main && it in franchise.extras) }
        assertEquals(85, franchise.releaseOrder().progress(mapOf(80 to ListEntry(ListStatus.COMPLETED))).next?.id)
    }

    @Test fun readsAnEntry() {
        val media = """{"id":1,"type":"ANIME","format":null,"status":"NOT_YET_RELEASED","duration":null,"title":{"userPreferred":"Frieren"},"coverImage":{"medium":"http://a.jpg"},"startDate":{"year":2027,"month":null},
            "externalLinks":[{"url":"https://www.netflix.com/title/1"},{"url":"https://evil.example"}],"relations":{"edges":[{"relationType":"ADAPTATION","node":{"id":2,"type":"MANGA"}},{"relationType":"SEQUEL","node":null}]}}"""
        val page = parseFranchise(json("""{"Page":{"media":[$media]}}"""))!!.single()
        assertEquals(emptyList<Any>(), page.related)
        assertNull(page.entry.cover)
        assertEquals(AiringStatus.NOT_YET_RELEASED, page.entry.status)
        assertEquals(listOf(PlatformLink(Platform.NETFLIX, "https://www.netflix.com/title/1")), page.entry.links)
        assertNull(parseFranchise(json("""{"Page":null}""")))
        val entries = """{"Page":{"media":[{"id":1,"mediaListEntry":{"status":"CURRENT","progress":4}},{"id":2,"mediaListEntry":null}]}}"""
        assertEquals(mapOf(1 to ListEntry(ListStatus.CURRENT, 4)), parseListEntries(json(entries)))
    }
}
