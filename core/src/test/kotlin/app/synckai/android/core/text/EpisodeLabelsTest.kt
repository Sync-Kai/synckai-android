package app.synckai.android.core.text

import app.synckai.android.core.model.Episode
import org.junit.Assert.*
import org.junit.Test

class EpisodeLabelsTest {
    @Test fun labels() {
        val expected = Episode(1, 1, "Lycoris rouge")
        assertEquals(expected, parseEpisodeLabel("S1 : E1 - Lycoris rouge"))
        assertEquals(expected, parseEpisodeLabel("S1 : E1 \"Lycoris rouge\""))
        assertEquals(expected, parseEpisodeLabel("Saison 1, épisode 1, Lycoris rouge"))
        assertEquals(Episode(1, 1, "Undead et Unluck"), parseEpisodeLabel("S1:E1 Undead et Unluck"))
        assertEquals(Episode(1, 1, "Undead et Unluck"), parseEpisodeLabel("Saison 1 Épisode 1 Undead et Unluck"))
        assertEquals(Episode(1, 1, "J'ai une petite amie !"), parseEpisodeLabel("S. 1 Ép. 1 J'ai une petite amie !"))
        assertEquals(Episode(1, 1, null), parseEpisodeLabel("S. 1 Ép. 1"))
        assertEquals(Episode(null, 179, "Yuno Grinberryall"), parseEpisodeLabel("E179 - Yuno Grinberryall"))
        assertEquals(Episode(1, 2, "Noren Mitsuoka"), parseEpisodeLabel("S1 E2 Noren Mitsuoka"))
        assertEquals(Episode(1, 2, null), parseEpisodeLabel("Season 1 Episode 2"))
        // Netflix, relevé le 2026-12-28 en allemand, espagnol et portugais, polonais, japonais
        assertEquals(Episode(1, 1, "So beginnt Liebe, weißt du!"), parseEpisodeLabel("St. 1: Flg. 1 – So beginnt Liebe, weißt du!"))
        assertEquals(Episode(2, 13, "Así nace el amor"), parseEpisodeLabel("T2:E13 - Así nace el amor"))
        assertEquals(Episode(1, 1, "Tak się rodzi miłość"), parseEpisodeLabel("S1:O1 - Tak się rodzi miłość"))
        assertEquals(Episode(1, 12, "恋"), parseEpisodeLabel("シ\uFEFFー\uFEFFズ\uFEFFン\uFEFF1-12: 恋"))
        for (button in listOf("St. 1: Flg. 1 herunterladen", "シーズン1-1をダウンロード", "Descargar T1:E1")) assertNull(button, parseEpisodeLabel(button))
        for (other in listOf("Fool Night", "Saison 1", "S1", "Extras", "E", "12 Épisodes", "Season 1", null)) assertNull(other, parseEpisodeLabel(other))
    }
}
