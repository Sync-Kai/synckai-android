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

    private val slime = "Moi, quand je me réincarne en Slime"
    private fun PlatformDetector.untitled(position: Long, at: Long, duration: Long = 1_440_000) =
        onPlayback(Playback(null, null, true, positionMs = position, positionAt = at, durationMs = duration), at)
    private fun downloaded(label: String, at: Long = 1_000) = CrunchyrollDetector().also { d ->
        d.onSession()
        assertEquals(Reason.EMPTY_SESSION, d.untitled(0, 0).reason)
        d.onScreen(crunchyScreen(slime, label), at)
    }

    /** Relevé du 2026-12-30 : la session d'un épisode téléchargé n'a ni titre ni série, le lecteur s'ouvre à la verticale. */
    @Test fun crunchyrollDownloadedEpisode() {
        val d = downloaded("E2 - Le donjon évolue")
        val second = Verdict.Sure(slime, Episode(null, 2, "Le donjon évolue"), Reason.PLAYER_SCREEN)
        assertEquals(second, d.untitled(1_000, 1_000))
        // Plein écran, commandes masquées : aucun texte
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo", "player_artwork_image")), 60_000)
        assertEquals(second, d.untitled(60_000, 60_000))
        assertNull("sans titre, rien ne le retrouverait après un redémarrage", d.trace())
    }

    /** « Épisode suivant » : même session, position à 0, puis le titre change à l'écran. */
    @Test fun crunchyrollNextDownloadedEpisode() {
        val d = downloaded("E2 - Le donjon évolue")
        d.untitled(900_000, 900_000)
        assertEquals("en plein écran, rien ne dit lequel", Reason.EMPTY_SESSION, d.untitled(0, 901_000).reason)
        d.onScreen(crunchyScreen(slime, "E2 - Le donjon évolue"), 901_200)
        assertEquals("l'écran n'a pas encore changé", Reason.EMPTY_SESSION, d.untitled(200, 901_200).reason)
        d.onScreen(crunchyScreen(slime, "E3 - Autre titre"), 902_000)
        assertEquals(3, sure(d.untitled(1_000, 902_000)).episode.number)
    }

    /** Revenu au début du même épisode. */
    @Test fun crunchyrollDownloadedEpisodeFromTheStart() {
        val d = downloaded("E2 - Le donjon évolue")
        d.untitled(900_000, 900_000)
        d.untitled(0, 901_000)
        d.onScreen(crunchyScreen(slime, "E2 - Le donjon évolue"), 910_000)
        assertEquals(2, sure(d.untitled(9_000, 910_000)).episode.number)
    }

    /** Une autre session reprend où l'épisode avait été laissé : l'écran d'avant ne prouve rien. */
    @Test fun crunchyrollAnotherDownloadedEpisode() {
        val d = downloaded("E2 - Le donjon évolue")
        d.untitled(100_000, 100_000)
        d.onSession()
        assertEquals(Reason.EMPTY_SESSION, d.untitled(291_000, 200_000).reason)
        val other = downloaded("E2 - Le donjon évolue")
        other.untitled(100_000, 100_000)
        assertEquals("une autre durée", Reason.EMPTY_SESSION, other.untitled(101_000, 101_000, 1_430_000).reason)
    }

    /** Un épisode diffusé, puis un téléchargé : ni la file ni l'écran du premier ne servent au second. */
    @Test fun crunchyrollDownloadedAfterStreamed() {
        val d = chain("Yuno Grinberryall", "La lame des dépourvus")
        d.onSession()
        assertEquals(Reason.EMPTY_SESSION, d.untitled(0, 0).reason)
        d.onScreen(crunchyScreen(slime, "E2 - Le donjon évolue"), 1_000)
        assertEquals(2, sure(d.untitled(1_000, 1_000)).episode.number)
        assertTrue(d.onPlayback(Playback("Partenaires", null, true), 2_000) is Verdict.Unknown)
    }

    /** Le titre d'une diffusion arrive parfois après sa session : la file n'est pas perdue. */
    @Test fun crunchyrollLateTitleKeepsTheChain() {
        val d = chain("Yuno Grinberryall", "La lame des dépourvus")
        d.onPlayback(Playback("La lame des dépourvus", null, true, "Partenaires"), 0)
        d.untitled(0, 1_000)
        assertEquals(Reason.QUEUE_CHAIN, d.onPlayback(Playback("Partenaires", null, true), 2_000).reason)
    }
}
