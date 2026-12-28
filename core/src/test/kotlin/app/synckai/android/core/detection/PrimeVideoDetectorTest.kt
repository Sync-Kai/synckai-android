package app.synckai.android.core.detection

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Playback
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.ScreenNode
import app.synckai.android.core.model.Verdict
import org.junit.Assert.*
import org.junit.Test

/** Lecteur ou page, dans l'ordre où le détecteur les cherche. */
private fun readPrime(nodes: List<ScreenNode>): Any? = readPrimePlayer(nodes) ?: if (isPrimePlayer(nodes)) null else readPrimePage(nodes)

class PrimeVideoDetectorTest {
    private val portrait = listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("X-Ray"))
    private fun at(n: Int) = tougen.map { if (it.text == "Reprendre S. 1 Ép. 1") ScreenNode("Reprendre S. 1 Ép. $n") else it }
    /** Page relevée le 2026-12-25 : « Saison 1 » précède le nombre d'épisodes, et non le titre. */
    private val tougen = listOf(
        ScreenNode("TOUGEN ANKI"), ScreenNode(null, "Prime Video"), ScreenNode(null, "Inclus avec Amazon Prime"), ScreenNode("Inclus avec Amazon Prime"),
        ScreenNode("Reprendre S. 1 Ép. 1"), ScreenNode("23 min restante(s)"), ScreenNode("Télécharger l'épisode 1"), ScreenNode("16+"), ScreenNode("Anime"),
        ScreenNode("Saison 1"), ScreenNode("(24 Épisodes)"), ScreenNode("Télécharger S. 1"), ScreenNode("1. Sang d'Oni"), ScreenNode("24 min"), ScreenNode(null, "Back"),
    )
    /** Relevés du 2026-12-25, 21 h 48. */
    private fun dxd(button: String) = listOf(ScreenNode("High School DXD"), ScreenNode(null, "Prime Video"), ScreenNode(null, "Inclus avec Amazon Prime"),
        ScreenNode("Inclus avec Amazon Prime"), ScreenNode(button), ScreenNode("High School DxD"), ScreenNode("(12 Épisodes)"), ScreenNode(null, "Back"))
    private fun controls(label: String, bar: String) = listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode(null, bar), ScreenNode("X-Ray"), ScreenNode("TOUGEN ANKI"), ScreenNode(label))

    @Test fun primeHomeCardIsNotThePlayer() {
        assertNull(readPrime(listOf(ScreenNode("High School DXD"), ScreenNode("S. 1 Ép. 3 Titre"))))
    }

    /** Relevé le 2026-12-28 : la page annonce 1 h 40, le lecteur compte 1 h 45. */
    private fun jujutsu(vararg button: String) = listOf(ScreenNode("JUJUTSU KAISEN 0"), ScreenNode(null, "Prime Video"), ScreenNode(null, "Inclus avec Amazon Prime"), ScreenNode("Inclus avec Amazon Prime")) +
        button.map { ScreenNode(it) } + listOf("Télécharger", "16+", "Anime", "Action", "Fantastique", "Sortie", "2022", "Durée", "1 h 40 min", "Détails", "Contenu associé").map { ScreenNode(it) } +
        listOf(ScreenNode(null, "Jujutsu Kaisen: Saison 1. Prime Video"), ScreenNode(null, "Rechercher"), ScreenNode(null, "Back"))
    private fun filmBar(left: String) = ScreenNode(null, "Barre de progression du lecteur. À 29 secondes. Il reste $left")

    @Test fun primeFilm() {
        val whole = "1 heure, 45 minutes, 5 secondes"
        val vertical = listOf(ScreenNode(null, "Lecteur vidéo"), filmBar(whole), ScreenNode("X-Ray"), ScreenNode("En cours de lecture"), ScreenNode("JUJUTSU KAISEN 0", "JUJUTSU KAISEN 0"))
        val horizontal = listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("JUJUTSU KAISEN 0"), ScreenNode("00:34"), ScreenNode("- 1:44:29"), filmBar(whole), ScreenNode("X-Ray"))
        val film = Verdict.Sure("JUJUTSU KAISEN 0", Episode(null, 1, null, film = true, year = 2022), Reason.PLAYER_SCREEN)
        val s = Playback(null, null, true)
        for (screen in listOf(vertical, horizontal)) for (page in listOf(jujutsu("Lecture"), jujutsu("Reprendre", "1 h 44 min restante(s)"))) {
            val d = PrimeVideoDetector()
            d.onScreen(screen, 0)
            assertTrue("page jamais vue", d.onPlayback(s, 0) is Verdict.Unknown)
            d.onScreen(page, 1_000)
            assertEquals("JUJUTSU KAISEN 0", d.animeSeries)
            d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo")), 2_000)
            assertTrue("commandes pas encore lues", d.onPlayback(s, 2_000) is Verdict.Unknown)
            d.onScreen(screen, 3_000)
            assertEquals(film, d.onPlayback(s, 3_000))
            assertTrue(d.remainingMs(3_000)!! in 6_200_000..6_310_000)
            d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo")), 60_000)
            assertEquals("commandes cachées", film, d.onPlayback(s, 60_000))
            d.onScreen(page, 61_000)
            assertTrue("lecteur quitté", d.onPlayback(s.copy(playing = false), 61_000) is Verdict.Unknown)
        }
    }

    @Test fun primeTrailerAndOthersAreNotTheFilm() {
        val d = PrimeVideoDetector(); val s = Playback(null, null, true)
        d.onScreen(jujutsu("Lecture"), 0)
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("JUJUTSU KAISEN 0"), filmBar("1 minute, 31 secondes")), 1_000)
        assertTrue("bande-annonce", d.onPlayback(s, 1_000) is Verdict.Unknown)
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("Autre film"), filmBar("1 heure, 45 minutes, 5 secondes")), 2_000)
        assertTrue("autre titre", d.onPlayback(s, 2_000) is Verdict.Unknown)
        assertNull("un film d'un autre genre", readPrimeFilm(jujutsu("Lecture").filter { it.text != "Anime" }))
        assertNull("une série", readPrimeFilm(tougen + ScreenNode("1 h 40 min")))
    }

    @Test fun prime() {
        val d = PrimeVideoDetector(); val s = Playback(null, null, true)
        val page = listOf(ScreenNode("High School DXD"), ScreenNode(null, "Prime Video"), ScreenNode("Reprendre S. 1 Ép. 1"), ScreenNode("High School DxD"), ScreenNode("(12 Épisodes)"), ScreenNode("1. J'ai une petite amie !"), ScreenNode(null, "Back"))
        assertEquals("High School DXD", readPrimePage(page)!!.series)
        d.onScreen(page, 0)
        assertTrue(d.onPlayback(s, 0) is Verdict.Unknown)
        d.onScreen(listOf(ScreenNode("High School DXD"), ScreenNode("S. 1 Ép. 1 J'ai une petite amie !"), ScreenNode("00:35"), ScreenNode("- 23:08")), 0)
        assertEquals("High School DXD", sure(d.onPlayback(s, 0)).series)
    }

    /** Nouvelle lecture après un retour sur une page : le lecteur précédent ne compte plus. */
    @Test fun primeForgetsThePreviousPlayer() {
        val d = PrimeVideoDetector()
        d.onScreen(listOf(ScreenNode("High School DXD"), ScreenNode("S. 1 Ép. 1 J'ai une petite amie !"), ScreenNode("00:35"), ScreenNode("- 23:08")), 0)
        d.onScreen(listOf(ScreenNode("Autre"), ScreenNode("(3 Épisodes)")), 0)
        assertTrue(d.onPlayback(Playback(null, null, false), 0) is Verdict.Unknown)
    }

    /** Relevé sur le téléphone le 2026-12-28 : la session reste en lecture pendant que la page est rouverte derrière la fenêtre. */
    @Test fun primeFloatingWindow() {
        val s = Playback(null, null, true); val video = listOf(ScreenNode(null, "Lecteur vidéo"))
        fun floating() = PrimeVideoDetector().also { d ->
            d.onScreen(controls("S. 1 Ép. 6 Titre", "Il reste 20 minutes"), 0); d.onPlayback(s, 0); d.onScreen(at(6), 60_000)
        }
        val d = floating()
        assertEquals(6, sure(d.onPlayback(s, 61_000)).episode.number)
        assertEquals("le temps continue", 1_139_000L, d.remainingMs(61_000))
        assertTrue("après la fin, plus rien n'est sûr", d.onPlayback(s, 1_300_000) is Verdict.Unknown)
        assertEquals("lecteur fermé", Verdict.Unknown(null, Reason.OUTSIDE_PLAYER), floating().onPlayback(s.copy(playing = false), 61_000))
        val other = floating(); other.onScreen(video, 70_000)
        assertTrue("un autre épisode a pu être lancé", other.onPlayback(s, 71_000) is Verdict.Unknown)
        other.onScreen(controls("S. 1 Ép. 6 Titre", "Il reste 18 minutes"), 72_000)
        assertEquals(6, sure(other.onPlayback(s, 73_000)).episode.number)
        val unread = PrimeVideoDetector()
        unread.onScreen(listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("X-Ray"), ScreenNode("TOUGEN ANKI"), ScreenNode("S. 1 Ép. 6 Titre")), 0); unread.onPlayback(s, 0); unread.onScreen(at(6), 60_000)
        assertEquals("temps restant jamais lu : gardé, sans certitude", Verdict.Proposed("TOUGEN ANKI", Episode(1, 6, "Titre"), Reason.PLAYER_SCREEN), unread.onPlayback(s, 61_000))
        val credits = PrimeVideoDetector()
        credits.onScreen(controls("S. 1 Ép. 6 Titre", "Il reste 60 secondes") + ScreenNode("Épisode suivant: TOUGEN ANKI") + ScreenNode("S. 1 Ép. 7 Suite"), 0); credits.onScreen(at(6), 1_000)
        assertTrue("au générique, le suivant part sans prévenir", credits.onPlayback(s, 2_000) is Verdict.Unknown)
    }

    /** Lecteur sans commandes : l'épisode reste connu. Retour à l'accueil : il est oublié. */
    @Test fun primeKeepsTheEpisodeOnlyInsideThePlayer() {
        val d = PrimeVideoDetector(); val s = Playback(null, null, true)
        d.onScreen(listOf(ScreenNode("TOUGEN ANKI"), ScreenNode("S. 1 Ép. 1 Sang d'Oni"), ScreenNode("00:35"), ScreenNode("- 23:08")), 0)
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo")), 0)
        assertEquals("TOUGEN ANKI", sure(d.onPlayback(s, 0)).series)
        d.onScreen(listOf(ScreenNode("Accueil"), ScreenNode(null, "Regarder autre chose")), 0)
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("X-Ray")), 0)
        assertTrue(d.onPlayback(s, 0) is Verdict.Unknown)
    }

    /** À la verticale, Prime Video ne signale pas l'appui : seul le bouton, au retour, dit l'épisode. À confirmer. */
    @Test fun primePortraitProposal() {
        val s = Playback(null, null, true); val d = PrimeVideoDetector()
        d.onScreen(tougen, 0); d.onScreen(listOf(ScreenNode("3. Titre")), 0); d.onScreen(portrait, 0)
        assertTrue("en lecture", d.onPlayback(s, 0) is Verdict.Unknown)
        // Écran de transition relevé au retour du lecteur
        d.onScreen(listOf(ScreenNode(null, "Accueil")), 0); d.onScreen(at(3), 0)
        val expected = Verdict.Proposed("TOUGEN ANKI", Episode(1, 3, null), Reason.RESUME_BUTTON)
        assertEquals(expected, d.onPlayback(s, 0))
        d.onScreen(at(3), 0); assertEquals("page relue", expected, d.onPlayback(s, 0))
        d.onScreen(portrait, 0); assertTrue("autre lecture", d.onPlayback(s, 0) is Verdict.Unknown)
    }

    @Test fun primeNoProposalWithoutProof() {
        val s = Playback(null, null, true)
        val landscape = listOf(ScreenNode("TOUGEN ANKI"), ScreenNode("S. 1 Ép. 1 Sang d'Oni"), ScreenNode("00:35"), ScreenNode("- 23:08"))
        fun after(vararg screens: List<ScreenNode>) = PrimeVideoDetector().also { d -> screens.forEach { d.onScreen(it, 0) } }.onPlayback(s, 0)
        assertTrue("jamais lancé", after(at(3)) is Verdict.Unknown)
        assertTrue("lancé depuis l'accueil", after(listOf(ScreenNode("Accueil")), portrait, at(3)) is Verdict.Unknown)
        assertTrue("autre série", after(at(1), portrait, at(3).map { if (it.text == "TOUGEN ANKI") ScreenNode("Autre") else it }) is Verdict.Unknown)
        assertTrue("déjà reconnu à l'horizontale", after(at(1), portrait, landscape, at(1)) !is Verdict.Proposed)
    }

    @Test fun primePageWithSeasons() {
        val seen = readPrimePage(tougen)!!
        assertEquals("TOUGEN ANKI", seen.series)
        assertEquals(Episode(1, 1, null), seen.episode)
    }

    /** Le titre a défilé hors de l'écran : ni le badge ni la limite d'âge ne le remplacent. */
    @Test fun primeScrolledPageHasNoTitle() {
        for (hidden in 1..tougen.size) assertNull("$hidden", readPrime(tougen.drop(hidden)))
        assertNull(readPrime(listOf(ScreenNode("13+"), ScreenNode("12 Épisodes"))))
    }

    @Test fun primePageWithImageTitle() {
        val page = listOf(ScreenNode(null, "A Star Brighter Than the Sun"), ScreenNode(null, "Prime Video"), ScreenNode(null, "Inclus avec Amazon Prime"),
            ScreenNode("Inclus avec Amazon Prime"), ScreenNode("Reprendre l'épisode 5"), ScreenNode("23 min restante(s)"), ScreenNode(null, "Back"))
        assertEquals(PrimePage("A Star Brighter Than the Sun", Episode(null, 5, null), resumes = true), readPrime(page))
        for (hidden in 1..page.size) assertNull("$hidden", readPrime(page.drop(hidden)))
    }

    @Test fun primeHomeIsNotAPage() {
        for (first in listOf("Titres européens populaires", "NOUVEAU FILM"))
            assertNull(readPrime(listOf(ScreenNode(first), ScreenNode(null, "High School DXD. Prime Video"), ScreenNode("S. 1 Ép. 6"), ScreenNode("Reprendre S. 1 Ép. 6"), ScreenNode("12 Épisodes"))))
    }

    @Test fun primeXRayPanel() {
        val name = "High School DXD Season 1 Episode 5 Je vaincrai mon ex-petite amie !"
        val nodes = listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("X-Ray"), ScreenNode("En cours de lecture", "En cours de lecture"),
            ScreenNode(null, "$name.IMAGE"), ScreenNode("High School DXD", name), ScreenNode("Distribution", "Distribution"))
        assertEquals(PrimePlayer("High School DXD", Episode(1, 5, "Je vaincrai mon ex-petite amie !"), null), readPrime(nodes))
    }

    @Test fun primePortraitControls() {
        val seen = readPrime(controls("S. 1 Ép. 2 Il vous faudra", "Barre de progression du lecteur. À 39 secondes. Il reste 23 minutes, 22 secondes"))!!
        assertEquals(PrimePlayer("TOUGEN ANKI", Episode(1, 2, "Il vous faudra"), 1402), seen)
        assertNull("nom absent", readPrime(listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode("X-Ray"), ScreenNode("S. 1 Ép. 2 Titre"))))
    }

    @Test fun primeRemainingFormats() {
        fun left(bar: String) = readPrimePlayer(controls("S. 1 Ép. 2 T", bar))!!.remaining
        assertEquals(3725, left("À 1 minute. Il reste 1 heure, 2 minutes, 5 secondes"))
        assertEquals(3605, left("Il reste 1 heure, 5 secondes"))
        assertEquals(12, left("Il reste 12 secondes"))
        assertEquals(1388, readPrimePlayer(listOf(ScreenNode("A"), ScreenNode("S. 1 Ép. 1 T"), ScreenNode("00:35"), ScreenNode("- 23:08")))!!.remaining)
    }

    /** Enchaînement sans toucher l'écran : l'ancien épisode ne doit pas rester. */
    @Test fun primeAutoplay() {
        val d = PrimeVideoDetector(); val s = Playback(null, null, true)
        d.onScreen(controls("S. 1 Ép. 3 A", "Il reste 10 secondes"), 0)
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo")), 5_000)
        assertEquals(3, sure(d.onPlayback(s, 9_000)).episode.number)
        assertTrue(d.onPlayback(s, 11_000) is Verdict.Unknown)
        d.onScreen(controls("S. 1 Ép. 4 B", "Il reste 20 minutes"), 60_000)
        assertEquals(4, sure(d.onPlayback(s, 61_000)).episode.number)
    }

    /** Épisode terminé : le bouton montre déjà le suivant. */
    @Test fun primeFinishedEpisode() {
        val s = Playback(null, null, true)
        fun after(before: String, then: String) = PrimeVideoDetector().also { d -> listOf(dxd(before), portrait, dxd(then)).forEach { d.onScreen(it, 0) } }.onPlayback(s, 0)
        assertEquals(Verdict.Proposed("High School DXD", Episode(1, 5, null), Reason.FINISHED_BUTTON), after("Reprendre S. 1 Ép. 5", "Lire S. 1 Ép. 6"))
        assertTrue("bouton inchangé", after("Lire S. 1 Ép. 6", "Lire S. 1 Ép. 6") is Verdict.Unknown)
        assertTrue("nouvelle saison", after("Reprendre S. 1 Ép. 12", "Lire S. 2 Ép. 1") is Verdict.Unknown)
    }

    /** Carton relevé près de la fin, l'épisode 6 encore à l'écran. */
    @Test fun primeNextEpisodeCard() {
        val d = PrimeVideoDetector(); val s = Playback(null, null, true)
        val card = listOf(ScreenNode("Épisode suivant: TOUGEN ANKI"), ScreenNode("S. 1 Ép. 7 Suite"))
        d.onScreen(controls("S. 1 Ép. 6 Titre", "Il reste 60 secondes"), 0)
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo")) + card, 2_000)
        assertEquals(6, sure(d.onPlayback(s, 3_000)).episode.number)
        d.onScreen(controls("S. 1 Ép. 6 Titre", "Il reste 57 secondes") + card, 3_000)
        assertEquals(6, sure(d.onPlayback(s, 4_000)).episode.number)
        d.onScreen(listOf(ScreenNode(null, "Lecteur vidéo")), 11_000)
        assertEquals(Verdict.Proposed("TOUGEN ANKI", Episode(1, 7, "Suite"), Reason.ANNOUNCED_NEXT), d.onPlayback(s, 12_000))
        d.onScreen(controls("S. 1 Ép. 7 Suite", "Il reste 20 minutes"), 30_000)
        assertEquals(7, sure(d.onPlayback(s, 31_000)).episode.number)
    }

    @Test fun primeOpeningFromHome() {
        val home = listOf(ScreenNode("Titres européens populaires"), ScreenNode(null, "High School DXD. Prime Video"), ScreenNode("S. 1 Ép. 6"))
        assertEquals("TOUGEN ANKI", readPrimePage(home + tougen)!!.series)
        assertNull(readPrime(home + tougen.drop(1).drop(1)))
    }

    /** Écrans intermédiaires à l'ouverture et à la fermeture du lecteur. */
    @Test fun primeTransitions() {
        val s = Playback(null, null, true); val blank = listOf(ScreenNode(null, "Accueil"))
        fun back(gap: Long): Verdict {
            val d = PrimeVideoDetector()
            d.onScreen(at(1), 0); d.onScreen(blank, 1_000); d.onScreen(portrait, 1_000 + gap); d.onScreen(portrait, 20_000)
            d.onScreen(portrait + at(4), 21_000); d.onScreen(at(4), 21_400); d.onScreen(portrait + at(4), 21_800); d.onScreen(at(4), 22_200)
            return d.onPlayback(s, 23_000)
        }
        assertEquals(4, (back(400) as Verdict.Proposed).episode.number)
        assertTrue("page quittée depuis longtemps", back(10_000) is Verdict.Unknown)
    }

    /** Carton écarté : le lecteur réaffiche l'épisode en cours, qui reste le bon une fois les commandes masquées. */
    @Test fun primeDismissedCard() {
        val d = PrimeVideoDetector(); val video = listOf(ScreenNode(null, "Lecteur vidéo"))
        d.onScreen(controls("S. 1 Ép. 6 Titre", "Il reste 60 secondes"), 0)
        d.onScreen(video + ScreenNode("Épisode suivant: TOUGEN ANKI") + ScreenNode("S. 1 Ép. 7 Suite"), 2_000)
        d.onScreen(controls("S. 1 Ép. 6 Titre", "Il reste 55 secondes"), 5_000); d.onScreen(video, 9_000)
        assertEquals(6, sure(d.onPlayback(Playback(null, null, true), 10_000)).episode.number)
    }

    @Test fun primeMenuIsNotATitle() {
        assertNull(readPrime(listOf(ScreenNode(null, "Rechercher")) + tougen.drop(1)))
    }

    /** Commandes relevées à l'horizontale le 2026-12-26, dans l'ordre de l'écran. */
    @Test fun primeLandscapeControls() {
        val nodes = listOf(ScreenNode(null, "Lecteur vidéo"), ScreenNode(null, "Fermer"), ScreenNode(null, "Image dans l'image"), ScreenNode(null, "Vitesse, 1x"),
            ScreenNode("Hunter X Hunter"), ScreenNode("S. 1 Ép. 2 L'épreuve des épreuves"), ScreenNode(null, "Changer d'orientation"),
            ScreenNode(null, "Barre de progression du lecteur. À 9 minutes, 54 secondes. Il reste 12 minutes, 43 secondes"),
            ScreenNode("09:54"), ScreenNode("- 12:43"), ScreenNode(null, "Reculer de 10\n        secondes"), ScreenNode(null, "Lecture/Pause"), ScreenNode("X-Ray"))
        assertEquals(PrimePlayer("Hunter X Hunter", Episode(1, 2, "L'épreuve des épreuves"), 763), readPrime(nodes))
        val d = PrimeVideoDetector(); d.onScreen(nodes, 0)
        assertEquals("lecteur « Hunter X Hunter », reste 12 min", d.memory)
    }

    /** Le genre ne vaut que sur la page de la série, pas sur l'accueil. */
    @Test fun primeAnimeGenre() {
        val d = PrimeVideoDetector()
        d.onScreen(listOf(ScreenNode("Accueil"), ScreenNode("Anime")), 0); assertNull(d.animeSeries)
        d.onScreen(dxd("Reprendre S. 1 Ép. 5"), 0); assertNull("page sans genre", d.animeSeries)
        d.onScreen(tougen, 0); assertEquals("TOUGEN ANKI", d.animeSeries)
    }

    /** Relevé du 2026-12-27 : la barre annonce 1 min 24 de plus que le temps affiché, sans doute les publicités. */
    @Test fun shownClockWinsOverTheBar() {
        val nodes = listOf(ScreenNode(null, "Barre de progression du lecteur. À 3 minutes, 16 secondes. Il reste 21 minutes, 48 secondes"), ScreenNode("03:15"), ScreenNode("- 20:24"))
        assertEquals(20 * 60 + 24, readRemaining(nodes))
        assertEquals(23 * 60 + 40, readDuration(nodes))
        assertEquals("sans le temps affiché", 21 * 60 + 48, readRemaining(nodes.take(1)))
    }

    /** Écrans en anglais relevés le 2026-12-27 : KILL BLUE, épisode 2. */
    private val englishPage = listOf(ScreenNode("KILL BLUE"), ScreenNode(null, "Prime Video"), ScreenNode("Included with Prime", "Included with Prime"),
        ScreenNode("Resume Episode 2"), ScreenNode("23min left"), ScreenNode("Download Episode 2", "Download Episode 2"), ScreenNode("Start over"), ScreenNode("Anime"),
        ScreenNode("Episodes"), ScreenNode("1. Let's Go to School"), ScreenNode("2. Noren Mitsuoka"), ScreenNode(null, "Back"))
    private val englishBar = ScreenNode(null, "Player progress bar. At 1 minute, 6 seconds. 23 minutes, 22 seconds remaining")
    private val englishPlayer = listOf(ScreenNode(null, "Video player"), englishBar, ScreenNode(null, "Play/Pause"), ScreenNode("X-Ray"),
        ScreenNode("KILL BLUE"), ScreenNode("S1 E2 Noren Mitsuoka"))

    @Test fun primeInEnglish() {
        val d = PrimeVideoDetector(); val s = Playback(null, null, true)
        d.onScreen(englishPage, 0)
        assertEquals("KILL BLUE", d.animeSeries)
        d.onScreen(englishPlayer, 0)
        assertEquals(Verdict.Sure("KILL BLUE", Episode(1, 2, "Noren Mitsuoka"), Reason.PLAYER_SCREEN), d.onPlayback(s, 0))
        assertEquals((23 * 60 + 22) * 1000L, d.remainingMs(0))
        assertEquals((24 * 60 + 28) * 1000L, d.durationMs)
        // Commandes masquées
        d.onScreen(listOf(ScreenNode(null, "Video player")), 1_000)
        assertEquals("KILL BLUE", sure(d.onPlayback(s, 1_000)).series)
        d.onScreen(englishPlayer + listOf(ScreenNode("Next up: KILL BLUE"), ScreenNode("S1 E3 Wipe Your Own Butt")), 2_000)
        assertEquals(0L, d.remainingMs(2_000))
    }

    @Test fun primeXRayAndHomeInEnglish() {
        val panel = listOf(ScreenNode(null, "Video player"), englishBar, ScreenNode("X-Ray"), ScreenNode("Playing now", "Playing now"),
            ScreenNode(null, "KILL BLUE Season 1 Episode 2 Noren Mitsuoka.IMAGE"), ScreenNode("KILL BLUE", "KILL BLUE Season 1 Episode 2 Noren Mitsuoka"))
        assertEquals(Episode(1, 2, "Noren Mitsuoka"), readPrimePlayer(panel)!!.episode)
        assertNull(readPrime(listOf(ScreenNode("Continue watching"), ScreenNode(null, "KILL BLUE. Prime Video"), ScreenNode(null, "Prime Video"), ScreenNode("S1 E2"), ScreenNode("24 min left"))))
        assertNull(readRemaining(listOf(ScreenNode(null, "23 minutes left"), ScreenNode("24 min left"))))
    }

    /** Retour sur la page sans que le lecteur ait dit l'épisode. */
    @Test fun primeProposalInEnglish() {
        val d = PrimeVideoDetector()
        d.onScreen(englishPage, 0); d.onScreen(listOf(ScreenNode(null, "Video player")), 0); d.onScreen(englishPage, 0)
        assertEquals(Verdict.Proposed("KILL BLUE", Episode(null, 2, null), Reason.RESUME_BUTTON), d.onPlayback(Playback(null, null, true), 0))
    }
}
