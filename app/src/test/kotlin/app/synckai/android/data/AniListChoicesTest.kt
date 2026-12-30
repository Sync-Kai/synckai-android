package app.synckai.android.data

import app.synckai.android.core.profile.AccountChoices
import app.synckai.android.core.profile.NoticeGroup
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AniListChoicesTest {
    private fun json(text: String) = Json.parseToJsonElement(text).jsonObject

    @Test fun readsAndWritesTheAccount() {
        val options = """{"options":{"restrictMessagesToFollowing":false,"notificationOptions":[{"type":"AIRING","enabled":true},{"type":"FOLLOWING","enabled":true}],"disabledListActivity":[{"type":"CURRENT","disabled":false},{"type":"PLANNING","disabled":true}]}}"""
        val read = parseChoices(json("""{"Viewer":$options}"""))!!
        assertEquals(AccountChoices(mapOf(ListStatus.CURRENT to false, ListStatus.PLANNING to true), mapOf("AIRING" to true, "FOLLOWING" to true), false), read)
        assertEquals(read, parseChoices(json("""{"UpdateUser":$options}""")))
        assertNull("sans la liste, rien à écrire", parseChoices(json("""{"Viewer":{"options":{"restrictMessagesToFollowing":true}}}""")))
        assertEquals("seulement ce qui change", json("""{"followed":true}"""), buildJsonObject { changes(read, read.copy(followedOnly = true)) })
        assertEquals("la liste entière", json("""{"notices":[{"type":"AIRING","enabled":true},{"type":"FOLLOWING","enabled":false}]}"""), buildJsonObject { changes(read, read.ringing(NoticeGroup.FOLLOWERS, false)) })
    }

    @Test fun titlesInAChosenLanguage() {
        assertEquals("media{id title{userPreferred:english usual:userPreferred english}user{name}}", "media{id title{userPreferred english}user{name}}".titledIn(TitleLanguage.ENGLISH))
        assertFalse("la recherche de la fiche lit tous les titres", "usual" in "title{romaji english native}".titledIn(TitleLanguage.JAPANESE))
        assertEquals(
            json("""{"a":[{"title":{"userPreferred":"The Lantern"}},{"title":{"userPreferred":"Yonaka"},"n":1}],"b":null}"""),
            json("""{"a":[{"title":{"userPreferred":"The Lantern","usual":"Chouchin"}},{"title":{"userPreferred":null,"usual":"Yonaka"},"n":1}],"b":null}""").withUsualTitles(),
        )
    }
}
