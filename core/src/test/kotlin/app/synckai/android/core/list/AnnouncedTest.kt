package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class AnnouncedTest {
    private fun anime(id: Int, title: String = "$id", format: String = "TV", airing: Boolean = false) = Upcoming(id, title, format = format, airing = airing)

    @Test fun upcomingEntriesThenSequelsNotInTheList() {
        val list = listOf(
            ListedAnime(1, ListStatus.COMPLETED, null),
            ListedAnime(2, ListStatus.PLANNING, anime(2)),
            ListedAnime(3, ListStatus.PLANNING, anime(3, airing = true)),
            ListedAnime(4, ListStatus.CURRENT, anime(4)),
            ListedAnime(5, ListStatus.CURRENT, anime(5, airing = true)),
            ListedAnime(6, ListStatus.DROPPED, anime(6)),
            ListedAnime(7, ListStatus.PLANNING, anime(7, format = "OVA")),
        )
        // La même suite vient de deux saisons ; la 6 est abandonnée, la 9 n'est qu'un épisode spécial
        val sequels = listOf(anime(8), anime(8), anime(6), anime(9, format = "SPECIAL"))
        assertEquals(listOf(2 to ListStatus.PLANNING, 3 to ListStatus.PLANNING, 4 to ListStatus.CURRENT, 8 to null), announced(list, sequels).map { it.anime.id to it.status })
        assertEquals(listOf(1, 4, 5), list.sequelSources())
    }

    @Test fun groupedByReleasePeriod() {
        val items = listOf(
            anime(1),
            anime(2).copy(year = 2027),
            anime(3).copy(season = AnimeSeason.SPRING, seasonYear = 2027),
            anime(4).copy(year = 2027, month = 1, day = 9),
            anime(5).copy(year = 2027, month = 1, day = 2, season = AnimeSeason.FALL, seasonYear = 2026),
            anime(6).copy(year = 2027, month = 12),
        ).map { Announced(it) }
        val expected = listOf(
            Period(AnimeSeason.WINTER, 2027) to listOf(5, 4),
            Period(AnimeSeason.SPRING, 2027) to listOf(3),
            Period(AnimeSeason.FALL, 2027) to listOf(6),
            Period(null, 2027) to listOf(2),
            Period(null, null) to listOf(1),
        )
        assertEquals(expected, items.byPeriod().map { (period, group) -> period to group.map { it.anime.id } })
    }
}
