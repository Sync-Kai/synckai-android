package app.synckai.android.core.anime

import app.synckai.android.core.anime.AnimeVerdict.ANIME
import app.synckai.android.core.anime.AnimeVerdict.NOT_ANIME
import app.synckai.android.core.anime.AnimeVerdict.UNKNOWN
import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AnimeJudgeTest {
    private val netflix = listOf("https://www.netflix.com/title/80107103")
    private val onePiece = CatalogEntry(listOf("ONE PIECE"), "TV", null, 24, false, netflix)
    private val alice = CatalogEntry(listOf("Alice in Borderland", "Imawa no Kuni no Alice"), "OVA", 3, 22, false, emptyList())

    private fun judge(series: String, episode: Int?, minutes: Double?, vararg found: CatalogEntry, platform: Platform = Platform.NETFLIX) =
        judgeAnime(WatchedShow(platform, series, episode, minutes), found.toList())

    @Test fun titleLinkAndDurationProveAnAnime() {
        assertEquals(ANIME, judge("One Piece", 5, 23.8, onePiece))
        assertEquals("sans durée", UNKNOWN, judge("One Piece", 5, null, onePiece))
        assertEquals("sans lien", UNKNOWN, judge("One Piece", 5, 23.8, onePiece.copy(links = emptyList())))
        assertEquals("lien d'une autre plateforme", UNKNOWN, judge("One Piece", 5, 23.8, onePiece, platform = Platform.DISNEY))
        assertEquals("faux hôte", UNKNOWN, judge("One Piece", 5, 23.8, onePiece.copy(links = listOf("https://netflix.com.example.org/1"))))
    }

    /** Séries en prises de vues réelles au titre d'un anime. */
    @Test fun liveActionIsNotAnAnime() {
        assertEquals("durée", NOT_ANIME, judge("One Piece", 1, 60.0, onePiece))
        assertEquals("trop d'épisodes", NOT_ANIME, judge("Alice in Borderland", 8, null, alice))
        assertEquals("un épisode possible", UNKNOWN, judge("Alice in Borderland", 2, null, alice))
        assertEquals("un remake reste possible", UNKNOWN, judge("One Piece", 1, 60.0, onePiece, onePiece.copy(minutes = null)))
    }

    /** Une suite peut continuer la numérotation. */
    @Test fun sequelMayContinueTheNumbers() {
        assertEquals(UNKNOWN, judge("Slime", 30, null, CatalogEntry(listOf("Slime"), "TV", 24, 24, true, emptyList())))
    }

    /** Un titre absent d'AniList, souvent parce qu'il est traduit, ne dit rien. */
    @Test fun nothingFoundProvesNothing() {
        assertEquals(UNKNOWN, judge("Quiztopia, le quiz du peuple", 1, 24.0))
        assertEquals(UNKNOWN, judge("Quiztopia, le quiz du peuple", 1, 24.0, onePiece))
    }

    /** « 365 jours » sur Netflix, sans genre lisible. Disney+ écrit « Animation » : là, la question reste utile. */
    @Test fun aFilmUnknownToAniList() {
        assertEquals(NOT_ANIME, judgeAnime(WatchedShow(Platform.NETFLIX, "365 jours", 1, 114.0, film = true), listOf(onePiece)))
        assertEquals(UNKNOWN, judgeAnime(WatchedShow(Platform.DISNEY, "Un film traduit", 1, 114.0, film = true), emptyList()))
        val chihiro = CatalogEntry(listOf("Le Voyage de Chihiro"), "MOVIE", 1, 125, false, netflix)
        assertEquals(ANIME, judgeAnime(WatchedShow(Platform.NETFLIX, "Le Voyage de Chihiro", 1, 124.9, film = true), listOf(chihiro)))
    }

    @Test fun crunchyrollNeedsNoSearch() {
        assertEquals(ANIME, judge("Dorohedoro", 1, null, platform = Platform.CRUNCHYROLL))
    }

    @Test fun oneKeyPerSeriesAndPlatform() {
        assertEquals(animeKey(Platform.PRIME, "High School DXD"), animeKey(Platform.PRIME, "High School DxD "))
        assertNotEquals(animeKey(Platform.PRIME, "One Piece"), animeKey(Platform.NETFLIX, "One Piece"))
        assertNotEquals("titres japonais", animeKey(Platform.PRIME, "進撃の巨人"), animeKey(Platform.PRIME, "桃源暗鬼"))
    }

    /** Journal du 2026-12-27 : Netflix écrit « & » là où AniList écrit « et ». */
    @Test fun ampersandIsAWord() {
        val dungeon = CatalogEntry(listOf("Dungeon Meshi", "Delicious in Dungeon", "Gloutons et Dragons"), "TV", 24, 25, true, listOf("https://www.netflix.com/title/81564899"))
        assertEquals(ANIME, judge("Gloutons & Dragons", 1, 25.0, dungeon))
        assertEquals(ANIME, judge("Gloutons et Dragons", 1, 25.0, dungeon.copy(titles = listOf("Gloutons & Dragons"))))
        assertEquals(UNKNOWN, judge("Gloutons Dragons", 1, 25.0, dungeon))
    }

    /** AniList ajoute l'année ou la saison, la plateforme non. */
    @Test fun aVersionOfTheSeriesIsTheSeries() {
        val ranma = CatalogEntry(listOf("Ranma1/2 (2024)"), "TV", 12, 24, true, listOf("https://www.netflix.com/title/81301833"))
        assertEquals(ANIME, judge("Ranma1/2", 1, 24.0, ranma))
    }
}
