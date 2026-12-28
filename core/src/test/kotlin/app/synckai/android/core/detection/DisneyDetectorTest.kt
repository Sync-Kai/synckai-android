package app.synckai.android.core.detection

import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import org.junit.Assert.*
import org.junit.Test

class DisneyDetectorTest {
    @Test fun disney() {
        val v = DisneyDetector().onPlayback(Playback("Undead Unluck", "S1:E1 Undead et Unluck", true), 0)
        assertEquals(Verdict.Sure("Undead Unluck", Episode(1, 1, "Undead et Unluck"), Reason.SESSION), v)
    }

    private val monsters = "MONSTERS : L'enfer du dragon volant aux 103 passions"

    private fun page(title: String, metadata: String, vararg more: ScreenNode) = listOf(ScreenNode(null, title, "detailLogoImage"), ScreenNode(null, metadata, "detailPageMetadataRoot")) + more

    /** Relevé le 2026-12-28 : la session d'un programme unique n'a que son titre. */
    @Test fun film() {
        val detector = DisneyDetector()
        val playing = Playback(monsters, null, true, positionMs = 0, durationMs = 26 * 60_000L + 20_000)
        assertEquals("page jamais vue", Verdict.Unknown(null, Reason.NO_SERIES), detector.onPlayback(playing, 0))
        detector.onScreen(page(monsters, "12+, Sous-titres\u00a0/\u00a0Sous-titrage pour sourds et malentendants, 2024, 26\u00a0min, Action et aventure, Animation"), 0)
        detector.onScreen(listOf(ScreenNode("12+", "CLASSÉ 12+", "ratingId")), 1)
        assertEquals(Verdict.Sure(monsters, Episode(null, 1, null, film = true, year = 2024), Reason.SERIES_PAGE), detector.onPlayback(playing, 2))
        assertEquals("une bande-annonce au même titre", Verdict.Unknown(null, Reason.NO_SERIES), detector.onPlayback(playing.copy(durationMs = 95_000), 3))
        assertEquals("durée pas encore dite", Verdict.Unknown(null, Reason.NO_SERIES), detector.onPlayback(playing.copy(durationMs = null), 4))
        val restarted = DisneyDetector().also { it.restore(detector.trace()!!) }
        assertEquals("après un redémarrage", monsters, sure(restarted.onPlayback(playing, 0)).series)
        assertTrue(restarted.onPlayback(playing.copy(durationMs = 95_000), 1) is Verdict.Unknown)
        assertEquals("un autre titre", Verdict.Unknown(null, Reason.NO_SERIES), detector.onPlayback(playing.copy(title = "Avengers"), 5))
    }

    @Test fun onlyTheFilmsOfTheRightKind() {
        assertEquals(FilmPage("Film", 188, 2026), readDisneyFilm(page("Film", "2026, 3 h 8 min, Animation, Action et aventure")))
        assertNull("prises de vues réelles", readDisneyFilm(page("Avengers", "2026, 3 h 8 min, Super-héros, Action et aventure")))
        assertNull("un documentaire", readDisneyFilm(page("Terre", "6+, 2007, 1 h 39 min, Documentaire, Animaux et nature")))
        assertNull("une série", readDisneyFilm(page("Bleach", "14+, 2004 – 2011, 16 saisons, Action et aventure, Animation", ScreenNode("Saison 1", null, "seasonPickerText"))))
        assertEquals(listOf(104, 104, 60, 26, null, null), listOf("1h 44m", "1 時間 44 分", "1 h", "26 Min.", "16 saisons", "").map(::filmMinutes))
        assertEquals("Netflix, une langue après l'autre", List(5) { 125 }, listOf("2 Std. 5 Min.", "2\u00a0h 5\u00a0min", "2h 5m", "2 g. 5 min", "2\uFEFF時\uFEFF間\uFEFF5\uFEFF分").map(::filmMinutes))
    }
}
