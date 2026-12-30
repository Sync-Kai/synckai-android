package app.synckai.android.core.profile

import app.synckai.android.core.kai.Costume
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class WardrobeTest {
    private fun entry(id: Int, finished: PartialDate? = null, status: ListStatus = ListStatus.COMPLETED, genres: List<String> = emptyList(), tags: List<AnimeTag> = emptyList(), score: Double = 0.0, episodes: Int = 12) =
        YearEntry(id, "Série $id", null, status, score, episodes, 24, genres, finished, tags)

    @Test fun aFinishedSeriesGivesItsGenresAndMainThemes() {
        val haikyuu = entry(1, genres = listOf("Sports", "Ecchi"), tags = listOf(AnimeTag("Volleyball", 95), AnimeTag("School", 90), AnimeTag("Tragedy", 20)))
        assertEquals(setOf(Costume.SPORTS, Costume.VOLLEYBALL, Costume.SCHOOL), listOf(haikyuu).wardrobe().keys)
        assertEquals(emptySet<Costume>(), listOf(haikyuu.copy(status = ListStatus.CURRENT), haikyuu.copy(status = ListStatus.PLANNING)).wardrobe().keys)
        assertEquals(3, listOf(haikyuu.copy(status = ListStatus.REPEATING)).wardrobe().size)
    }

    @Test fun theFirstSeriesFinishedGivesTheCostume() {
        val list = listOf(
            entry(1, genres = listOf("Drama")),
            entry(2, PartialDate(2026, 5, 2), genres = listOf("Drama", "Comedy")),
            entry(3, PartialDate(2024, 1, 9), genres = listOf("Drama")),
            entry(4, genres = listOf("Horror")),
        )
        // Le dernier gagné en tête, celui sans date à la fin
        assertEquals(listOf(Costume.COMEDY to 2, Costume.DRAMA to 3, Costume.HORROR to 4), list.wardrobe().map { (costume, series) -> costume to series.id })
    }

    @Test fun aGraveSubjectIsNotATrophy() {
        assertEquals(emptySet<Costume>(), listOf(entry(1, tags = listOf(AnimeTag("Suicide", 95), AnimeTag("Bullying", 95), AnimeTag("Disability", 95)))).wardrobe().keys)
        assertEquals(260, COLLECTION.size)
    }

    @Test fun achievementsCountFinishedSeries() {
        val list = List(12) { entry(it, genres = listOf("Comedy"), score = 8.0) } + entry(20, episodes = 148, score = 3.0) + entry(21, status = ListStatus.DROPPED, score = 1.0, episodes = 500, genres = listOf("Horror"))
        assertEquals(
            mapOf(
                Achievement.SERIES_1 to 1, Achievement.SERIES_10 to 10, Achievement.SERIES_50 to 13, Achievement.SERIES_200 to 13,
                Achievement.EPISODES_100 to 100, Achievement.EPISODES_1000 to 292, Achievement.EPISODES_5000 to 292,
                Achievement.LONG to 1, Achievement.HORROR_5 to 0, Achievement.COMEDY_20 to 12, Achievement.RATED to 13, Achievement.HARSH to 1,
            ),
            Achievement.entries.associateWith { it.progress(list) },
        )
        assertEquals(emptyList<Achievement>(), Achievement.entries.filter { it.progress(emptyList()) > 0 })
    }

    /** Le costume porté est gardé par son nom. */
    @Test fun namesDoNotClash() = assertEquals(emptySet<String>(), Costume.entries.map { it.name }.toSet() intersect Achievement.entries.map { it.name }.toSet())
}
