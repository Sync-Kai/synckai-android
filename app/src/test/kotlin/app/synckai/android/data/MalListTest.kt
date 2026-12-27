package app.synckai.android.data

import android.net.Uri
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MalListTest {
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject

    @Test fun onlyTheAnswerToOurRequestIsAccepted() {
        fun read(answer: String) = parseMalRedirect(Uri.parse("synckai://mal$answer"), "abc")
        assertEquals("def.1-2", read("?code=def.1-2&state=abc"))
        assertNull("autre state", read("?code=def&state=autre"))
        assertNull("sans state", read("?code=def"))
        assertNull("refusé", read("?error=access_denied&state=abc"))
        assertNull("vide", read(""))
    }

    @Test fun readsTheTokens() {
        assertEquals(MalGrant("a", "r", 3600), parseMalGrant(json("""{"token_type":"Bearer","expires_in":3600,"access_token":"a","refresh_token":"r"}""")))
        assertNull("sans renouvellement", parseMalGrant(json("""{"expires_in":3600,"access_token":"a"}""")))
        assertNull("erreur", parseMalGrant(json("""{"error":"invalid_grant"}""")))
    }

    @Test fun readsTheListEntry() {
        fun media(entry: String, episodes: Int = 12) = parseMalMedia(json("""{"id":1,"title":"X","num_episodes":$episodes$entry}"""))
        fun entry(status: String, more: String = "") = ""","my_list_status":{"status":"$status","score":0,"num_episodes_watched":3$more}"""
        assertEquals("absente de la liste", ListMedia(12, null), media(""))
        assertEquals("nombre inconnu", ListMedia(null, null), media("", episodes = 0))
        assertEquals(ListMedia(12, ListEntry(ListStatus.PAUSED, 3)), media(entry("on_hold")))
        assertEquals("un revisionnage", ListMedia(12, ListEntry(ListStatus.REPEATING, 3, 2)), media(entry("completed", ""","is_rewatching":true,"num_times_rewatched":2""")))
        assertNull("statut inconnu : rien n'est écrit", media(entry("new")))
    }

    @Test fun writesAsTheExtensionDoes() {
        assertEquals(mapOf("status" to "watching", "is_rewatching" to "false", "num_watched_episodes" to "5"), ListUpdate.Write(5, ListStatus.CURRENT).toMalForm())
        assertEquals(mapOf("status" to "completed", "is_rewatching" to "true", "num_watched_episodes" to "5"), ListUpdate.Write(5, ListStatus.REPEATING).toMalForm())
        assertEquals("fin d'un revisionnage", mapOf("status" to "completed", "is_rewatching" to "false", "num_watched_episodes" to "12", "num_times_rewatched" to "1"), ListUpdate.Write(12, ListStatus.COMPLETED, 1).toMalForm())
        assertEquals(listOf("1", "8", "10"), listOf(0.5, 8.5, 10.0).map { malScoreForm(it)["score"] })
        assertEquals("a=1%262&b=%C3%A9", mapOf("a" to "1&2", "b" to "é").encoded())
    }

    @Test fun findsTheEntryFromAniList() {
        assertEquals(52991, parseMalId(json("""{"Media":{"idMal":52991}}""")))
        assertNull(parseMalId(json("""{"Media":{"idMal":null}}""")))
    }

    @Test fun readsTheProfile() {
        val profile = parseMalProfile(json("""{"id":1,"name":"Exemple","picture":"http://x/y.jpg","anime_statistics":{"num_items_watching":2,"num_items_completed":10,"num_items_plan_to_watch":5,"num_items":17,"num_days":12.34,"num_episodes":300,"mean_score":7.65}}"""))!!
        assertNull("image non chiffrée", profile.picture)
        assertEquals("https://myanimelist.net/profile/Exemple", profile.page)
        assertEquals(listOf<Number>(12, 300, 12.0), profile.stats.let { listOf(it.animes, it.episodes, it.days) })
        assertEquals(76.5, profile.stats.mean!!, 0.001)
        assertEquals(mapOf(ListStatus.CURRENT to 2, ListStatus.COMPLETED to 10, ListStatus.PLANNING to 5), profile.stats.statuses)
    }
}
