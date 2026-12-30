package app.synckai.android.service

import app.synckai.android.core.list.Likeable
import app.synckai.android.data.parseLikers
import app.synckai.android.core.list.LikerPage
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedPage
import app.synckai.android.core.list.Like
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.Reply
import app.synckai.android.core.list.ReplyPage
import app.synckai.android.data.apiJson
import app.synckai.android.data.parseBranch
import app.synckai.android.data.parseSentComment
import app.synckai.android.data.parseThread
import app.synckai.android.data.parseThreadComments
import app.synckai.android.data.THREAD
import app.synckai.android.data.THREAD_COMMENTS
import app.synckai.android.data.THREAD_COMMENT
import app.synckai.android.data.SEND_COMMENT
import app.synckai.android.data.DELETE_COMMENT
import app.synckai.android.data.ONE_ACTIVITY
import app.synckai.android.data.parseFeed
import app.synckai.android.data.parseLike
import app.synckai.android.data.parseReplies
import app.synckai.android.data.parseReply
import app.synckai.android.data.parseReplyDeleted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class FeedReaderTest {
    private var now = 1_000_000L
    private val asked = mutableListOf<Pair<Boolean, Long?>>()
    private var answer: FeedPage? = null
    private var like: Like? = null
    private var replies: ReplyPage? = ReplyPage(emptyList())
    private var sent: Reply? = null
    private var likers: LikerPage? = null
    private var whole: FeedItem? = null
    private var followed: Boolean? = true
    private val pages = mutableListOf<Int>()
    private val source = object : FeedSource {
        override suspend fun read(global: Boolean, before: Long?): FeedPage? = answer.also { asked += global to before }
        override suspend fun like(id: Int, kind: Likeable): Like? = like
        override suspend fun likers(id: Int, kind: Likeable, page: Int): LikerPage? = likers
        override suspend fun talk(item: FeedItem): FeedItem? = whole
        override suspend fun replies(item: FeedItem, page: Int): ReplyPage? = replies.also { pages += page }
        override suspend fun follow(item: FeedItem, on: Boolean): Boolean? = followed
        override suspend fun reply(item: FeedItem, text: String): Reply? = sent
        override suspend fun delete(item: FeedItem, reply: Int): Boolean = true
    }
    private val reader = FeedReader(CoroutineScope(Dispatchers.Unconfined), { now }, source)
    private val someone = PersonLink(PersonKind.MEMBER, 2, "B")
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

    @Test fun onlyTheNumberIsKnown() {
        val stub = item(7).copy(at = 0, forum = true, comment = 3)
        reader.openTalk(stub)
        assertTrue("illisible : à réessayer", reader.state.value.talk!!.failed)
        whole = item(7).copy(text = "Sujet", forum = true, comment = 3)
        replies = ReplyPage(emptyList(), true)
        reader.moreReplies()
        assertEquals("Sujet" to false, reader.state.value.talk!!.let { it.item.text to it.failed })
        reader.moreReplies()
        assertEquals("le commentaire de la notification, puis tout le sujet", listOf(0, 1), pages)
    }

    @Test fun followATopic() {
        reader.openTalk(item(7).copy(forum = true))
        reader.follow()
        assertNull("sans savoir où il en est, rien ne part", reader.state.value.talk!!.item.followed)
        reader.openTalk(item(7).copy(forum = true, followed = false))
        reader.follow()
        assertEquals(true, reader.state.value.talk!!.item.followed)
        followed = null
        reader.follow()
        assertEquals("refusé : toujours suivi", true, reader.state.value.talk!!.item.followed)
    }

    @Test fun forum() {
        fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
        val user = """"user":{"id":2,"name":"B"}"""
        val topic = parseThread(json("""{"Thread":{"id":3,"title":"Titre","body":"Texte","createdAt":9,"likeCount":2,"replyCount":4,$user}}"""), 2)!!
        assertEquals(listOf("Titre\n\nTexte", true, true, 4), listOf(topic.text, topic.mine, topic.forum, topic.replies))
        val comment = """{"id":8,"createdAt":10,"comment":"Oui","likeCount":1,"isLiked":true,$user,"childComments":[{"id":9,"createdAt":11,"comment":"Non","user":{"id":5,"name":"C","avatar":{"large":"https://x/c.png"}},"childComments":[]}]}"""
        val branch = parseBranch(json("""{"ThreadComment":[$comment]}"""), 5)!!
        assertEquals(listOf(8 to "Oui", 9 to "Non") to true, branch.items.map { it.id to it.text } to branch.more)
        assertEquals("les siens", listOf(false, true), branch.items.map { it.mine })
        assertEquals("la réponse envoyée, dans sa branche", 9, parseSentComment(json("""{"SaveThreadComment":$comment}"""), 5)?.id)
        assertEquals(2, parseThreadComments(json("""{"Page":{"threadComments":[$comment]}}"""), 5)!!.items.size)
        listOf(THREAD, THREAD_COMMENTS, THREAD_COMMENT, SEND_COMMENT, DELETE_COMMENT, ONE_ACTIVITY).forEach { query -> assertEquals(query.count { it == '{' }, query.count { it == '}' }) }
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

    @Test fun likes() {
        answer = FeedPage(listOf(item(9)), null)
        reader.open(false)
        reader.like(reader.state.value.items!!.single())
        assertEquals("refusé : comme avant", Like(), reader.state.value.items!!.single().like)
        like = Like(4, true)
        reader.like(reader.state.value.items!!.single())
        assertEquals("ce qu'AniList a gardé", Like(4, true), reader.state.value.items!!.single().like)
    }

    @Test fun likers() {
        answer = FeedPage(listOf(item(9).copy(like = Like(2))), null)
        reader.open(false)
        reader.openLikers(reader.state.value.items!!.single())
        assertEquals("échec", Likers(9, Likeable.ACTIVITY, 2, failed = true), reader.state.value.likers)
        likers = LikerPage(listOf(someone), more = true)
        reader.moreLikers()
        assertEquals(Likers(9, Likeable.ACTIVITY, 2, listOf(someone), next = 2), reader.state.value.likers)
        val other = someone.copy(id = 3)
        likers = LikerPage(listOf(someone, other))
        reader.moreLikers()
        assertEquals(listOf(someone, other) to null, reader.state.value.likers!!.members to reader.state.value.likers!!.next)
        reader.open(true)
        assertNotNull("relire le fil ne ferme pas la liste", reader.state.value.likers)
        reader.closeLikers()
        assertNull(reader.state.value.likers)
    }

    @Test fun hiddenMembers() {
        fun member(id: Int) = PersonLink(PersonKind.MEMBER, id, "M$id")
        fun by(id: Int, mine: Boolean = false) = item(id).copy(member = member(id), mine = mine)
        val replies = listOf(Reply(1, 0, member(2), ""), Reply(2, 0, member(4), ""))
        val state = FeedState(items = listOf(by(1), by(2), by(3, mine = true), item(4).copy(member = null)), talk = Talk(by(1), replies), likers = Likers(1, Likeable.ACTIVITY, 2, listOf(member(1), member(2))))
        val shown = state.without(setOf(2, 3))
        assertEquals(listOf(1, 3, 4), shown.items?.map { it.id })
        assertEquals(listOf(2), shown.talk?.replies?.map { it.id })
        assertEquals(listOf(1), shown.likers?.members?.map { it.id })
        assertEquals(state, state.without(emptySet()))
    }

    @Test fun parsedLikers() {
        fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
        val page = parseLikers(json("""{"Page":{"pageInfo":{"hasNextPage":true},"likes":[{"id":2,"name":"B","avatar":{"medium":"https://x/a.png"}},null]}}"""))!!
        assertEquals(listOf(2 to "B") to true, page.items.map { it.id to it.name } to page.more)
        assertNull(parseLikers(json("""{"Page":{}}""")))
    }

    @Test fun talk() {
        val first = Reply(1, 1_000, someone, "un")
        answer = FeedPage(listOf(item(9).copy(replies = 1)), null)
        replies = ReplyPage(listOf(first), more = true)
        reader.open(false)
        reader.openTalk(reader.state.value.items!!.single())
        assertEquals(listOf(first) to 2, reader.state.value.talk?.replies to reader.state.value.talk?.next)
        reader.draft(" bravo ")
        reader.send()
        assertTrue("le texte reste", reader.state.value.talk!!.run { notSent && draft == " bravo " && !sending })
        sent = Reply(2, 2_000, someone, "bravo", mine = true)
        reader.send()
        val talk = reader.state.value.talk!!
        assertEquals(listOf(first, sent), talk.replies)
        assertEquals("" to 2, talk.draft to reader.state.value.items!!.single().replies)
        like = Like(1, true)
        reader.like(first)
        assertTrue(reader.state.value.talk!!.replies!!.first().like.mine)
        reader.delete(sent!!)
        assertEquals(1 to 1, reader.state.value.talk?.replies?.size to reader.state.value.talk?.item?.replies)
        reader.open(true)
        assertNotNull("relire le fil ne ferme pas les commentaires", reader.state.value.talk)
        reader.closeTalk()
        assertNull(reader.state.value.talk)
    }

    @Test fun parsedReplies() {
        fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
        val page = parseReplies(json("""{"Page":{"pageInfo":{"hasNextPage":true},"activityReplies":[{"id":1,"createdAt":5,"text":"ok","likeCount":2,"isLiked":true,"user":{"id":2,"name":"B"}},{"id":2,"createdAt":6,"text":"seul","user":null}]}}"""), 2)
        assertEquals(ReplyPage(listOf(Reply(1, 5_000, someone, "ok", Like(2, true), mine = true)), more = true), page)
        assertEquals(Like(3, true), parseLike(json("""{"ToggleLikeV2":{"likeCount":3,"isLiked":true}}""")))
        assertNull(parseLike(json("""{"ToggleLikeV2":{}}""")))
        assertEquals("ok", parseReply(json("""{"SaveActivityReply":{"id":1,"createdAt":5,"text":"ok","user":{"id":2,"name":"B"}}}"""), null)?.text)
        assertTrue(parseReplyDeleted(json("""{"DeleteActivityReply":{"deleted":true}}""")))
    }

    @Test fun parsed() {
        val data = apiJson.parseToJsonElement("""{"Page":{"pageInfo":{"hasNextPage":true},"activities":[{},
            {"id":1,"createdAt":50,"status":"watched episode","progress":"5 - 7","likeCount":3,"isLiked":true,"replyCount":2,"user":{"id":4,"name":"Ami","avatar":{"medium":"https://x/a.png"}},"media":{"id":2,"episodes":12,"title":{"userPreferred":"T"},"coverImage":{"medium":"https://x/2.jpg"},"mediaListEntry":{"status":"CURRENT","progress":6}}},
            {"id":2,"createdAt":40,"status":"completed","progress":null,"user":{"id":4,"name":"Ami"},"media":{"id":3,"isAdult":true}}]},
            "mine":{"activities":[{"id":3,"createdAt":60,"status":"plans to watch","user":{"id":5,"name":"Moi"},"media":{"id":2,"title":{"userPreferred":"T"}}}]}}""").jsonObject
        val (friends, mine) = parseFeed(data, 5)!!
        assertEquals(listOf(FeedItem(1, 50_000, PersonLink(PersonKind.MEMBER, 4, "Ami", "https://x/a.png"), FeedAction.WATCHED, "5 - 7", 2, "T", "https://x/2.jpg", like = Like(3, true), replies = 2, ahead = true, total = 12, seen = 6)), friends.items)
        assertEquals("page incomplète, mais une suite existe", 40_000L to true, friends.oldest to friends.full)
        assertFalse(mine.full)
        assertTrue(mine.items.single().mine)
    }
}
