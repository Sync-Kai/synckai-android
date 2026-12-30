package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class WidgetPlanTest {
    private val zone = ZoneId.of("Europe/Brussels")
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
    private val crunchyroll = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/x"))
    private val frieren = Series(1, "Frieren", progress = 10, episodes = 12, next = NextEpisode(11, at(28, 17)), links = crunchyroll)
    private val slime = Series(2, "Slime", progress = 3, next = NextEpisode(5, at(30, 15)), links = crunchyroll, updatedAt = 5)
    private val rail = Series(3, "Rail", progress = 7, episodes = 12, airing = AiringStatus.FINISHED, updatedAt = 9)
    private val releases = listOf(Release(10, 1, 11, at(28, 17)), Release(20, 2, 5, at(30, 15)))
    private fun plan(now: Long, series: List<Series> = listOf(frieren, slime, rail)) = releases.widgetPlan(series, Delays(), now, zone)

    /** Une heure après le Japon : l'heure de Crunchyroll dans l'Agenda. */
    @Test fun tonightThenTheRest() {
        val plan = plan(at(28, 14))
        assertEquals(listOf(WidgetCard(frieren, 11, at(28, 18))), plan.today)
        assertEquals(listOf(rail to 5, slime to 1), plan.others.map { it.series to it.toSee })
        assertEquals(listOf(11, 5), plan.week.map { it.episode })
        assertEquals(at(28, 17), plan.changesAt)
        assertFalse(plan.today.single().soon(at(28, 14)))
    }

    /** Diffusé au Japon à 17 h, sur la plateforme à 18 h : il sort bientôt, il n'est pas encore à voir. */
    @Test fun notYetOnThePlatform() {
        val now = at(28, 17, 12)
        val plan = plan(now)
        assertTrue(plan.today.single().soon(now))
        assertFalse(plan.today.single().out)
        assertEquals(listOf(3, 2), plan.others.map { it.series.id })
        assertEquals(at(28, 18), plan.changesAt)
    }

    @Test fun availableForADay() {
        assertTrue(plan(at(28, 18)).today.single().out)
        assertEquals(at(28, 18), plan(at(29, 10)).today.single().at)
        // Le lendemain soir, il rejoint les séries à rattraper
        val after = plan(at(29, 19))
        assertEquals(emptyList<WidgetCard>(), after.today)
        assertEquals(listOf(3, 2, 1), after.others.map { it.series.id })
        assertEquals(slime, after.next?.series)
        assertEquals(at(30, 0), after.changesAt)
    }

    @Test fun seenEpisodesLeave() {
        val plan = plan(at(28, 19), listOf(frieren.copy(progress = 11)))
        assertEquals(WidgetPlan(emptyList(), emptyList(), emptyList(), at(29, 0)), plan)
    }

    /** Deux épisodes le même soir : le premier à voir, une seule fois. */
    @Test fun twoEpisodesTogether() {
        val both = releases + Release(11, 1, 12, at(28, 17))
        val series = listOf(frieren.copy(next = NextEpisode(12, at(28, 17))))
        assertEquals(listOf(11), both.widgetPlan(series, Delays(), at(28, 19), zone).today.map { it.episode })
        assertEquals(listOf(11, 12), both.widgetPlan(series, Delays(), at(28, 19), zone).week.map { it.episode })
    }
}
