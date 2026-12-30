package app.synckai.android.service

import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.BellItem
import app.synckai.android.core.list.BellKind
import app.synckai.android.core.list.BellPage
import app.synckai.android.data.NOTIFICATIONS
import app.synckai.android.data.apiJson
import app.synckai.android.data.parseNotifications
import app.synckai.android.data.parseUnread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BellReaderTest {
    private var now = 10_000_000L
    private var count: Int? = 2
    private var page: BellPage? = BellPage(listOf(item(3), item(2), item(1)), more = true)
    private val asked = mutableListOf<String>()
    private val source = object : BellSource {
        override suspend fun unread(): Int? = count.also { asked += "nombre" }
        override suspend fun read(page: Int): BellPage? {
            asked += "page $page"
            if (slow) awaitCancellation()
            return this@BellReaderTest.page
        }
    }
    private var connected = true
    private var slow = false
    private val reader = BellReader(CoroutineScope(Dispatchers.Unconfined), { now }) { source.takeIf { connected } }

    private fun item(id: Int, at: Long = 0) = BellItem(id, BellKind.EPISODE, at, anime = id, title = "Anime $id", episode = 1)
    private fun json(text: String): JsonObject = apiJson.parseToJsonElement(text).jsonObject

    @Test fun theCountIsReadNowAndThen() {
        reader.refresh()
        reader.refresh()
        assertEquals(2, reader.state.value.unread)
        assertEquals("pas deux fois de suite", listOf("nombre"), asked)
        now += 6 * 60_000
        count = null
        reader.refresh()
        assertEquals("un échec garde le dernier", 2, reader.state.value.unread)
    }

    @Test fun openedOnesAreRead() {
        reader.refresh()
        reader.open()
        val open = reader.state.value
        assertEquals(listOf(3, 2, 1), open.items?.map { it.id })
        assertEquals("les deux premières sont nouvelles, la cloche s'éteint", 2 to 0, open.fresh to open.unread)
        page = BellPage(listOf(item(1), item(0)))
        reader.more()
        assertEquals("sans doublon, et c'est la fin", listOf(3, 2, 1, 0) to null, reader.state.value.let { state -> state.items?.map { it.id } to state.next })
        reader.close()
        assertEquals(BellState(), reader.state.value)
    }

    @Test fun closedTooEarlyItCountsAgain() {
        reader.refresh()
        slow = true
        reader.open()
        reader.close()
        count = 0
        reader.refresh()
        assertEquals(0, reader.state.value.unread)
    }

    @Test fun aFailedReadingKeepsTheCount() {
        reader.refresh()
        page = null
        reader.open()
        assertEquals(true to 2, reader.state.value.let { it.failed to it.unread })
        page = BellPage(listOf(item(1)))
        reader.more()
        assertEquals(1, reader.state.value.items?.size)
    }

    @Test fun nothingWithoutAnAccount() {
        connected = false
        reader.refresh()
        assertTrue(asked.isEmpty())
    }

    @Test fun whatSyncKaiAnnounced() = runBlocking {
        val own = OwnBell(MemoryStore(KeptBell()))
        own.add(listOf(item(1, at = 5), item(2, at = 9)))
        own.add(listOf(item(2, at = 9), item(3, at = 12)))
        assertEquals(3, own.unread())
        assertEquals(listOf(3, 2, 1), own.read(1).items.map { it.id })
        assertEquals("ouvertes", 0, own.unread())
        val stored = KeptBell(listOf(item(1)), 1)
        assertEquals(stored, apiJson.decodeFromString(KeptBell.serializer(), apiJson.encodeToString(KeptBell.serializer(), stored)))
    }

    @Test fun parsed() {
        assertEquals(4, parseUnread(json("""{"Viewer":{"unreadNotificationCount":4}}""")))
        val user = """"user":{"id":4,"name":"Ami","avatar":{"medium":"https://x/a.png"}}"""
        val anime = """"media":{"id":2,"type":"ANIME","siteUrl":"https://anilist.co/anime/2","title":{"userPreferred":"T"},"coverImage":{"medium":"https://x/2.jpg"}}"""
        val notices = listOf(
            """{"id":1,"type":"AIRING","createdAt":50,"episode":7,$anime}""",
            """{"id":2,"type":"RELATED_MEDIA_ADDITION","createdAt":49,"media":{"id":9,"type":"MANGA","siteUrl":"https://anilist.co/manga/9","title":{"userPreferred":"M"}}}""",
            """{"id":3,"type":"ACTIVITY_REPLY","createdAt":48,"activityId":70,$user,"activity":{"id":70,"createdAt":40,"status":"watched episode","progress":"5","user":{"id":5,"name":"Moi"},$anime}}""",
            """{"id":4,"type":"ACTIVITY_LIKE","createdAt":47,"activityId":71,$user,"activity":{}}""",
            """{"id":5,"type":"FOLLOWING","createdAt":46,$user}""",
            """{"id":6,"type":"THREAD_COMMENT_REPLY","createdAt":45,"commentId":8,"thread":{"id":3},$user}""",
            """{"id":7,"type":"MEDIA_DELETION","createdAt":44,"deletedMediaTitle":"D"}""",
            """{"id":8,"type":"STAFF_SUBMISSION_UPDATE","createdAt":43}""",
            """{"id":9,"type":"AIRING","createdAt":42,"episode":1,"media":{"id":5,"type":"ANIME","isAdult":true}}""",
            """{"id":10,"type":"ACTIVITY_LIKE","createdAt":41,"user":null}""",
            """{"id":11,"type":"ACTIVITY_LIKE","createdAt":40,"activityId":72,$user,"activity":{"id":72,"createdAt":39,"text":"Fini !","likeCount":3,"user":{"id":5,"name":"Moi"}}}""",
            """{"id":12,"type":"ACTIVITY_MESSAGE","createdAt":39,"activityId":73,$user,"message":{"id":73,"createdAt":38,"text":"Salut","isPrivate":true,$user}}""",
            """{"id":13,"type":"ACTIVITY_LIKE","createdAt":38,"activityId":74,$user,"activity":{"id":74,"createdAt":37,"status":"completed","user":{"id":5,"name":"Moi"},"media":{"id":9,"type":"MANGA"}}}""",
            "{}", "null",
        )
        val page = parseNotifications(json("""{"Page":{"pageInfo":{"hasNextPage":true},"notifications":[${notices.joinToString()}]}}"""), 5)!!
        val items = page.items.associateBy { it.id }
        assertTrue(page.more)
        assertEquals("ni adulte, ni sans auteur, ni vide", (1..8) + (11..13), page.items.map { it.id })
        assertEquals(BellItem(1, BellKind.EPISODE, 50_000, anime = 2, title = "T", cover = "https://x/2.jpg", episode = 7, page = "https://anilist.co/anime/2"), items[1])
        assertEquals("un manga s'ouvre sur le site", null to "https://anilist.co/manga/9", items.getValue(2).let { it.anime to it.page })
        assertEquals("l'activité s'ouvre ici", 70, items.getValue(3).talk?.id)
        assertEquals("une activité absente, à lire à l'ouverture", 71 to false, items.getValue(4).talk?.let { it.id to it.known })
        assertEquals("un statut s'ouvre ici", listOf(FeedAction.STATUS, "Fini !", 3, true), items.getValue(11).talk?.let { listOf(it.action, it.text, it.like.count, it.mine) })
        assertEquals("un message aussi", listOf("Salut", "Ami", true), items.getValue(12).talk?.let { listOf(it.text, it.member?.name, it.private) })
        assertEquals("un manga aussi, sans fiche", listOf(74, FeedAction.COMPLETED, 0), items.getValue(13).talk?.let { listOf(it.id, it.action, it.anime) })
        assertEquals("Ami" to null, items.getValue(5).let { it.member?.name to it.page })
        assertEquals("https://anilist.co/forum/thread/3/comment/8", items.getValue(6).page)
        assertEquals("le sujet et son commentaire", listOf(3, true, 8), items.getValue(6).talk?.let { listOf(it.id, it.forum, it.comment) })
        assertEquals("D" to null, items.getValue(7).let { it.title to it.page })
        assertEquals(BellKind.OTHER to "https://anilist.co/notifications", items.getValue(8).let { it.kind to it.page })
        assertNull(parseNotifications(json("{}"), 5))
        assertEquals("accolades de la requête", NOTIFICATIONS.count { it == '{' }, NOTIFICATIONS.count { it == '}' })
    }
}
