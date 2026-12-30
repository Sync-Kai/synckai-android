package app.synckai.android.core.list

import org.junit.Assert.*
import org.junit.Test

class TalkTest {
    @Test fun plainText() {
        assertEquals("gros titre\nvu ici 🖼 🎬", readableReply("## gros **titre**<br>vu [ici](https://x/y) img220(https://x/a.png) youtube(abc)"))
        assertEquals("a & b <3 (^_^)", readableReply("a &amp; b &lt;3 (^_^)"))
        assertEquals("🖼", readableReply("![](https://x/a.JPG)"))
        assertEquals("un\n\ndeux", readableReply("un\n\n\n\n__deux__\n"))
    }

    @Test fun spoilersStayHidden() {
        val text = "Attention ~!il\nmeurt!~ !"
        assertTrue(hasSpoiler(text))
        assertEquals("Attention █████ !", readableReply(text))
        assertEquals("Attention il\nmeurt !", readableReply(text, spoilers = true))
        assertFalse(hasSpoiler("rien ~~~centré~~~"))
    }

    @Test fun translatedTogether() {
        val member = PersonLink(PersonKind.MEMBER, 1, "A")
        val replies = listOf(Reply(1, 0, member, "One\n\nTwo"), Reply(2, 0, member, "It ~!ends!~"), Reply(3, 0, member, ""))
        assertEquals("One\n\nTwo\nIt █████\nIt ends\n", replies.together())
        val apart = replies.apart("Un\n\nDeux\nÇa █████\nÇa finit\n")
        assertEquals(listOf("Un\n\nDeux", "Ça █████", "Ça finit", ""), listOf(1 to false, 2 to false, 2 to true, 3 to false).map { apart[it] })
        assertTrue("une ligne de trop : l'original reste", replies.apart("Un\nDeux").isEmpty())
    }

    @Test fun likes() {
        assertEquals(Like(4, true), Like(3).toggled())
        assertEquals(Like(3), Like(4, true).toggled())
        assertEquals(Like(0), Like(0, true).toggled())
    }

    /** Critique de Frieren, le 30/12/2026. */
    @Test fun italicsAndGluedTitles() {
        assertEquals("This review is spoiler-free.", readableReply("&gt;#####_This review is spoiler-free._"))
        assertEquals("Frieren is great, really great.", readableReply("_Frieren_ is *great*, ***really*** great."))
        assertEquals("un nom_avec_traits, 5 * 3 * 2, #1", readableReply("un nom_avec_traits, 5 * 3 * 2, #1"))
        assertEquals("> cité", readableReply("&gt; cité"))
    }
}
