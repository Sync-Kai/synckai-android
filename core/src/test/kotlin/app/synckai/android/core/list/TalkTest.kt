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

    @Test fun likes() {
        assertEquals(Like(4, true), Like(3).toggled())
        assertEquals(Like(3), Like(4, true).toggled())
        assertEquals(Like(0), Like(0, true).toggled())
    }
}
