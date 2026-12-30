package app.synckai.android.core.list

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PartsTest {
    private val tops = listOf("Synopsis" to 100, "Personnages" to 400, "Équipe" to 900)

    @Test fun namesTheLastPartUnderTheBar() {
        assertEquals("Synopsis", partAt(tops, 399, atEnd = false))
        assertEquals("Personnages", partAt(tops, 400, atEnd = false))
        assertEquals("Équipe", partAt(tops, 5000, atEnd = false))
    }

    /** Entre l'en-tête et la première partie : celle qui arrive. */
    @Test fun namesTheFirstPartBeforeIt() = assertEquals("Synopsis", partAt(tops, 20, atEnd = false))

    /** Trop courte pour remonter jusqu'à la barre, la dernière partie compte dès qu'on est en bas. */
    @Test fun namesTheLastPartAtTheBottom() = assertEquals("Équipe", partAt(tops, 500, atEnd = true))

    @Test fun namesNothingWithoutParts() = assertNull(partAt(emptyList<Pair<String, Int>>(), 0, atEnd = true))
}
