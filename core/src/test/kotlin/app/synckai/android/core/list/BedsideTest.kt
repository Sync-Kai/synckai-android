package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class BedsideTest {
    private val zone = ZoneId.of("Europe/Brussels")
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()
    private fun time(now: Long, alarm: Long? = null, rang: Long? = null, dawn: Boolean = true) = sky(now, alarm, rang, dawn, zone).time

    @Test fun nightWithoutAnAlarm() {
        assertEquals(SkyTime.DAY, time(at(29, 22, 59)))
        assertEquals(SkyTime.NIGHT, time(at(29, 23)))
        assertEquals(SkyTime.NIGHT, time(at(30, 6, 59)))
        assertEquals(SkyTime.DAY, time(at(30, 7)))
    }

    @Test fun theDayBreaksBeforeTheAlarm() {
        val alarm = at(30, 7, 30)
        assertEquals(SkyTime.NIGHT, time(at(30, 7, 5), alarm))
        assertEquals(Sky(SkyTime.DAWN, 0f), sky(at(30, 7, 10), alarm, null, true, zone))
        assertEquals(Sky(SkyTime.DAWN, 0.5f), sky(at(30, 7, 20), alarm, null, true, zone))
        assertEquals(SkyTime.NIGHT, time(at(30, 7, 20), alarm, dawn = false))
    }

    /** Le réveil a sonné à 5 h 30 : Android ne donne plus que celui du lendemain, ou le rappel dans dix minutes. */
    @Test fun afterTheAlarm() {
        assertEquals(SkyTime.DAY, time(at(30, 5, 31), alarm = at(31, 5, 30), rang = at(30, 5, 30)))
        assertEquals(SkyTime.DAY, time(at(30, 5, 31), alarm = at(30, 5, 40), rang = at(30, 5, 30)))
        assertEquals(SkyTime.NIGHT, time(at(31, 1), alarm = at(31, 5, 30), rang = at(30, 5, 30)))
    }

    @Test fun otherAlarmsChangeNothing() {
        // Sieste, médicament de la nuit, rendez-vous de fin de matinée
        assertEquals(SkyTime.DAY, time(at(30, 14), alarm = at(30, 14, 10)))
        assertEquals(SkyTime.NIGHT, time(at(30, 2, 1), alarm = null, rang = at(30, 2)))
        assertEquals(SkyTime.DAY, time(at(30, 9), alarm = at(30, 11, 30)))
        assertEquals(SkyTime.DAY, time(at(30, 9), alarm = at(31, 7)))
    }

    @Test fun onlyTodayInTheSky() {
        val links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/x"))
        val frieren = Series(1, "Frieren", progress = 10, links = links)
        val slime = Series(2, "Slime", progress = 3, links = links)
        val releases = listOf(Release(10, 1, 11, at(30, 9)), Release(11, 1, 12, at(30, 10)), Release(20, 2, 4, at(30, 23)), Release(21, 2, 3, at(30, 8)))
        val now = at(30, 14, 30)
        val cards = releases.widgetPlan(listOf(frieren, slime), Delays(), now, zone).skyCards(now, zone)
        // Une heure après le Japon ; le 4 de Slime ne sort qu'à minuit
        assertEquals(listOf(11), cards.map { it.card.episode })
        assertEquals(true, cards.single().card.out)
        assertEquals(3f / 17, cards.single().place, 0.001f)
        assertEquals(0f, skyPlace(at(30, 5), zone), 0f)
    }

    /** Aperçu du matin ouvert l'après-midi : rien n'est encore sorti, et l'inverse le soir. */
    @Test fun aPreviewHasItsOwnHour() {
        val frieren = Series(1, "Frieren", progress = 10, links = listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/x")))
        val plan = listOf(Release(10, 1, 11, at(30, 9))).widgetPlan(listOf(frieren), Delays(), at(30, 14), zone)
        assertEquals(null, plan.next)
        assertEquals(11, plan.at(at(30, 7)).next?.episode)
        assertEquals(false, plan.at(at(30, 7)).skyCards(at(30, 7), zone).single().card.out)
        assertEquals(null, plan.at(at(30, 7)).at(at(30, 16)).next)
    }
}
