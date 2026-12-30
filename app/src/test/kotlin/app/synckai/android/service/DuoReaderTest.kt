package app.synckai.android.service

import app.synckai.android.core.list.Duo
import app.synckai.android.core.list.LikerPage
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.RecoCard
import app.synckai.android.core.list.RecoItem
import app.synckai.android.data.apiJson
import app.synckai.android.data.parseBothLists
import app.synckai.android.data.parseCards
import app.synckai.android.data.parseFollowed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DuoReaderTest {
    private fun member(id: Int) = PersonLink(PersonKind.MEMBER, id, "Membre $id", null)
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
    private var account: Long? = 1
    private var duo: Duo? = Duo(listOf(1, 2).map { RecoItem(RecoCard(it, "Anime $it"), 1.0) }, null)
    private val asked = mutableListOf<String>()
    private val reader = DuoReader(CoroutineScope(Dispatchers.Unconfined), object : DuoSource {
        override val session get() = account
        override suspend fun followed(page: Int) = LikerPage(listOf(member(page), member(page + 1)), page < 2).also { asked += "page $page" }
        override suspend fun with(member: Int) = duo.also { asked += "avec $member" }
    })

    @Test fun someoneThenWhatYouShare() {
        reader.open()
        reader.open()
        reader.more()
        assertEquals("lues une fois, sans doublon", listOf(1, 2, 3) to null, reader.state.value.let { state -> state.members?.map { it.id } to state.next })
        reader.choose(member(2))
        reader.pick()
        val first = reader.state.value.pick
        reader.pick()
        assertNotEquals("jamais deux fois de suite", first, reader.state.value.pick)
        reader.leave()
        assertNull(reader.state.value.member)
        assertEquals(listOf("page 1", "page 2", "avec 2"), asked)
    }

    @Test fun aPrivateListThenAnotherAccount() {
        reader.open()
        val read = duo
        duo = null
        reader.choose(member(2))
        assertTrue(reader.state.value.failed)
        duo = read
        reader.more()
        assertEquals(2 to false, reader.state.value.let { it.duo?.items?.size to it.failed })
        account = 2
        reader.open()
        assertNull("rien de l'autre compte", reader.state.value.member)
    }

    @Test fun answersOfAniList() {
        val (mine, theirs) = parseBothLists(json("""{"mine":{"lists":[{"entries":[{"status":"PLANNING","score":0,"media":{"id":1}},{"status":"COMPLETED","score":85,"media":{"id":2}}]}]},"theirs":{"lists":[{"entries":[{"status":"PLANNING","score":0,"media":{"id":1}}]}]}}"""))!!
        assertEquals(listOf(null, 8.5) to listOf(1), mine.map { it.score } to theirs.map { it.id })
        assertNull("liste privée", parseBothLists(json("""{"mine":{"lists":[]},"theirs":null}""")))
        val media = { id: Int, more: String -> """{"id":$id,"title":{"userPreferred":"Anime $id"}$more}""" }
        val sequel = ""","relations":{"edges":[{"relationType":"PREQUEL","node":{"id":1}}]}"""
        val cards = parseCards(json("""{"Page":{"media":[${media(1, "")},${media(2, sequel)},${media(3, ""","status":"NOT_YET_RELEASED"""")},${media(4, ""","isAdult":true""")}]}}"""))
        assertEquals("sans celui à venir", listOf(1, 2, 4), cards?.map { it.card.id })
        assertEquals("la suite et l'anime pour adultes se reconnaissent", listOf(1) to true, cards?.let { it[1].prequels to it[2].adult })
        assertEquals(listOf(7) to true, parseFollowed(json("""{"Page":{"pageInfo":{"hasNextPage":true},"following":[{"id":7,"name":"Membre"},null]}}"""))?.let { page -> page.items.map { it.id } to page.more })
    }
}
