package app.synckai.android.core.detection

import org.junit.Assert.assertTrue
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import org.junit.Assert.*
import org.junit.Test

class NetflixDetectorTest {
    private val page = listOf(
        ScreenNode("Fool Night", "Fool Night"), ScreenNode("Reprendre", "Reprendre Lycoris rouge"),
        ScreenNode("S1 : E1 \"Lycoris rouge\"", "Saison 1, épisode 1, Lycoris rouge"), ScreenNode("12 Épisodes"),
        ScreenNode("Fool Night", "Fool Night"), ScreenNode("1. Lycoris rouge", null, "episode_row_title"), ScreenNode("2. Autre titre"),
    )
    private val lycoris = Playback("Lycoris rouge", "S1 : E1 - Lycoris rouge", true)
    private fun netflixPage(series: String, vararg rows: String) =
        listOf(ScreenNode(series, series), ScreenNode(series, series)) + rows.map { ScreenNode(it) }
    private val netflixHome = listOf(ScreenNode("Accueil"), ScreenNode("Rechercher"), ScreenNode(null, "Afficher les infos pour Frieren"), ScreenNode(null, "Regarder Fool Night, il reste 23 minutes"))
    private val empty = Playback(null, null, true)
    /** Page relevée le 2026-12-26 : le titre n'est répété que si le bouton de saison porte le même nom. */
    private fun sao(season: String) = listOf(ScreenNode(null, "Lire l'aperçu"), ScreenNode("Sword Art Online", "Sword Art Online"), ScreenNode("2019"), ScreenNode(null, "CLASSÉ 16"),
        ScreenNode("4 Saisons", "4 Saisons"), ScreenNode("Reprendre", "Reprendre Les massifs lointains"), ScreenNode("S3 : E3 \"Les massifs lointains\"", "Saison 3, épisode 3, Les massifs lointains"),
        ScreenNode("Ma liste", "Ma liste"), ScreenNode(season, season), ScreenNode("1. Le monde de l'épée"), ScreenNode(null, "Naviguer vers le haut"))
    private val massifs = Playback("Les massifs lointains", "S3 : E3 - Les massifs lointains", true)
    private val alicization = listOf(ScreenNode("Épisodes"), ScreenNode("Titres similaires"), ScreenNode("Sword Art Online: Alicization", "Sword Art Online: Alicization"),
        ScreenNode("1. Underworld"), ScreenNode("2. L'arbre du démon"), ScreenNode("3. Les massifs lointains"))

    @Test fun netflixPageThenPlayback() {
        val d = NetflixDetector(); d.onScreen(page, 0)
        assertEquals(Verdict.Sure("Fool Night", Episode(1, 1, "Lycoris rouge"), Reason.SERIES_PAGE), d.onPlayback(lycoris, 0))
    }

    @Test fun netflixOtherEpisodeOfTheList() {
        val d = NetflixDetector(); d.onScreen(page, 0)
        assertEquals("Fool Night", sure(d.onPlayback(Playback("Autre titre", "S1 : E2 - Autre titre", true), 0)).series)
    }

    private fun filmPage(title: String, vararg more: String) = listOf(ScreenNode(title, title), ScreenNode("2001"), ScreenNode(null, "CLASSÉ 10")) + more.map { ScreenNode(it, it) } + ScreenNode("Lecture", "Regarder $title") + ScreenNode("Titres similaires")
    private val chihiro = Playback("Le Voyage de Chihiro", null, true, positionMs = 0, durationMs = 2 * 3_600_000L + 4 * 60_000 + 59_000)

    /** Relevé sur le téléphone le 2026-12-28. */
    @Test fun netflixFilm() {
        val d = NetflixDetector()
        assertTrue("page jamais vue", d.onPlayback(chihiro, 0) is Verdict.Unknown)
        d.onScreen(filmPage("Le Voyage de Chihiro", "2 h 5 min"), 1)
        val film = Verdict.Sure("Le Voyage de Chihiro", Episode(null, 1, null, film = true, year = 2001), Reason.SERIES_PAGE)
        assertEquals(film, d.onPlayback(chihiro, 2))
        assertTrue("une bande-annonce", d.onPlayback(chihiro.copy(durationMs = 90_000), 3) is Verdict.Unknown)
        assertTrue("l'épisode 2 d'une série ne le suit pas", d.onPlayback(Playback("X", "E2 - X", true, durationMs = 1_400_000), 4) is Verdict.Unknown)
        val restarted = NetflixDetector().also { it.restore(Trace(film.series, film.episode)) }
        assertEquals("après un redémarrage", film, restarted.onPlayback(chihiro, 0))
    }

    @Test fun netflixSeriesPageIsNotAFilm() {
        assertNull(readNetflixFilm(filmPage("DANDADAN", "2 Saisons")))
        assertNull("la durée d'un épisode", readNetflixFilm(filmPage("DANDADAN", "2 Saisons") + listOf(ScreenNode("1. Serait-ce une romance qui commence ?"), ScreenNode("24 min"))))
        val d = NetflixDetector(); d.onScreen(page, 0); d.onScreen(filmPage("Bubble", "1 h 40 min"), 1)
        assertTrue("l'autre page est quittée", d.onPlayback(lycoris, 2) is Verdict.Unknown)
    }

    @Test fun netflixTap() {
        val d = NetflixDetector(); d.onTap("Regarder Fool Night, il reste 23 minutes", 1_000)
        assertEquals("Fool Night", sure(d.onPlayback(lycoris, 5_000)).series)
        // « Pourquoi ? » dit d'où vient la série : le redémarrage ne doit pas changer la réponse
        val restarted = NetflixDetector().also { it.restore(d.trace()!!) }
        assertEquals(Reason.TAPPED_CARD, restarted.onPlayback(lycoris, 0).reason)
    }

    @Test fun netflixOldTapIsNotAProof() {
        val d = NetflixDetector(); d.onTap("Regarder Fool Night, il reste 23 minutes", 0)
        assertTrue(d.onPlayback(lycoris, TAP_WINDOW_MS + 1) is Verdict.Unknown)
    }

    @Test fun netflixPageOfAnotherSeriesIsNotAProof() {
        val d = NetflixDetector(); d.onScreen(page, 0)
        assertTrue(d.onPlayback(Playback("La fin de l'aventure", "S1 : E1 - La fin de l'aventure", true), 0) is Verdict.Unknown)
    }

    @Test fun netflixAutoplay() {
        val d = NetflixDetector(); d.onTap("Regarder Fool Night, il reste 23 minutes", 0); d.onPlayback(lycoris, 0)
        val next = Playback("X", "S1 : E2 - X", true)
        assertEquals("Fool Night", sure(d.onPlayback(next, 2_000_000)).series)
        assertTrue(d.onPlayback(Playback("Y", "S1 : E9 - Y", true), 4_000_000) is Verdict.Unknown)
    }

    @Test fun netflixAnotherTapBreaksTheChain() {
        val d = NetflixDetector(); d.onScreen(page, 0); d.onPlayback(lycoris, 0)
        d.onTap("Regarder Frieren, il reste 5 minutes", 100_000)
        assertEquals("Frieren", sure(d.onPlayback(Playback("Z", "S1 : E2 - Z", true), 101_000)).series)
        d.onTap("Regarder Alice in Borderland", 200_000)
        assertTrue(d.onPlayback(Playback("Q", "S1 : E3 - Q", true), 300_000) is Verdict.Unknown)
    }

    /** Autre série ouverte par sa page après la première : le numéro suivant ne prouve rien. */
    @Test fun netflixAnotherPageBreaksTheChain() {
        val d = NetflixDetector(); d.onScreen(page, 0); d.onPlayback(lycoris, 0)
        d.onScreen(listOf(ScreenNode("Frieren", "Frieren"), ScreenNode("Frieren", "Frieren"), ScreenNode("1. Début")), 0)
        assertTrue(d.onPlayback(Playback("Z", "S1 : E2 - Z", true), 0) is Verdict.Unknown)
    }

    /** La session annonce encore l'épisode précédent juste après l'appui. */
    @Test fun netflixLatePlayback() {
        val d = NetflixDetector(); d.onScreen(page, 0); d.onPlayback(lycoris, 0)
        d.onTap("Regarder Frieren, il reste 5 minutes", 1_000)
        val late = d.onPlayback(lycoris, 1_500)
        assertFalse(late is Verdict.Sure && late.series == "Frieren")
        assertEquals("Frieren", sure(d.onPlayback(Playback("Z", "S1 : E4 - Z", true), 3_000)).series)
    }

    @Test fun netflixAmbiguousTitle() {
        assertNull(readNetflixPage(page + listOf(ScreenNode("Pub", "Pub"), ScreenNode("Pub", "Pub"))))
    }

    /** Journal du 2026-12-26 : « Regarder Lycoris rouge » touché dans la liste nomme un épisode, pas une série. */
    @Test fun netflixTapOnAnEpisode() {
        val d = NetflixDetector(); d.onScreen(netflixPage("Fool Night", "S1 : E1 \"Lycoris rouge\""), 0)
        d.onTap("Regarder Lycoris rouge", 19_000); d.onPlayback(empty, 19_100)
        assertEquals("Fool Night", sure(d.onPlayback(lycoris, 19_200)).series)
        d.onPlayback(empty, 37_000)
        val second = Playback("Baie de saphir", "S1 : E2 - Baie de saphir", true)
        assertEquals("suivant, moins de 30 s après l'appui", "Fool Night", sure(d.onPlayback(second, 38_000)).series)
        d.onTap("Regarder Baie de saphir", 52_000); d.onPlayback(empty, 52_100)
        assertEquals("même épisode relancé", "Fool Night", sure(d.onPlayback(second, 52_200)).series)
        assertEquals("Fool Night", sure(d.onPlayback(Playback("Liriope", "S1 : E3 - Liriope", true), 74_000)).series)
    }

    /** Épisode touché dont la ligne n'a pas été lue : le titre annoncé suffit à le reconnaître. */
    @Test fun netflixTapOnAnUnreadRow() {
        val d = NetflixDetector(); d.onScreen(netflixPage("Fool Night", "S1 : E1 \"Lycoris rouge\""), 0)
        d.onTap("Regarder Liriope", 1_000)
        assertEquals("Fool Night", sure(d.onPlayback(Playback("Liriope", "S1 : E3 - Liriope", true), 2_000)).series)
        val home = NetflixDetector(); home.onScreen(netflixPage("Fool Night", "1. Lycoris rouge"), 0); home.onScreen(netflixHome, 1_000)
        home.onTap("Regarder Liriope", 2_000)
        assertTrue("page quittée", home.onPlayback(Playback("Liriope", "S1 : E3 - Liriope", true), 3_000) is Verdict.Unknown)
    }

    /** Liste défilée, titre de la série hors de l'écran, sans appui signalé. */
    @Test fun netflixScrolledList() {
        val hare = Playback("Le lièvre et la tortue", "S1 : E5 - Le lièvre et la tortue", true)
        val rows = listOf(ScreenNode("5. Le lièvre et la tortue"), ScreenNode("6. Les Kagemori"))
        val d = NetflixDetector(); d.onScreen(netflixPage("Daemons of the Shadow Realm", "1. Asa"), 0); d.onScreen(rows, 1_000)
        assertEquals("Daemons of the Shadow Realm", sure(d.onPlayback(hare, 2_000)).series)
        assertEquals(6, sure(d.onPlayback(Playback("Les Kagemori", "S1 : E6 - Les Kagemori", true), 3_000)).episode.number)
        val home = NetflixDetector(); home.onScreen(netflixPage("Autre", "1. Asa"), 0); home.onScreen(netflixHome, 1_000); home.onScreen(rows, 2_000)
        assertTrue("accueil entre-temps", home.onPlayback(hare, 3_000) is Verdict.Unknown)
    }

    /** Vignette de l'accueil touchée pour reprendre l'épisode que la session venait de quitter. */
    @Test fun netflixSameEpisodeFromHome() {
        val d = NetflixDetector(); d.onPlayback(lycoris, 0); d.onPlayback(empty, 1_000)
        d.onTap("Regarder Fool Night, il reste 5 minutes", 1_100)
        assertEquals("Fool Night", sure(d.onPlayback(lycoris, 1_200)).series)
    }

    @Test fun netflixNamedSeason() {
        for (season in listOf("Sword Art Online", "Alicization", "Saison 3")) {
            val seen = readNetflixPage(sao(season))
            assertEquals(season, "Sword Art Online", seen?.series)
            assertEquals(2, seen!!.episodes.size)
        }
        assertNull("titre défilé", readNetflixPage(sao("Alicization").drop(2)))
    }

    /** Le haut de la page, relu après la liste, n'efface pas les lignes déjà lues. */
    @Test fun netflixTopOfThePageKeepsTheRows() {
        val top = netflixPage("Sword Art Online", "S1 : E1 \"Le monde de l'épée\"")
        val d = NetflixDetector(); d.onScreen(top, 0); d.onScreen(alicization, 1_000); d.onScreen(top, 2_000)
        assertEquals("Sword Art Online", sure(d.onPlayback(massifs, 3_000)).series)
        d.onScreen(netflixPage("Frieren", "1. Début"), 4_000)
        assertFalse("autre série", d.memory!!.contains("Sword"))
    }

    /** Relevé le 2026-12-28, version 9.96 : une vignette n'a plus que son titre, et la barre du bas est aussi sur la page d'une série. */
    @Test fun netflixHomeInEveryLanguage() {
        val card = ScreenNode(null, "Emily in Paris", "BackgroundImage")
        for (home in listOf("Accueil", "Home", "Startseite", "Inicio", "Início", "Strona główna", "ホ\uFEFFー\uFEFFム")) {
            assertTrue(home, leavesNetflixPage(listOf(ScreenNode(home, home), card)))
            assertFalse("page d'une série", leavesNetflixPage(listOf(ScreenNode(home, home), ScreenNode("1. Début"), card)))
        }
        assertFalse("titres similaires d'une série", leavesNetflixPage(listOf(ScreenNode("Home", "Home"), ScreenNode(null, "More Like This"), card)))
    }

    /** Page et session relevées en anglais le 2026-12-28. */
    @Test fun netflixInEnglish() {
        val love = "That's How Love Starts, Ya Know!"
        val d = NetflixDetector()
        d.onScreen(listOf(ScreenNode("DAN DA DAN", "DAN DA DAN"), ScreenNode("2025"), ScreenNode(null, "RATED 16"), ScreenNode("2 Seasons", "2 Seasons"), ScreenNode("Resume", "Resume $love"),
            ScreenNode("Download S1:E1"), ScreenNode(null, "More Like This"), ScreenNode("Season 1", "Season 1"), ScreenNode("1. $love"), ScreenNode("24m"), ScreenNode("Home", "Home")), 0)
        assertEquals(Verdict.Sure("DAN DA DAN", Episode(1, 1, love), Reason.SERIES_PAGE), d.onPlayback(Playback(love, "S1:E1 - $love", true), 1))
        d.onScreen(listOf(ScreenNode("Spirited Away", "Spirited Away"), ScreenNode("2001"), ScreenNode(null, "RATED 9"), ScreenNode("2h 5m", "2 hours 5 minutes"), ScreenNode("Play", "Play Spirited Away"), ScreenNode("Home", "Home")), 2)
        assertTrue(sure(d.onPlayback(Playback("Spirited Away", null, true, durationMs = 7_500_000), 3)).episode.film)
    }

    /** Saison en cours de chargement : des vignettes d'épisodes sans leur ligne ne sont pas l'accueil. */
    @Test fun netflixEpisodeCardsAreNotTheHome() {
        val d = NetflixDetector(); d.onScreen(netflixPage("Sword Art Online", "1. Le monde de l'épée"), 0); d.onScreen(alicization, 1_000)
        d.onScreen(listOf(ScreenNode("Épisodes"), ScreenNode("Titres similaires"), ScreenNode(null, "Regarder Underworld")), 2_000)
        assertEquals("Sword Art Online", sure(d.onPlayback(massifs, 3_000)).series)
        d.onScreen(netflixHome, 4_000)
        assertNull(d.memory)
    }

    /** Journal du 2026-12-26, 20:19:00 : mémoire vidée une seconde après le début de S1E1, puis retour sur la liste défilée. */
    @Test fun netflixPlayerKeepsThePage() {
        val d = NetflixDetector(); d.onScreen(netflixPage("Sword Art Online", "1. Le monde de l'épée"), 0)
        d.onPlayback(Playback("Le monde de l'épée", "S1 : E1 - Le monde de l'épée", true), 1_000)
        d.onScreen(listOf(ScreenNode(null, "Regarder Le monde de l'épée")), 2_000)
        d.onScreen(alicization, 100_000); d.onPlayback(empty, 160_000)
        assertEquals("Sword Art Online", sure(d.onPlayback(massifs, 161_000)).series)
    }

    /** Série d'une seule saison, essai du 2026-12-26 : aucun numéro de saison n'est connu. */
    @Test fun netflixAutoplayWithoutSeason() {
        val d = NetflixDetector(); d.onScreen(netflixPage("Fullmetal Alchemist: Brotherhood", "1. L’Alchimiste Fullmetal"), 0)
        assertEquals(1, sure(d.onPlayback(Playback("L’Alchimiste Fullmetal", null, true), 0)).episode.number)
        assertEquals("Fullmetal Alchemist: Brotherhood", sure(d.onPlayback(Playback("Le jour du début", "E2 - Le jour du début", true), 1_000)).series)
        assertTrue(d.onPlayback(Playback("Autre", "E9 - Autre", true), 2_000) is Verdict.Unknown)
    }

    /** Le numéro suivant ne prouve la série que juste après la fin de l'épisode précédent. */
    @Test fun netflixNextNumberOfAnotherSeries() {
        fun after(position: Long, now: Long): Verdict {
            val d = NetflixDetector()
            d.onScreen(netflixPage("Fool Night", "1. Un"), 0)
            assertTrue(d.onPlayback(Playback("Un", "S1 : E1 - Un", false, positionMs = position, durationMs = 1_400_000), 0) is Verdict.Sure)
            return d.onPlayback(Playback("Autre", "S1 : E2 - Autre", true), now)
        }
        assertTrue(after(1_300_000, 5_000) is Verdict.Sure)
        assertTrue("arrêté au milieu", after(600_000, 5_000) is Verdict.Proposed)
        assertTrue("le lendemain", after(1_300_000, 86_400_000) is Verdict.Proposed)
    }

    private fun numbered(durationMs: Long) = Playback("Épisode 1", "S1 : E1 - Épisode 1", true, durationMs = durationMs)

    /** Audit du 2026-12-27 : la page d'une série parcourue après coup ne prouve pas un « Épisode 1 ». */
    @Test fun netflixSharedTitleIsNotAProof() {
        val d = NetflixDetector(); d.onPlayback(numbered(1_400_000), 0)
        d.onScreen(netflixPage("Autre série", "1. Épisode 1"), 5_000_000)
        assertEquals("Autre série", (d.onPlayback(numbered(1_400_000), 5_000_000) as Verdict.Proposed).series)
    }

    /** Lancé depuis la page, il reste reconnu, même après une longue pause ; une autre durée est une autre série. */
    @Test fun netflixSharedTitleFromItsPage() {
        val d = NetflixDetector(); d.onScreen(netflixPage("Fool Night", "1. Épisode 1"), 0)
        assertEquals("Fool Night", sure(d.onPlayback(numbered(1_400_000), 2_000)).series)
        d.onScreen(netflixPage("Fool Night", "1. Épisode 1"), 4_000_000)
        assertEquals("Fool Night", sure(d.onPlayback(numbered(1_400_000), 4_000_000)).series)
        assertTrue(d.onPlayback(numbered(1_500_000), 4_100_000) is Verdict.Proposed)
    }
}
