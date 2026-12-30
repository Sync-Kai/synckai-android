package app.synckai.android.service

import app.synckai.android.core.list.Friend
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.Topic
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.FRIENDS
import app.synckai.android.data.SUBSCRIBE
import app.synckai.android.data.TOPICS
import app.synckai.android.data.TopicPage
import app.synckai.android.data.apiJson
import app.synckai.android.data.parseFriends
import app.synckai.android.data.parseSubscribed
import app.synckai.android.data.parseTopics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AroundReaderTest {
    private var now = 1_000_000L
    private val asked = mutableListOf<String>()
    private var friends: List<Friend>? = listOf(friend(1, ListStatus.PLANNING), friend(2, ListStatus.COMPLETED))
    private var topics: (Int) -> TopicPage? = { TopicPage(listOf(Topic(it, "Episode ${20 - it} Discussion")), more = true) }
    private val reader = AroundReader(CoroutineScope(Dispatchers.Unconfined), object : AroundSource {
        override suspend fun friends(anime: Int): List<Friend>? = friends.also { asked += "amis $anime" }
        override suspend fun topics(anime: Int, page: Int): TopicPage? = topics(page).also { asked += "sujets $anime/$page" }
    }) { now }

    private fun friend(id: Int, status: ListStatus) = Friend(PersonLink(PersonKind.MEMBER, id, "Membre $id"), status)

    @Test fun readOnceThenKept() {
        reader.open(5)
        reader.open(5)
        assertEquals(listOf("amis 5", "sujets 5/1"), asked)
        assertEquals("dans l'ordre", listOf(2, 1), reader.state.value[5]?.friends?.map { it.member.id })
        assertEquals(listOf(1), reader.state.value[5]?.without(setOf(2))?.friends?.map { it.member.id })
        now += 11 * 60_000
        reader.open(5)
        assertEquals(4, asked.size)
        reader.clear()
        assertTrue(reader.state.value.isEmpty())
    }

    @Test fun aFailureIsAskedAgain() {
        friends = null
        reader.open(5)
        assertNull(reader.state.value[5]?.friends)
        reader.open(5)
        assertEquals(2, asked.count { it == "amis 5" })
    }

    @Test fun looksFurtherForTheLastEpisodeSeen() {
        reader.open(5)
        reader.seek(5, 0)
        assertEquals("rien vu, rien à chercher", 2, asked.size)
        reader.seek(5, 18)
        assertEquals(listOf(1, 2), reader.state.value[5]?.topics?.map { it.id })
        reader.seek(5, 3)
        assertEquals("trois pages au plus", listOf("sujets 5/1", "sujets 5/2", "sujets 5/3"), asked.filter { it.startsWith("sujets") })
    }

    @Test fun parsing() {
        fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
        val friends = parseFriends(json("""{"Page":{"mediaList":[{"status":"CURRENT","progress":6,"score":8.5,"user":{"id":2,"name":"B"}},{"status":"PLANNING","progress":0,"score":0,"user":{"id":3,"name":"C"}},{"status":"CURRENT","progress":1,"score":0,"user":{"id":9,"name":"Moi"}},null]}}"""), 9)
        assertEquals(listOf(Friend(PersonLink(PersonKind.MEMBER, 2, "B"), ListStatus.CURRENT, 6, 8.5), Friend(PersonLink(PersonKind.MEMBER, 3, "C"), ListStatus.PLANNING)), friends)
        val page = parseTopics(json("""{"Page":{"pageInfo":{"hasNextPage":true},"threads":[{"id":4,"title":"Rail 9 - Episode 5 Discussion ","replyCount":49,"repliedAt":12},{"id":5,"title":"Music?","replyCount":0,"repliedAt":null}]}}"""))
        assertEquals(listOf(Topic(4, "Rail 9 - Episode 5 Discussion", 49, 12_000), Topic(5, "Music?")) to true, page?.items to page?.more)
        assertEquals(true, parseSubscribed(json("""{"ToggleThreadSubscription":{"id":4,"isSubscribed":true}}""")))
        listOf(FRIENDS, TOPICS, SUBSCRIBE).forEach { query -> assertEquals(query.count { it == '{' }, query.count { it == '}' }) }
    }
}
