package app.synckai.android.data

import android.net.Uri
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AniListAccountTest {
    private fun read(answer: String) = parseRedirect(Uri.parse("synckai://anilist$answer"), "abc")

    /** Une autre application peut ouvrir la même adresse : sans notre `state`, la réponse est refusée. */
    @Test fun onlyTheAnswerToOurRequestIsAccepted() {
        assertEquals(Grant("jeton.a-b", 3600), read("#access_token=jeton.a-b&token_type=Bearer&expires_in=3600&state=abc"))
        assertNull("autre state", read("#access_token=jeton&expires_in=3600&state=autre"))
        assertNull("sans state", read("#access_token=jeton&expires_in=3600"))
        assertNull("refusé", read("#error=access_denied&state=abc"))
        assertNull("sans durée", read("#access_token=jeton&state=abc"))
        assertNull("vide", read(""))
    }

    @Test fun readsTheListEntry() {
        fun media(body: String) = (parseReply(200, body, signedIn = true) as? ApiReply.Data)?.let { parseListMedia(it.data) }
        assertEquals(ListMedia(12, ListEntry(ListStatus.REPEATING, 3, 1)), media("""{"data":{"Media":{"episodes":12,"mediaListEntry":{"status":"REPEATING","progress":3,"repeat":1}}}}"""))
        assertEquals("absent de la liste", ListMedia(null, null), media("""{"data":{"Media":{"episodes":null,"mediaListEntry":null}}}"""))
        assertNull("statut inconnu : rien n'est écrit", media("""{"data":{"Media":{"episodes":12,"mediaListEntry":{"status":"NEW","progress":3}}}}"""))
        assertNull("fiche absente", media("""{"data":{"Media":null}}"""))
    }

    @Test fun aRevokedTokenIsRecognised() {
        val revoked = """{"errors":[{"message":"Invalid token","status":400}],"data":null}"""
        assertEquals(ApiReply.InvalidToken, parseReply(400, revoked, signedIn = true))
        assertEquals(ApiReply.Failed, parseReply(400, revoked, signedIn = false))
        assertEquals(ApiReply.Failed, parseReply(500, "<html>", signedIn = true))
    }
}
