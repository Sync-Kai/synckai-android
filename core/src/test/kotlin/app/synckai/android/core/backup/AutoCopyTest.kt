package app.synckai.android.core.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class AutoCopyTest {
    private val zone = ZoneId.of("Europe/Paris")
    private fun at(day: Int, hour: Int = 9) = LocalDateTime.of(2026, 12, day, hour, 5, 7).atZone(zone).toInstant().toEpochMilli()
    private fun copies(vararg days: Int) = days.associate { "id$it" to copyName(at(it), zone) }

    @Test fun oncePerWeek() {
        assertTrue("jamais encore", copyDue(0, at(1)))
        assertFalse(copyDue(at(1), at(1)))
        assertFalse(copyDue(at(1), at(8, hour = 8)))
        assertTrue(copyDue(at(1), at(8)))
        assertTrue("oubliée longtemps", copyDue(at(1), at(30)))
        assertTrue("l'horloge du téléphone a reculé", copyDue(at(20), at(1)))
    }

    @Test fun nameOfACopy() = assertEquals("synckai-auto-2026-12-01-090507.json", copyName(at(1), zone))

    @Test fun keepsTheFourLatest() {
        val written = listOf("id1", "id8", "id15", "id22", "id29")
        assertEquals(listOf("id1"), copiesToDelete(written, copies(1, 8, 15, 22, 29)))
        assertEquals(emptyList<String>(), copiesToDelete(written.drop(1), copies(8, 15, 22, 29)))
        assertEquals("les plus anciennes d'abord", listOf("id1", "id2"), copiesToDelete(listOf("id1", "id2") + written.drop(1), copies(1, 2, 8, 15, 22, 29)))
        assertEquals("effacée par la personne : elle ne compte pas", emptyList<String>(), copiesToDelete(written, copies(1, 8, 22, 29)))
        assertEquals("dossier illisible", emptyList<String>(), copiesToDelete(written, emptyMap()))
    }

    /** Le dossier est à la personne : seul un fichier écrit par ce téléphone, encore à son nom, peut partir. */
    @Test fun neverAnotherFile() {
        val written = listOf("id1", "id8", "id15", "id22", "id29")
        val mine = copies(8, 15, 22, 29)
        assertEquals("nom d'une copie, écrite par un autre appareil", emptyList<String>(), copiesToDelete(written.drop(1), mine + copies(1, 2, 3)))
        listOf(
            "Vacances.json", "synckai-auto-2026-12-01-090507 (1).json", "synckai-auto-2026-12-01-090507.json.bak", "ma synckai-auto-2026-12-01-090507.json",
            "synckai-auto-2026-12-01.json", "synckai-sauvegarde-2026-12-01.json", "synckai-auto-2026-12-01-090507.json\n", "synckai-auto-٢٠٢٦-12-01-090507.json", "",
        ).forEach { name -> assertEquals("renommée « $name »", emptyList<String>(), copiesToDelete(written, mine + ("id1" to name))) }
    }
}
