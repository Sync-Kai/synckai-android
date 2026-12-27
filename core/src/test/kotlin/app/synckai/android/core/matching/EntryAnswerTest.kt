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
}
