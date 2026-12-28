package app.synckai.android.core.matching

import app.synckai.android.core.model.Platform
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-12-27, jour de l'essai sur l'émulateur */
private const val TODAY = 20_814L

/** Cas réels de l'extension (`corpus.json`, exporté de son corpus) : AniList est remplacé par ses réponses enregistrées. */
class MatchEngineTest {
    private val corpus = Json.parseToJsonElement(javaClass.getResource("/corpus.json")!!.readText()).jsonObject
    private val searches = corpus.getValue("searches").jsonObject
    private val byIds = corpus.getValue("byIds").jsonObject
    private val media = corpus.getValue("media").jsonObject
    private val asked = ArrayList<CatalogRequest>()

    private fun entries(ids: JsonArray) = JsonArray(ids.mapNotNull { media[it.jsonPrimitive.content] })

    private fun answer(request: CatalogRequest): List<JsonArray> {
        asked.add(request)
        return when (request) {
            is CatalogRequest.Search -> request.titles.map { title -> entries((searches[title] as? JsonArray) ?: JsonArray(emptyList())) }
            is CatalogRequest.ByIds -> listOf(entries((byIds[request.ids.sorted().joinToString(",")] as? JsonArray) ?: JsonArray(request.ids.map(::JsonPrimitive))))
        }
    }

    private fun find(platform: Platform, series: String, season: Int?, number: Int, minutes: Double? = 24.0, day: Long = TODAY) =
        runBlocking { MatchEngine.find(MatchQuery(platform, series, season, number, null, minutes, anime = true, day), ::answer)!! }

    @Test fun sameResultsAsTheExtension() = runBlocking {
        val cases = corpus.getValue("cases").jsonArray.map { it.jsonObject }
        assertTrue(cases.size > 70)
        for (case in cases) {
            val expected = case.getValue("expected").jsonObject
            val found = MatchEngine.findFull(case.getValue("episode").jsonObject, ::answer)!!
            val statuses = mapOf("high" to MatchStatus.SURE, "low" to MatchStatus.TO_CONFIRM, "ignored" to MatchStatus.IGNORED, "not-found" to MatchStatus.NOT_FOUND)
            assertEquals(
                case.getValue("id").jsonPrimitive.content,
                Triple(statuses[expected.getValue("confidence").jsonPrimitive.content], expected.int("mediaId"), expected.int("progress")),
                Triple(found.status, found.mediaId, found.progress),
            )
        }
    }

    private fun JsonObject.int(key: String) = (this[key] ?: JsonNull).jsonPrimitive.intOrNull

    /** Le téléphone n'a ni l'identifiant de la série ni, sur Crunchyroll, la saison : jamais une fiche fausse donnée pour sûre. */
    @Test fun neverSureAndWrongWithWhatThePhoneKnows() = runBlocking {
        var sure = 0
        for (case in corpus.getValue("cases").jsonArray.map { it.jsonObject }) {
            val episode = case.getValue("episode").jsonObject
            val platform = Platform.entries.find { it.name.lowercase() == episode.getValue("platform").jsonPrimitive.content } ?: continue
            val expected = ((case["ideal"] as? JsonObject) ?: case.getValue("expected").jsonObject)
            val onCrunchyroll = platform == Platform.CRUNCHYROLL
            val number = (if (onCrunchyroll) episode.int("displayedEpisodeNumber") else null) ?: episode.int("seasonEpisodeNumber") ?: continue
            val minutes = expected.int("mediaId")?.let { media[it.toString()]?.jsonObject?.int("duration") }?.toDouble()
            val isAnime = onCrunchyroll || episode["primeAnime"]?.jsonPrimitive?.contentOrNull == "anime"
            val query = MatchQuery(platform, episode.getValue("animeTitle").jsonPrimitive.content, if (onCrunchyroll) null else episode.int("seasonNumber"), number, null, minutes, isAnime, TODAY)
            val found = MatchEngine.find(query, ::answer)!!
            if (found.status != MatchStatus.SURE) continue
            sure++
            assertEquals(case.getValue("id").jsonPrimitive.content, expected.int("mediaId") to expected.int("progress"), found.mediaId to found.progress)
        }
        assertTrue("reconnus : $sure", sure >= 21)
    }

    @Test fun films() {
        fun film(platform: Platform, series: String, minutes: Double, year: Int? = null) = runBlocking {
            MatchEngine.find(MatchQuery(platform, series, null, 1, null, minutes, anime = true, TODAY, film = true, year = year), ::answer)!!.let { Triple(it.status, it.mediaId, it.progress) }
        }
        assertEquals("une ONA d'un seul épisode", Triple(MatchStatus.SURE, 142455, 1), film(Platform.NETFLIX, "Bubble", 100.0, 2022))
        assertEquals("jamais la série du même nom", Triple(MatchStatus.TO_CONFIRM, 6922, 1), film(Platform.NETFLIX, "Fate/stay night: Unlimited Blade Works", 105.0))
        assertEquals("titre traduit, raccourci d'un mot", Triple(MatchStatus.TO_CONFIRM, 178788, 1), film(Platform.PRIME, "Demon Slayer: Kimetsu no Yaiba La Forteresse infinie I", 155.0, 2025))
        val translated = runBlocking { MatchEngine.find(MatchQuery(Platform.CRUNCHYROLL, "Hunter x Hunter – Le film : La Dernière Mission", null, 1, null, 97.0, anime = true, TODAY, film = true), ::answer)!! }
        assertEquals("titre traduit et inconnu d'AniList : les films de la série, à confirmer", MatchStatus.TO_CONFIRM to null, translated.status to translated.mediaId)
        assertTrue(translated.choices.map { it.id }.containsAll(listOf(13271, 19951)))
        assertTrue("jamais une série", translated.choices.none { it.format == "TV" })
    }

    @Test fun seasonsOfDisney() {
        val second = find(Platform.DISNEY, "Tokyo Revengers", 2, 14)
        assertEquals(Triple(MatchStatus.SURE, 163329, 1), Triple(second.status, second.mediaId, second.progress))
    }

    /** « E5 » de Frieren sur Crunchyroll : saison 1 ou 2, le téléphone ne le voit pas. */
    @Test fun unknownSeasonIsAsked() {
        val found = find(Platform.CRUNCHYROLL, "Frieren: Beyond Journey’s End", null, 5)
        assertEquals(MatchStatus.TO_CONFIRM, found.status)
        assertEquals(listOf(154587 to 5, 182255 to 5), found.choices.take(2).map { it.id to it.progress })
        assertNull(found.toAnswer(Platform.CRUNCHYROLL, "Frieren", null, 5).entry)
    }

    /** Vu sur l'émulateur : la saison 2, prévue en 2027, et des mini-épisodes de 3 minutes faisaient poser la question. */
    @Test fun anUnreleasedSeasonIsNotProposed() {
        val found = find(Platform.CRUNCHYROLL, "Berserk of Gluttony", null, 2)
        assertEquals(Triple(MatchStatus.SURE, 156039, 2), Triple(found.status, found.mediaId, found.progress))
        assertTrue(found.choices.none { it.id == 211495 })
    }

    @Test fun noAnswerFromAniList() = runBlocking {
        assertNull(MatchEngine.find(MatchQuery(Platform.DISNEY, "ISHURA", 1, 1, null, 24.0, anime = true, TODAY)) { null })
    }

    /** Journal du 2026-12-27 : Netflix écrit « & » là où AniList écrit « et ». */
    @Test fun ampersandIsAWord() {
        val found = find(Platform.NETFLIX, "Gloutons & Dragons", 1, 2)
        assertEquals(Triple(MatchStatus.SURE, 153518, 2), Triple(found.status, found.mediaId, found.progress))
    }

    /** Journal du 2026-12-27 : AniList ne connaît pas le titre français de Netflix. Avec un autre titre, la bonne fiche est proposée. */
    @Test fun aTitleUnknownToAniListIsFoundWithAnother() {
        assertTrue(find(Platform.NETFLIX, "Ippo le challenger", 1, 1).choices.isEmpty())
        val choices = find(Platform.NETFLIX, "Hajime no Ippo", 1, 1, minutes = null).toAnswer(Platform.NETFLIX, "Ippo le challenger", 1, 1).choices
        assertTrue(263 to 1 in choices.map { it.id to it.progress })
    }

    /** Vu sur le téléphone le 2026-12-27 : seules les fiches de 1989 et 1993 étaient proposées pour la série de 2024. */
    @Test fun theVersionStreamedByThePlatformIsProposedFirst() {
        val found = find(Platform.NETFLIX, "Ranma1/2", 1, 6)
        // Deux séries du même nom : la bonne en tête, mais la question reste posée
        assertEquals(Triple(MatchStatus.TO_CONFIRM, 178533, 6), Triple(found.status, found.mediaId, found.progress))
        val choices = found.toAnswer(Platform.NETFLIX, "Ranma1/2", 1, 6).choices
        assertEquals(listOf(178533, 185731, 209872, 210, 149939), choices.map { it.id }.take(5))
        assertEquals(listOf(2024, 2025, 2026, 1989, 1989), choices.map { it.year }.take(5))
    }

    /** « 86 » E12 : le premier épisode de la partie 2, pas son douzième. */
    @Test fun aSecondPartContinuesTheNumbers() {
        val parts = find(Platform.CRUNCHYROLL, "86 EIGHTY-SIX", null, 12).choices.map { it.id to it.progress }
        assertTrue("$parts", 131586 to 1 in parts)
    }

    /** Vu sur l'émulateur le 2026-12-27 : la saison 1 était proposée pour « S2 E1 », seule fiche au titre français. */
    @Test fun laterSeasonsUnderTheOriginalTitle() {
        fun proposed(season: Int, number: Int) = find(Platform.ADN, "L'Attaque des Titans", season, number).let { Triple(it.status, it.mediaId, it.progress) }
        assertEquals(Triple(MatchStatus.TO_CONFIRM, 20958, 1), proposed(2, 1))
        assertEquals("suite de la saison 3", Triple(MatchStatus.TO_CONFIRM, 104578, 2), proposed(3, 14))
        assertEquals("saison inconnue d'AniList", Triple(MatchStatus.TO_CONFIRM, null, null), proposed(5, 1))
    }
}
