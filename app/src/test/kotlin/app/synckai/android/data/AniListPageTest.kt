package app.synckai.android.data

import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AniListPageTest {
    private fun page(media: String) = parseAnimePage(apiJson.parseToJsonElement("""{"Media":$media}""").jsonObject)

    @Test fun wholePage() {
        val page = page(
            """{"id":154587,"idMal":52991,"title":{"userPreferred":"Sousou no Frieren","english":"Frieren: Beyond Journey’s End"},"coverImage":{"extraLarge":"https://x/c.jpg","color":"#d6bb1a"},
            "bannerImage":"http://x/b.jpg","format":"TV","season":"FALL","seasonYear":2023,"startDate":{"year":2023},"episodes":28,"duration":24,"averageScore":91,"genres":["Drama"],"status":"RELEASING",
            "description":"An elf.<br>~!Spoiler!~","nextAiringEpisode":{"episode":6,"airingAt":1798340000},"studios":{"nodes":[{"name":"MADHOUSE"}]},
            "externalLinks":[{"url":"https://www.crunchyroll.com/series/x"},{"url":"https://twitter.com/x"}],"mediaListEntry":{"status":"CURRENT","progress":5,"repeat":0}}""",
        )!!
        assertEquals("Frieren: Beyond Journey’s End", page.english)
        assertEquals("https://x/c.jpg", page.cover)
        assertNull("http seulement", page.banner)
        assertEquals(AnimeSeason.FALL to 2023, page.season to page.year)
        assertEquals("An elf.", page.synopsis)
        assertEquals("MADHOUSE", page.studio)
        assertEquals(AiringStatus.RELEASING, page.airing)
        assertEquals(NextEpisode(6, 1_798_340_000_000), page.next)
        assertEquals(listOf(Platform.CRUNCHYROLL), page.links.map { it.platform })
        assertEquals(ListEntry(ListStatus.CURRENT, 5), page.listed)
    }

    @Test fun almostEmptyPage() {
        val page = page("""{"id":3,"title":{"userPreferred":"Film","english":"FILM"},"startDate":{"year":2027},"season":"FALL","status":null,"mediaListEntry":null}""")!!
        assertNull("le même titre", page.english)
        assertEquals(null to 2027, page.season to page.year)
        assertNull(page.listed)
        assertNull(page("null"))
    }
}
