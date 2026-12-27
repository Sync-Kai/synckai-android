package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ScheduleTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val monday = LocalDate.of(2026, 12, 21)
    private val week = weekOf(LocalDate.of(2026, 12, 27), DayOfWeek.MONDAY)
    private val linked = Series(1, "Frieren", progress = 5, links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/frieren")))
    private val bare = Series(2, "Sans lien", progress = 5)

    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(paris).toInstant().toEpochMilli()
    private fun days(vararg releases: Release, now: Long = at(27, 12), series: List<Series> = listOf(linked, bare)) = releases.toList().byDay(week, series, now, paris)

    @Test fun theWeekStartsOnTheDayOfTheLanguage() {
        assertEquals(List(7) { monday.plusDays(it.toLong()) }, week)
        assertEquals(LocalDate.of(2026, 12, 27), weekOf(LocalDate.of(2026, 12, 27), DayOfWeek.SUNDAY).first())
        assertEquals(week, weekOf(monday, DayOfWeek.MONDAY))
    }

    @Test fun sevenDaysEvenEmptyAndNothingFromAnotherWeek() {
        val days = days(Release(1, 1, 6, at(20, 23, 59)), Release(2, 1, 7, at(21, 0)), Release(3, 1, 8, at(27, 23, 59)), Release(4, 1, 9, at(28, 0)))
        assertEquals(week, days.map { it.date })
        assertEquals(listOf(listOf(7), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), listOf(8)), days.map { day -> day.episodes.map { it.episode } })
    }

    @Test fun everyEpisodeOfADayInOrder() {
        val releases = arrayOf(Release(3, 2, 6, at(26, 18)), Release(5, 1, 8, at(26, 17)), Release(4, 1, 7, at(26, 17)), Release(4, 1, 7, at(26, 17)), Release(9, 77, 1, at(26, 9)))
        // La sortie rendue deux fois n'apparaît qu'une fois ; la série 77 n'est plus dans la liste
        assertEquals(listOf(1 to 7, 1 to 8, 2 to 6), days(*releases)[5].episodes.map { it.series.id to it.episode })
    }

    @Test fun theDayIsTheOneOfThePhone() {
        // Dimanche 00:30 au Japon : samedi 16:30 à Paris
        val tokyo = LocalDateTime.of(2026, 12, 27, 0, 30).atZone(ZoneId.of("Asia/Tokyo")).toInstant().toEpochMilli()
        assertEquals(LocalDateTime.of(2026, 12, 26, 16, 30), days(Release(1, 1, 6, tokyo))[5].episodes.single().japan)
    }

    @Test fun anHourAfterJapanOnAKnownPlatformOnly() {
        // Même jour que la diffusion japonaise, comme l'extension, même si l'estimation passe minuit
        val (known, unknown) = days(Release(1, 1, 6, at(26, 23, 30)), Release(2, 2, 6, at(26, 23, 30)))[5].episodes
        assertEquals(LocalDateTime.of(2026, 12, 27, 0, 30), known.estimate)
        assertEquals(null, unknown.estimate)
    }

    @Test fun seenOutOrUpcoming() {
        fun state(series: Series, episode: Int, now: Long) = days(Release(1, series.id, episode, at(26, 17)), now = now)[5].episodes.single().state
        assertEquals("vu en avance", ReleaseState.SEEN, state(linked, 5, at(26, 9)))
        assertEquals(ReleaseState.UPCOMING, state(linked, 6, at(26, 9)))
        assertEquals("diffusé au Japon, pas encore sur la plateforme", ReleaseState.UPCOMING, state(linked, 6, at(26, 17, 59)))
        assertEquals(ReleaseState.OUT, state(linked, 6, at(26, 18)))
        assertEquals(ReleaseState.OUT, state(bare, 6, at(26, 17)))
    }

    @Test fun aWeekWithATimeChange() {
        // Dimanche 25 octobre 2026 : 25 heures à Paris
        val days = weekOf(LocalDate.of(2026, 10, 25), DayOfWeek.MONDAY)
        val late = LocalDateTime.of(2026, 10, 25, 23, 30).atZone(paris).toInstant().toEpochMilli()
        assertEquals(1, listOf(Release(1, 1, 6, late)).byDay(days, listOf(linked), late, paris).last().episodes.size)
    }
}
