package app.synckai.android.core.profile

import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class YearStarsTest {
    private fun review(vararg scores: Double) = scores.mapIndexed { index, score -> YearEntry(index + 1, "Série ${index + 1}", null, ListStatus.COMPLETED, score, finished = PartialDate(2026)) }.review(2026, emptyList(), ZoneId.of("UTC"))
    private fun role(voice: Int, character: String) = VoicedRole(voice, "Voix $voice", null, character, null)

    @Test fun theVoiceHeardTheMost() {
        val casts = listOf(
            AnimeCast(1, listOf(role(7, "Ida"), role(8, "Bo"), role(7, "Ida enfant")), null), AnimeCast(2, listOf(role(8, "Noé"), role(9, "Zoé")), null),
            AnimeCast(3, listOf(role(8, "Max"), role(7, "Lou"), role(9, "Tim")), null), AnimeCast(99, listOf(role(9, "Ailleurs")), null),
        )
        val voice = review(6.0, 9.0, 8.0).voice(casts)!!
        assertEquals("Voix 8", voice.name)
        assertEquals("les mieux notées d'abord", listOf("Noé" to "Série 2", "Max" to "Série 3", "Bo" to "Série 1"), voice.roles.map { it.character to it.title })
        assertEquals("un double rôle compte une fois, à égalité la mieux notée", listOf("Voix 9" to 2, "Voix 7" to 2), voice.next)
        assertNull("une seule série", review(6.0).voice(casts))
    }

    @Test fun aCharacterOfSeveralSeasonsCountsOnce() {
        val casts = (1..3).map { AnimeCast(it, listOf(role(7, if (it == 3) "Lou" else "Ida"), role(8, "Bo")), null) }
        val voice = review(8.0, 9.0, 7.0).voice(casts)!!
        assertEquals("à égalité, le plus de personnages", "Voix 7", voice.name)
        assertEquals(3, voice.series)
        assertEquals(listOf("Ida" to "Série 2", "Lou" to "Série 3"), voice.roles.map { it.character to it.title })
        assertEquals(listOf("Voix 8" to 3), voice.next)
    }

    @Test fun theStudioOfTheYear() {
        val casts = listOf(AnimeCast(1, emptyList(), "A"), AnimeCast(2, emptyList(), "B"), AnimeCast(3, emptyList(), "A"), AnimeCast(4, emptyList(), null))
        val studio = review(8.0, 7.0, 9.0, 0.0).studio(casts)!!
        assertEquals(listOf("A", listOf(3, 1), 8.5, 7.0), listOf(studio.name, studio.series.map { it.id }, studio.mean, studio.others))
        assertNull(review(0.0, 0.0, 0.0, 0.0).studio(casts)!!.mean)
        assertNull(review(8.0, 7.0).studio(casts))
    }
}
