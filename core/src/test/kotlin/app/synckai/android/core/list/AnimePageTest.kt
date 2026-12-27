package app.synckai.android.core.list

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class AnimePageTest {
    @Test fun plainText() {
        assertEquals(
            "Frieren & Fern's journey…\nA second line\n\nNote: “special”",
            plainSynopsis("<i>Frieren</i> &amp; Fern&#039;s   journey&hellip;<br>\r\nA second line<br><br><br><br>\n__Note__: &#x201c;special&rdquo;".replace("<br>\r\n", "<br>")),
        )
    }

    @Test fun spoilersAreHidden() = assertEquals("She leaves.", plainSynopsis("She leaves. ~!He dies!~"))

    @Test fun nothingToRead() {
        assertNull(plainSynopsis(null))
        assertNull(plainSynopsis("<br> ~!spoiler\nonly!~ "))
    }

    @Test fun italicsLoseTheirMarks() = assertEquals("Known for Sousou no Frieren and snake_case_name, 2 * 3 * 4.", plainSynopsis("Known for _Sousou no Frieren_ and snake_case_name, 2 * 3 * 4."))
    @Test fun linesOfLinksAreDropped() = assertEquals("A voice actress. See her site.", plainSynopsis("[Twitter](https://a.example) | [Twitter 2](https://b.example) | [Youtube](https://c.example)\n\nA voice actress. See [her site](https://d.example)."))
    @Test fun veryLongTextIsCut() = assertEquals(4000, plainSynopsis("a".repeat(9000))?.length)

    @Test fun preparedForTheTranslator() {
        assertEquals("She has a wish, to live, in 2010–2012", translatable("She has a wish—to live – in 2010–2012"))
        assertEquals(null, translatable("(Source: VIZ Media)"))
        assertEquals(null, translatable(" "))
    }
}
