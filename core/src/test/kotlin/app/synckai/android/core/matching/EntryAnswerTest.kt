package app.synckai.android.core.matching

import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntryAnswerTest {
    private fun choice(id: Int, episodes: Int?, progress: Int?) = EntryChoice(id, "Fiche $id", "TV", episodes, 2024, progress)
    private fun EntryAnswers.progress(platform: Platform, season: Int?, number: Int) = of(platform, "série", Episode(season, number, null))?.entry?.let { it.id to it.progress }

    /** Tokyo Revengers saison 2 sur Disney+ : l'épisode 14 est le premier de la deuxième fiche, qui en a 13. */
    @Test fun nextEpisodesFollowTheSameEntry() {
        val answers = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.DISNEY, "Série", 2, 14, choice(2, 13, 1), emptyList()))
        assertEquals(2 to 1, answers.progress(Platform.DISNEY, 2, 14))
        assertEquals(2 to 13, answers.progress(Platform.DISNEY, 2, 26))
        assertNull("fin de la fiche", answers.progress(Platform.DISNEY, 2, 27))
        assertNull("fiche d'avant", answers.progress(Platform.DISNEY, 2, 13))
        assertNull("autre saison", answers.progress(Platform.DISNEY, 1, 14))
    }

    /** Sur Crunchyroll, « E3 » vu après un choix sur « E5 » peut venir d'une autre saison. */
    @Test fun aChoiceWithoutSeasonOnlyFollowsTheNextEpisode() {
        val answers = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.CRUNCHYROLL, "Série", null, 5, choice(1, 28, 5), emptyList(), byUser = true))
        assertEquals(1 to 5, answers.progress(Platform.CRUNCHYROLL, null, 5))
        assertEquals(1 to 6, answers.progress(Platform.CRUNCHYROLL, null, 6))
        assertNull(answers.progress(Platform.CRUNCHYROLL, null, 7))
        assertNull(answers.progress(Platform.CRUNCHYROLL, null, 3))
    }

    /** L'épisode terminé garde sa fiche quand le suivant commence, et « Changer » propose les numéros du suivant. */
    @Test fun eachEpisodeWithoutSeasonKeepsItsAnswer() {
        val question = EntryAnswer(Platform.CRUNCHYROLL, "Série", null, 5, null, listOf(choice(1, 28, 5), choice(2, 5, 5)))
        val chosen = question.copy(entry = question.choices.first(), byUser = true)
        val next = emptyMap<String, EntryAnswer>().with(question).with(chosen).of(Platform.CRUNCHYROLL, "Série", Episode(null, 6, null))!!
        assertEquals(listOf(1 to 6), next.choices.map { it.id to it.progress })
        val answers = emptyMap<String, EntryAnswer>().with(chosen).with(next)
        assertEquals(1 to 5, answers.progress(Platform.CRUNCHYROLL, null, 5))
        assertEquals(1 to 7, answers.progress(Platform.CRUNCHYROLL, null, 7))
    }

    @Test fun theUserHasTheLastWord() {
        val chosen = EntryAnswer(Platform.NETFLIX, "Série", 1, 5, choice(1, 12, 5), emptyList(), byUser = true)
        val searched = EntryAnswer(Platform.NETFLIX, "Série", 1, 6, choice(2, 12, 6), emptyList())
        val answers = emptyMap<String, EntryAnswer>().with(chosen).with(searched)
        assertEquals(1 to 6, answers.progress(Platform.NETFLIX, 1, 6))
        assertEquals("épisode hors du choix", 2 to 1, answers.with(searched.copy(number = 13, entry = choice(2, 12, 1))).progress(Platform.NETFLIX, 1, 13))
    }

    /** Une question ne vaut que pour son épisode, et une fiche où il n'existe pas n'est pas proposée. */
    @Test fun questionsAreForOneEpisode() {
        val match = Match(MatchStatus.TO_CONFIRM, 1, 5, "", listOf(choice(1, 12, 5), choice(3, 2, null)))
        val answer = match.toAnswer(Platform.CRUNCHYROLL, "Série", null, 5)
        assertEquals(listOf(1), answer.choices.map { it.id })
        val answers = emptyMap<String, EntryAnswer>().with(answer)
        assertEquals(answer, answers.of(Platform.CRUNCHYROLL, "Série", Episode(null, 5, null)))
        assertNull(answers.of(Platform.CRUNCHYROLL, "Série", Episode(null, 6, null)))
        assertEquals(1, match.copy(status = MatchStatus.SURE).toAnswer(Platform.CRUNCHYROLL, "Série", null, 5).entry?.id)
    }

    /** Deux épisodes de la même saison attendent chacun leur réponse ; un seul choix répond aux deux. */
    @Test fun questionsOfASeasonDoNotReplaceEachOther() {
        fun question(number: Int) = EntryAnswer(Platform.NETFLIX, "Série", 1, number, null, listOf(choice(1, 24, number)))
        val asked = emptyMap<String, EntryAnswer>().with(question(1)).with(question(2))
        assertEquals(question(1), asked.of(Platform.NETFLIX, "Série", Episode(1, 1, null)))
        assertEquals(question(2), asked.of(Platform.NETFLIX, "Série", Episode(1, 2, null)))
        val answers = asked.with(question(2).copy(entry = choice(1, 24, 2), byUser = true))
        assertEquals(1 to 1, answers.progress(Platform.NETFLIX, 1, 1))
        assertEquals(1 to 2, answers.progress(Platform.NETFLIX, 1, 2))
    }

    /** Crunchyroll ne donne pas la saison : une réponse trouvée pour l'épisode 1180 ne dit rien de l'épisode 1. */
    @Test fun aSureAnswerWithoutSeasonIsForOneEpisode() {
        val answers = emptyMap<String, EntryAnswer>().with(EntryAnswer(Platform.CRUNCHYROLL, "Série", null, 1180, choice(21, null, 1180), emptyList()))
        assertEquals(21 to 1180, answers.progress(Platform.CRUNCHYROLL, null, 1180))
        assertNull(answers.of(Platform.CRUNCHYROLL, "Série", Episode(null, 1, null)))
    }

    /** Exclure la saison 2 exclut toute la série, sur chaque plateforme où elle a été reconnue. */
    @Test fun forgettingAChoice() {
        fun picked(season: Int?, number: Int, user: Boolean = true) = EntryAnswer(Platform.CRUNCHYROLL, "Série", season, number, choice(1, 24, number), emptyList(), user)
        val known = emptyMap<String, EntryAnswer>().with(picked(null, 4)).with(picked(null, 5)).with(picked(2, 1)).with(picked(3, 1, user = false))
        assertEquals("un par saison, au dernier épisode couvert", listOf(5 to null, 1 to 2), known.chosen().map { it.number to it.season })
        val left = known.without(picked(null, 5))
        assertEquals(listOf<Int?>(2), left.chosen().map { it.season })
        assertNull(left.of(Platform.CRUNCHYROLL, "Série", Episode(null, 4, null)))
        assertEquals("trouvée par SyncKai : gardée", 2, left.size)
    }

    @Test fun platformTitlesOfAnEntry() {
        fun answer(platform: Platform, series: String, season: Int, id: Int) = EntryAnswer(platform, series, season, 1, EntryChoice(id, "Fiche", "TV", 12, 2024, 1), emptyList())
        val known = listOf(answer(Platform.ADN, "L'Attaque des Titans", 1, 16498), answer(Platform.ADN, "L'Attaque des Titans", 2, 20958), answer(Platform.NETFLIX, "Fool Night", 1, 3))
            .fold(emptyMap<String, EntryAnswer>()) { all, one -> all.with(one) }
        assertEquals(setOf(animeKey(Platform.ADN, "L'Attaque des Titans")), known.titlesOf(setOf(20958)).keys)
        assertEquals(emptySet<String>(), known.titlesOf(emptySet()).keys)
    }

    // Crunchyroll compte de 1 à 24, AniList a deux fiches de 12
    private val first = choice(1, 12, 12)
    private fun asked(number: Int, season: Int? = null) = EntryAnswer(Platform.CRUNCHYROLL, "Série", season, number, null, emptyList())
    private fun EntryAnswers.at(number: Int, season: Int? = null) = progress(Platform.CRUNCHYROLL, season, number)
    private val seenFirst = emptyMap<String, EntryAnswer>().with(asked(12).copy(entry = first))

    @Test fun oneCorrectionIsForAllTheRest() {
        // La personne corrige sur l'épisode 15 : la suite commence au 13
        val known = seenFirst.with(asked(15).pick(choice(2, 12, 3)))
        assertEquals(listOf(2 to 1, 2 to 2, 2 to 3, 2 to 12), listOf(13, 14, 15, 24).map { known.at(it) })
        assertEquals("les numéros d'avant gardent leur fiche", 1 to 12, known.at(12))
        assertNull("jamais deviné avant la règle", known.at(5))
        assertNull("au-delà de la seconde fiche", known.at(25))
        assertNull("une autre saison de la plateforme", known.at(14, season = 2))
        assertEquals("sans recherche qui la remplace", known, known.with(asked(20).copy(entry = choice(1, null, 20))))
        assertEquals("sans règle, rien ne change", listOf(1 to 12, null, null), listOf(12, 13, 24).map { seenFirst.at(it) })
    }

    /** Avec une saison, la fiche de ses premiers épisodes n'est plus remplacée. */
    @Test fun aRuleInsideASeasonKeepsItsFirstEntry() {
        val known = emptyMap<String, EntryAnswer>().with(asked(3, 1).copy(entry = choice(1, null, 3))).with(asked(13, 1).pick(choice(2, 12, 1)))
        assertEquals(listOf(1 to 1, 1 to 12, 2 to 1, 2 to 12), listOf(1, 12, 13, 24).map { known.at(it, 1) })
        assertNull("ni la suite, ni la première fiche de longueur inconnue", known.at(25, 1))
        assertEquals(3 to 1, known.with(asked(25, 1).copy(entry = choice(3, 12, 1))).at(25, 1))
    }

    @Test fun aRuleOnAnEntryOfUnknownLengthThenAnother() {
        val known = seenFirst.with(asked(13).pick(choice(2, null, 1)))
        assertEquals(2 to 13, known.at(25))
        val both = known.with(asked(26).pick(choice(3, 12, 2)))
        assertEquals(listOf(1 to 12, 2 to 1, 2 to 12, 3 to 1, 3 to 12), listOf(12, 13, 24, 25, 36).map { both.at(it) })
        assertNull(both.at(37))
        assertEquals("dans l'autre ordre", listOf(2 to 12, 3 to 1), seenFirst.with(asked(26).pick(choice(3, 12, 2))).with(asked(13).pick(choice(2, null, 1))).let { all -> listOf(24, 25).map { all.at(it) } })
        assertEquals(listOf(12, 13, 25), both.with(asked(12).copy(entry = first, byUser = true)).chosen().map { it.from ?: it.number })
        assertEquals("une règle s'oublie seule", listOf(2 to 12, 2 to 13), both.without(both.chosen().last()).let { all -> listOf(24, 25).map { all.at(it) } })
    }

    @Test fun theLastWordOnARule() {
        // La lecture à la suite avait mis 13 et 14 sur la première fiche, de longueur inconnue
        val wrong = (12..14).fold(emptyMap<String, EntryAnswer>()) { all, number -> all.with(asked(number).copy(entry = choice(1, null, number), byUser = true)) }
        val ruled = wrong.with(asked(15).pick(choice(2, 12, 2)))
        assertEquals("commence au 14", listOf(1 to 12, 1 to 13, 2 to 1, 2 to 2), listOf(12, 13, 14, 15).map { ruled.at(it) })
        val moved = ruled.with(asked(15).pick(choice(2, 12, 3)))
        assertEquals("commence plutôt au 13", listOf(2 to 1, 2 to 2, 2 to 12), listOf(13, 14, 24).map { moved.at(it) })
        val back = ruled.with(moved.of(Platform.CRUNCHYROLL, "Série", Episode(null, 15, null))!!.pick(choice(1, null, 15)))
        assertEquals("un choix sans décalage retire la règle", listOf(1 to 15, 1 to 16, null), listOf(15, 16, 17).map { back.at(it) })
    }

    @Test fun whereTheSequelStarts() {
        assertEquals("numéro compté par le moteur", 13, seenFirst.startOf(asked(15), choice(2, 12, 3)))
        assertEquals("après la première fiche", 13, seenFirst.startOf(asked(15), choice(2, 12, null)))
        assertEquals("même si la fiche a assez d'épisodes", 13, seenFirst.startOf(asked(15), choice(2, null, 15)))
        assertEquals("rien avant : le premier numéro possible", 4, emptyMap<String, EntryAnswer>().startOf(asked(15), choice(2, 12, null)))
        assertNull("trop courte et rien avant : à la personne de le dire", emptyMap<String, EntryAnswer>().knownStart(asked(28), choice(2, 12, null)))
        assertEquals("compté par le moteur, ou après la première fiche", listOf<Int?>(13, 13), listOf(3, null).map { seenFirst.knownStart(asked(15), choice(2, 12, it)) })
        assertEquals("après une première règle", 25, seenFirst.with(asked(13).pick(choice(2, 12, 1))).startOf(asked(26), choice(3, 12, null)))
        assertEquals("numéros repris à 1, la saison n'est pas dite", 1, seenFirst.with(asked(5).copy(entry = choice(1, 12, 5))).startOf(asked(5), choice(2, 12, 5)))
        val twice = asked(12).copy(choices = listOf(choice(2, 12, 1), choice(2, 12, 12)))
        val short = emptyMap<String, EntryAnswer>().with(asked(11).copy(entry = choice(1, 11, 11)))
        assertEquals("« 86 » E12, proposé avec deux numéros", listOf<Int?>(12, 1), twice.choices.map { short.startOf(twice, it) })
        assertNull("rien ne dit que c'est une suite", emptyMap<String, EntryAnswer>().startOf(asked(5), choice(2, 12, 5)))
        assertNull(seenFirst.startOf(asked(1), choice(2, 12, 1)))
        assertNull("un film", seenFirst.startOf(asked(13), choice(9, 1, 1)))
    }
}
