package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import org.junit.Assert.*
import org.junit.Test

class CrunchyrollDetectorTest {
    private fun crunchyScreen(series: String, label: String) = listOf(ScreenNode(series, null, "show_title"), ScreenNode(label, null, "asset_title"))
    /** Visionnages du 2026-12-26 : 179 à 183 enchaînés en plein écran, numéro relu au 183. */
    private fun chain(vararg titles: String): PlatformDetector {
        val d = CrunchyrollDetector()
        d.onPlayback(Playback(titles[0], null, true), 0); d.onScreen(crunchyScreen("Black Clover", "E179 - ${titles[0]}"), 0)
        titles.forEachIndexed { i, title ->
            // La file n'annonce le suivant qu'une seconde après le début
            d.onPlayback(Playback(title, null, true), 0); d.onPlayback(Playback(title, null, true, titles.getOrNull(i + 1)), 0)
        }
        return d
    }

    @Test fun crunchyroll() {
        val d = CrunchyrollDetector()
        val s = Playback("Yuno Grinberryall", null, true)
        assertTrue(d.onPlayback(s, 0) is Verdict.Unknown)
        d.onScreen(listOf(ScreenNode("Black Clover", null, "show_title"), ScreenNode("E179 - Yuno Grinberryall", null, "asset_title")), 0)
        assertEquals(Verdict.Sure("Black Clover", Episode(null, 179, "Yuno Grinberryall"), Reason.PLAYER_SCREEN), d.onPlayback(s, 0))
        assertTrue(d.onPlayback(Playback("La lame des dépourvus", null, true), 0) is Verdict.Unknown)
    }

    @Test fun crunchyrollChain() {
        val d = chain("Yuno Grinberryall", "La lame des dépourvus", "Partenaires")
        assertEquals(Verdict.Proposed("Black Clover", Episode(null, 181, "Partenaires"), Reason.QUEUE_CHAIN), d.onPlayback(Playback("Partenaires", null, true), 0))
        assertEquals(emptyList<Verdict.Sure>(), d.takeConfirmed())
    }

    @Test fun crunchyrollChainConfirmedByTheScreen() {
        val d = chain("Yuno Grinberryall", "La lame des dépourvus", "Partenaires")
        d.onScreen(crunchyScreen("Black Clover", "E181 - Partenaires"), 0)
        assertEquals(181, sure(d.onPlayback(Playback("Partenaires", null, true), 0)).episode.number)
        assertEquals(listOf(Verdict.Sure("Black Clover", Episode(null, 180, "La lame des dépourvus"), Reason.CHECKED_CHAIN)), d.takeConfirmed())
        assertEquals("une seule fois", emptyList<Verdict.Sure>(), d.takeConfirmed())
    }

    @Test fun crunchyrollChainContradicted() {
        for ((series, label) in listOf("Black Clover" to "E1 - Partenaires", "Autre" to "E181 - Partenaires")) {
            val d = chain("Yuno Grinberryall", "La lame des dépourvus", "Partenaires")
            d.onScreen(crunchyScreen(series, label), 0)
            assertEquals(series, sure(d.onPlayback(Playback("Partenaires", null, true), 0)).series)
            assertEquals(label, emptyList<Verdict.Sure>(), d.takeConfirmed())
        }
    }

    @Test fun crunchyrollOtherEpisodeBreaksTheChain() {
        val d = chain("Yuno Grinberryall", "La lame des dépourvus")
        assertTrue(d.onPlayback(Playback("Choix tabou", null, true), 0) is Verdict.Unknown)
        assertTrue(d.onPlayback(Playback("Choix tabou", null, true, "Duel de titans"), 0) is Verdict.Unknown)
        assertTrue(d.onPlayback(Playback("Duel de titans", null, true), 0) is Verdict.Unknown)
    }

    /** Relevé en anglais le 2026-12-27 : l'apostrophe de la session peut différer de celle de l'écran. */
    @Test fun crunchyrollInEnglish() {
        val d = CrunchyrollDetector()
        d.onScreen(crunchyScreen("Berserk of Gluttony", "E3 - Roxy's Inspection"), 0)
        assertEquals(3, sure(d.onPlayback(Playback("Roxy’s Inspection", null, true), 0)).episode.number)
    }

    /** « Prologue » existe dans bien des séries : l'écran d'hier ne prouve rien aujourd'hui. */
    @Test fun crunchyrollSameTitleInAnotherSeries() {
        val d = CrunchyrollDetector()
        d.onScreen(crunchyScreen("Série A", "E1 - Prologue"), 0)
        assertTrue(d.onPlayback(Playback("Prologue", null, true), 0) is Verdict.Sure)
        d.onPlayback(Playback("Autre titre", null, true), 1_000)
        assertTrue(d.onPlayback(Playback("Prologue", null, true), 86_400_000) is Verdict.Unknown)
    }

    /** Relevé du 2026-12-28 : série, épisode et session ont le même titre. */
    @Test fun crunchyrollFilm() {
        val reze = "CHAINSAW MAN – LE FILM : L'ARC DE REZE"
        val d = CrunchyrollDetector()
        assertTrue(d.onPlayback(Playback(reze, null, true, "Un autre anime"), 0) is Verdict.Unknown)
        d.onScreen(crunchyScreen(reze, reze), 1)
        assertEquals(Verdict.Sure(reze, Episode(null, 1, reze, film = true), Reason.PLAYER_SCREEN), d.onPlayback(Playback(reze, null, true, "Un autre anime"), 2))
        assertTrue("ce qui suit n'est pas son épisode 2", d.onPlayback(Playback("Un autre anime", null, true), 3) is Verdict.Unknown)
        d.onScreen(crunchyScreen("Série A", "Bande-annonce"), 4)
        assertTrue("sans numéro, un autre titre ne dit rien", d.onPlayback(Playback("Bande-annonce", null, true), 5) is Verdict.Unknown)
    }
}
