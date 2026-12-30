package app.synckai.android.service

import app.synckai.android.data.parseCircle
import app.synckai.android.core.list.Crowd
import app.synckai.android.core.list.Circle
import app.synckai.android.core.list.Bond
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.LikerPage
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.data.parseBond
import app.synckai.android.data.parseChat
import app.synckai.android.data.parseMembers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberReaderTest {
    private var bond: Bond? = Bond(following = false)
    private var arrives = true
    private var answer: CompletableDeferred<Unit>? = null
    private var followed = 0
    private var circle: Circle? = null
    private val done = mutableListOf<String>()
    private val someone = PersonLink(PersonKind.MEMBER, 5, "Membre")
    private fun message(id: Int, text: String) = FeedItem(id, id * 1000L, someone, FeedAction.STATUS, null, 0, "", null, true, text = text, private = true)
    private val source = object : MemberSource {
        override suspend fun bond(member: Int): Bond? = bond
        override suspend fun toggle(member: Int): Bond? {
            done += "bascule"
            if (!arrives) return null
            return bond!!.copy(following = !bond!!.following).also { bond = it }
        }
        override suspend fun chat(member: Int): List<FeedItem>? = listOf(message(1, "Salut"))
        override suspend fun send(member: Int, text: String, private: Boolean): FeedItem? {
            done += "$text, $private"
            answer?.await()
            return message(2, text).takeIf { arrives }
        }
        override suspend fun members(kind: Members, text: String, page: Int): LikerPage? = LikerPage(listOf(someone.copy(id = page)), page == 1).also { done += "$kind $page" }
        override suspend fun circle(): Circle? = circle.also { done += "nombres" }
    }
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val reader = MemberReader(scope, source) { followed++ }
    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    @Test fun followingNeverDoesTheOpposite() {
        reader.open(5)
        reader.follow(true)
        assertEquals(true to 1, reader.state.value?.bond?.following to followed)
        // Suivi entre-temps sur le site : rien à inverser
        reader.follow(true)
        assertEquals(listOf("bascule"), done)
        reader.follow(false)
        assertFalse(reader.state.value!!.bond!!.following)
        assertEquals(3, followed)
    }

    @Test fun aFailureOrAPendingRequestChangesNothing() {
        reader.open(5)
        arrives = false
        reader.follow(true)
        assertEquals(false to true, reader.state.value.let { it?.bond?.following to it?.failed })
        bond = Bond(following = false, requested = true)
        reader.follow(true)
        assertEquals("la demande n'est pas annulée", listOf("bascule"), done)
        assertTrue(reader.state.value!!.bond!!.requested)
        assertEquals(0, followed)
    }

    @Test fun aMessageIsPrivateAndKeptWhenItFails() {
        reader.open(5)
        reader.openChat()
        reader.draft("  ")
        reader.send()
        reader.draft("Bonjour")
        arrives = false
        reader.send()
        val chat = reader.state.value!!.chat!!
        assertEquals("Bonjour" to true, chat.draft to chat.notSent)
        arrives = true
        reader.keepPrivate(false)
        reader.send()
        assertEquals(listOf("Bonjour, true", "Bonjour, false"), done)
        assertEquals("" to listOf(2, 1), reader.state.value!!.chat!!.let { it.draft to it.items?.map { item -> item.id } })
        reader.open(6)
        assertNull("rien d'un autre membre", reader.state.value!!.chat)
    }

    @Test fun goingBackKeepsTheDraftAndTheFailure() {
        reader.open(5)
        reader.openChat()
        reader.keepPrivate(false)
        reader.closeChat()
        reader.openChat()
        assertTrue("sans brouillon, privé de nouveau", reader.state.value!!.chat!!.private)
        reader.draft("Bonjour")
        reader.closeChat()
        assertNull(reader.state.value!!.chat)
        reader.open(6)
        reader.openChat()
        assertEquals("", reader.state.value!!.chat!!.draft)
        reader.open(5)
        reader.openChat()
        assertEquals("Bonjour", reader.state.value!!.chat!!.draft)
        arrives = false
        // L'échec arrive page fermée : la fiche le dit, et le texte est gardé
        answer = CompletableDeferred()
        reader.send()
        reader.closeChat()
        answer!!.complete(Unit)
        assertEquals(null to true, reader.state.value.let { it?.chat to it?.unsent })
        reader.open(6)
        assertFalse(reader.state.value!!.unsent)
        reader.open(5)
        assertTrue(reader.state.value!!.unsent)
        reader.openChat()
        assertEquals("Bonjour", reader.state.value!!.chat!!.draft)
        reader.clear()
        reader.open(5)
        reader.openChat()
        assertEquals("rien d'un autre compte", "", reader.state.value!!.chat!!.draft)
    }

    @Test fun theListsOfMembers() {
        val members = MembersReader(scope, source)
        members.open()
        members.open()
        members.more()
        assertEquals(listOf(1, 2) to null, members.state.value.let { state -> state.items?.map { it.id } to state.next })
        members.choose(Members.FOLLOWERS)
        assertEquals(listOf("FOLLOWED 1", "FOLLOWED 2", "FOLLOWERS 1"), done)
        members.close()
        assertEquals("sans recherche, la liste reste", 1, members.state.value.items?.size)
        members.type("mem")
        members.forget()
        assertEquals("mem", members.state.value.text)
        members.close()
        assertEquals(MembersState(Members.FOLLOWERS), members.state.value)
    }

    @Test fun theCircleIsReadOnceAnHour() {
        var now = 10_000_000L
        val members = MembersReader(scope, source) { now }
        members.count()
        assertNull("un échec n'affiche rien", members.circle.value)
        circle = Circle(Crowd(1, listOf(someone)), Crowd(0, emptyList()))
        members.count()
        members.count()
        assertEquals(circle, members.circle.value)
        assertEquals(2, done.size)
        circle = null
        now += 3_600_000
        members.count()
        assertEquals("un échec garde les nombres", 1, members.circle.value?.followers?.total)
        circle = Circle(Crowd(1, listOf(someone)), Crowd(1, listOf(someone)))
        members.forget()
        assertEquals("relu après un abonnement", 1, members.circle.value?.following?.total)
        assertEquals("un visage masqué, le nombre reste", Crowd(1, emptyList()), members.circle.value?.without(setOf(someone.id))?.followers)
        members.clear()
        assertNull(members.circle.value)
    }

    @Test fun theProfileOpensTheRightList() {
        val members = MembersReader(scope, source)
        members.show(Members.FOLLOWERS)
        members.open()
        members.show(Members.FOLLOWERS)
        assertEquals(listOf("FOLLOWERS 1"), done)
    }

    @Test fun answersOfAniList() {
        val circle = parseCircle(json("""{"followers":{"pageInfo":{"total":658},"members":[{"id":7,"name":"Membre"},null]},"following":{"pageInfo":{"total":0},"members":[]}}"""))
        assertEquals(Triple(658, listOf(7), 0), circle?.let { Triple(it.followers.total, it.followers.members.map { one -> one.id }, it.following.total) })
        assertNull(parseCircle(json("""{"followers":{"pageInfo":{"total":658},"members":[]},"following":null}""")))
        assertEquals(Bond(following = true), parseBond(json("""{"User":{"isFollowing":true,"isFollower":null}}""")))
        assertEquals(Bond(following = false, requested = true), parseBond(json("""{"ToggleFollow":{"isFollowing":false,"isFollowRequested":true}}""")))
        assertEquals(listOf(7) to false, parseMembers(json("""{"Page":{"members":[{"id":7,"name":"Membre"},null]}}"""))?.let { page -> page.items.map { it.id } to page.more })
        fun written(id: Int, from: Int, to: Int) = """{"id":$id,"createdAt":$id,"text":"Texte $id","isPrivate":true,"recipientId":$to,"user":{"id":$from,"name":"Membre"}}"""
        val chat = parseChat(json("""{"sent":{"activities":[${written(3, 1, 5)},${written(1, 1, 5)}]},"received":{"activities":[${written(2, 5, 1)},${written(4, 9, 1)},{}]}}"""), 1, 5)
        assertEquals("sans le message d'un autre", listOf(3 to true, 2 to false, 1 to true), chat?.map { it.id to it.mine })
    }
}
