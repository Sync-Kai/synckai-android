package app.synckai.android.service

import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedPage
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.data.apiJson
import app.synckai.android.data.parseFeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class FeedReaderTest {
    private var now = 1_000_000L
    private val asked = mutableListOf<Pair<Boolean, Long?>>()
    private var answer: FeedPage? = null
    private val reader = FeedReader(CoroutineScope(Dispatchers.Unconfined), { now }) { global, before -> asked += global to before; answer }
    private fun item(id: Int) = FeedItem(id, id * 1000L, PersonLink(PersonKind.MEMBER, 1, "A"), FeedAction.WATCHED, "1", 1, "T", null)

    @Test fun readsOnlyWhenAsked() {
        answer = FeedPage(listOf(item(9), item(8)), 8_000)
        reader.open(false)
        reader.open(false)
        assertEquals("encore frais", 1, asked.size)
        reader.open(true)
        assertEquals(listOf(false to null, true to null), asked)
        now += 3 * 60_000
        reader.open(true)
        assertEquals(3, asked.size)
    }

    @Test fun older() {
        answer = FeedPage(listOf(item(9), item(8)), 8_000)
        reader.open(false)
        answer = null
        reader.more()
        assertTrue(reader.state.value.failed && reader.state.value.items!!.size == 2)
        answer = FeedPage(listOf(item(8), item(7)), 8_000)
        reader.more()
        assertEquals(listOf(9, 8, 7), reader.state.value.items!!.map { it.id })
        assertNull("rien de plus ancien", reader.state.value.before)
        reader.clear()
        assertEquals(FeedState(), reader.state.value)
    }

    @Test fun parsed() {
        val data = apiJson.parseToJsonElement("""{"Page":{"pageInfo":{"hasNextPage":true},"activities":[{},
            {"id":1,"createdAt":50,"status":"watched episode","progress":"5 - 7","user":{"id":4,"name":"Ami","avatar":{"medium":"https://x/a.png"}},"media":{"id":2,"title":{"userPreferred":"T"},"coverImage":{"medium":"https://x/2.jpg"}}},
            {"id":2,"createdAt":40,"status":"completed","progress":null,"user":{"id":4,"name":"Ami"},"media":{"id":3,"isAdult":true}}]},
            "mine":{"activities":[{"id":3,"createdAt":60,"status":"plans to watch","user":{"id":5,"name":"Moi"},"media":{"id":2,"title":{"userPreferred":"T"}}}]}}""").jsonObject
        val (friends, mine) = parseFeed(data, 5)!!
        assertEquals(listOf(FeedItem(1, 50_000, PersonLink(PersonKind.MEMBER, 4, "Ami", "https://x/a.png"), FeedAction.WATCHED, "5 - 7", 2, "T", "https://x/2.jpg")), friends.items)
        assertEquals("page incomplète, mais une suite existe", 40_000L to true, friends.oldest to friends.full)
        assertFalse(mine.full)
        assertTrue(mine.items.single().mine)
    }
}
