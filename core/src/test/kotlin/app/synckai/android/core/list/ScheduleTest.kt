package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class ScheduleTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val monday = LocalDate.of(2026, 12, 21)
    private val week = weekOf(monday, DayOfWeek.MONDAY)
    private val linked = Series(1, "Frieren", progress = 5, links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/frieren")))
    private val bare = Series(2, "Sans lien", progress = 5)

    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(paris).toInstant().toEpochMilli()
    private fun days(vararg releases: Release, delays: Map<Int, Int> = emptyMap(), platforms: Map<Platform, Int> = emptyMap()) = releases.toList().byDay(week, listOf(linked, bare), Delays(delays, platforms), paris)

    /** Capture de l'extension : le dimanche 27, l'Agenda montre du lundi 21 au dimanche 27. */
    @Test fun theWeekStartsOnTheFirstDayOfTheLanguage() {
        val sunday = LocalDate.of(2026, 12, 27)
        assertEquals(week, weekOf(sunday, DayOfWeek.MONDAY))
        assertEquals(sunday, weekOf(sunday, DayOfWeek.SUNDAY).first())
    }

    /** Une semaine à cheval sur deux mois est rangée dans celui de son milieu. */
    @Test fun sixWeeksCoverAMonth() {
        val weeks = calendarOf(YearMonth.of(2026, 12), DayOfWeek.MONDAY)
        assertEquals(6, weeks.size)
        assertEquals(LocalDate.of(2026, 11, 30), weeks.first().first())
        assertEquals(LocalDate.of(2027, 1, 10), weeks.last().last())
        assertEquals(YearMonth.of(2026, 12), monthOf(weeks[4]))
        assertEquals(YearMonth.of(2027, 1), monthOf(weeks[5]))
    }

    @Test fun sevenDaysEvenEmptyAndNothingFromAnotherWeek() {
        val days = days(Release(1, 1, 6, at(20, 23, 59)), Release(2, 1, 7, at(21, 0)), Release(3, 1, 8, at(27, 23, 59)), Release(4, 1, 9, at(28, 0)))
        assertEquals(week, days.map { it.date })
        assertEquals(listOf(listOf(7), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), listOf(8)), days.map { day -> day.episodes.map { it.episode } })
    }

    @Test fun fivePanelsAtMostAndNothingSeen() {
        val releases = (1..8).map { Release(it, 1, it, at(20 + minOf(it, 7), 9)) }.toTypedArray()
        // Vu jusqu'au 5
        assertEquals(listOf(6, 7, 8), days(*releases).panels().map { it.episode })
        assertEquals(PANELS, days(*(6..14).map { Release(it, 1, it, at(22, it)) }.toTypedArray()).panels().size)
        // Semaine toute vue
        assertEquals(listOf(1, 2), days(*releases.copyOf(2).requireNoNulls()).panels().map { it.episode })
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

    @Test fun theDelayOfASeriesReplacesTheDefault() {
        val (known, unknown) = days(Release(1, 1, 6, at(26, 17)), Release(2, 2, 6, at(26, 17)), delays = mapOf(1 to 0, 2 to 1440))[5].episodes
        assertEquals(LocalDateTime.of(2026, 12, 26, 17, 0) to 0, known.estimate to known.delay)
        assertEquals("sans plateforme connue aussi", LocalDateTime.of(2026, 12, 27, 17, 0), unknown.estimate)
    }

    @Test fun theDelayOfThePlatformUnlessTheSeriesHasItsOwn() {
        fun known(delays: Map<Int, Int>) = days(Release(1, 1, 6, at(26, 17)), delays = delays, platforms = mapOf(Platform.CRUNCHYROLL to 90))[5].episodes.single()
        assertEquals(Triple(LocalDateTime.of(2026, 12, 26, 18, 30), null, 90), known(emptyMap()).let { Triple(it.estimate, it.delay, it.usual) })
        assertEquals(LocalDateTime.of(2026, 12, 26, 17, 5), known(mapOf(1 to 5)).estimate)
    }

    @Test fun seenEvenBeforeTheRelease() {
        val (seen, next) = days(Release(1, 1, 5, at(26, 17)), Release(2, 1, 6, at(26, 18)))[5].episodes
        assertTrue(seen.seen)
        assertFalse(next.seen)
    }

    @Test fun titlesArePlatformSearches() {
        assertEquals("Black Clover", searchTitle("Black Clover 2nd Season"))
        assertEquals("BLEACH", searchTitle("BLEACH: Sennen Kessen-hen - Ketsubetsu-tan"))
        assertEquals("Mob Psycho 100", searchTitle("Mob Psycho 100 II"))
        assertEquals("Oshi no Ko", searchTitle("Oshi no Ko Season 2 Part 2"))
        assertEquals("K", searchTitle("K"))
    }

    @Test fun aWeekWithATimeChange() {
        // Dimanche 25 octobre 2026 : 25 heures à Paris
        val days = weekOf(LocalDate.of(2026, 10, 19), DayOfWeek.MONDAY)
        val late = LocalDateTime.of(2026, 10, 25, 23, 30).atZone(paris).toInstant().toEpochMilli()
        assertEquals(1, listOf(Release(1, 1, 6, late)).byDay(days, listOf(linked), Delays(), paris).last().episodes.size)
    }

    /** L'alerte suit l'heure de l'Agenda : une heure après le Japon avec un lien, tout de suite sans lien. */
    @Test fun aNewEpisodeIsAnnouncedAtTheTimeOfTheSchedule() {
        val both = listOf(linked, bare)
        val releases = listOf(Release(10, 1, 6, at(21, 15)), Release(20, 2, 6, at(21, 15)))
        fun new(now: Long, after: Long = at(20, 12), known: Set<Int> = emptySet(), delays: Map<Int, Int> = emptyMap()) =
            releases.newEpisodes(both, Delays(delays), after, now, known).map { it.releaseId }
        assertEquals(listOf(20), new(at(21, 15, 30)))
        assertEquals(listOf(10, 20), new(at(21, 16)))
        assertEquals(listOf(10), new(at(21, 16), known = setOf(20)))
        // Trop ancien, ou avancé par un délai négatif
        assertEquals(listOf(10), new(at(21, 17), after = at(21, 15, 30)))
        assertEquals(listOf(10), new(at(21, 14), delays = mapOf(1 to -120)))
    }

    @Test fun anEpisodeAlreadySeenIsNotAnnounced() {
        val seen = listOf(Release(10, 1, 5, at(21, 15)), Release(11, 99, 1, at(21, 15)))
        assertEquals(emptyList<NewEpisode>(), seen.newEpisodes(listOf(linked), Delays(), 0, at(22, 0), emptySet()))
    }

    @Test fun theAlertWindowCoversEveryDelay() {
        val window = listOf(linked, bare).alertWindow(Delays(mapOf(1 to -60)), after = at(20, 12), now = at(21, 12))
        assertEquals(at(20, 12), window.first)
        assertTrue(at(21, 13) in window)
        assertEquals(at(20, 11), listOf(linked, bare).alertWindow(Delays(), at(20, 12), at(21, 12)).first)
    }
}
