package app.synckai.android.data

import app.synckai.android.core.profile.VoicedRole
import app.synckai.android.core.profile.AnimeCast
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.service.AnnouncedState
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.ListedAnime
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Release
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AniListListTest {
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject

    @Test fun readsTheFinishedSeriesOnce() {
        val entry = """{"status":"COMPLETED","score":8.5,"completedAt":{"year":2026,"month":3,"day":null},"media":{"id":1,"isAdult":true,"episodes":12,"duration":24,"genres":["Drama"],"tags":[{"name":"Volleyball","rank":95}],"title":{"userPreferred":"A"},"coverImage":{"large":"https://img/a.jpg"}}}"""
        val planned = """{"status":"PLANNING","score":0,"completedAt":{"year":null,"month":null,"day":null},"media":{"id":2,"episodes":null,"duration":null,"genres":[],"title":{"userPreferred":"B"},"coverImage":{"large":null}}}"""
        assertEquals(
            listOf(
                YearEntry(1, "A", "https://img/a.jpg", ListStatus.COMPLETED, 8.5, 12, 24, listOf("Drama"), PartialDate(2026, 3), listOf(AnimeTag("Volleyball", 95)), adult = true),
                YearEntry(2, "B", null, ListStatus.PLANNING),
            ),
            parseYear(json("""{"MediaListCollection":{"lists":[{"entries":[$entry,$planned]},{"entries":[$entry]}]}}""")),
        )
        assertNull(parseYear(json("""{"MediaListCollection":null}""")))
    }

    @Test fun voicesAndStudios() {
        val edge = """{"node":{"name":{"full":"Ida"},"image":{"medium":"https://x/c.png"}},"voiceActors":[{"id":7,"name":{"full":"Voix"},"image":{"large":"https://x/v.png"}}]}"""
        val media = """{"id":1,"studios":{"nodes":[{"name":"Producteur","isAnimationStudio":false},{"name":"Studio","isAnimationStudio":true}]},"characters":{"edges":[$edge,{"node":{"name":{"full":"Muet"}},"voiceActors":[]}]}}"""
        assertEquals(listOf(AnimeCast(1, listOf(VoicedRole(7, "Voix", "https://x/v.png", "Ida", "https://x/c.png")), "Studio")), parseCast(json("""{"Page":{"media":[$media]}}""")))
    }

    @Test fun readsTheSeriesInProgress() {
        val entry = """{"status":"CURRENT","progress":5,"score":0,"updatedAt":1798340000,"media":{"id":1,"episodes":28,"duration":24,"status":"RELEASING","title":{"userPreferred":"Frieren"},
            "coverImage":{"extraLarge":"https://s4.anilist.co/a.jpg","color":"#aabbcc"},"nextAiringEpisode":{"episode":7,"airingAt":1798350000},
            "externalLinks":[{"url":"https://www.netflix.com/title/1"},{"url":"https://animationdigitalnetwork.fr/video/frieren"},{"url":"https://evil.example/crunchyroll.com"},{"url":"http://www.crunchyroll.com/frieren"},{"url":null}]}}"""
        val bare = """{"status":"REPEATING","progress":null,"media":{"id":2,"episodes":null,"status":"NEW","title":{"userPreferred":null},"coverImage":null,"nextAiringEpisode":null}}"""
        val expected = Series(
            1, "Frieren", "https://s4.anilist.co/a.jpg", 5, 28, 24, 1_798_340_000_000, NextEpisode(7, 1_798_350_000_000), AiringStatus.RELEASING, ListStatus.CURRENT, null,
            listOf(PlatformLink(Platform.CRUNCHYROLL, "https://www.crunchyroll.com/frieren"), PlatformLink(Platform.ADN, "https://animationdigitalnetwork.fr/video/frieren"), PlatformLink(Platform.NETFLIX, "https://www.netflix.com/title/1")),
            color = "#aabbcc",
        )
        // La même série peut être aussi dans une liste personnalisée
        val data = json("""{"MediaListCollection":{"lists":[{"entries":[$entry]},{"entries":[$entry,$bare]}]}}""")
        assertEquals(listOf(expected, Series(2, "#2", status = ListStatus.REPEATING)), parseWatching(data))
        assertEquals(emptyList<Series>(), parseWatching(json("""{"MediaListCollection":{"lists":[]}}""")))
        assertNull(parseWatching(json("""{"MediaListCollection":null}""")))
    }

    @Test fun readsTheReleasesOfTheWeek() {
        val nodes = """{"id":11,"mediaId":1,"episode":6,"airingAt":1798300800},{"id":12,"mediaId":1,"episode":7,"airingAt":1798300800}"""
        val releases = listOf(Release(11, 1, 6, 1_798_300_800_000), Release(12, 1, 7, 1_798_300_800_000))
        assertEquals(ReleasePage(releases, more = true), parseReleases(json("""{"Page":{"pageInfo":{"hasNextPage":true},"airingSchedules":[$nodes]}}""")))
        assertEquals(ReleasePage(emptyList(), more = false), parseReleases(json("""{"Page":{"pageInfo":null,"airingSchedules":[]}}""")))
        // Une réponse sans calendrier est un échec, pas une semaine vide
        assertNull(parseReleases(json("""{"Page":{"pageInfo":{"hasNextPage":false}}}""")))
        assertNull(parseReleases(json("""{"Page":null}""")))
    }

    @Test fun readsTheAnnouncedSeries() {
        fun media(id: Int, status: String, type: String = "ANIME") = """{"id":$id,"type":"$type","format":"TV","status":"$status","title":{"userPreferred":"Série $id"},"coverImage":{"medium":"https://s4.anilist.co/$id.jpg"},"startDate":{"year":2027,"month":1,"day":null},"season":"WINTER","seasonYear":2027}"""
        val upcoming = Upcoming(1, "Série 1", "https://s4.anilist.co/1.jpg", "TV", false, 2027, 1, null, AnimeSeason.WINTER, 2027)
        val list = json("""{"MediaListCollection":{"lists":[{"entries":[{"status":"PLANNING","media":${media(1, "NOT_YET_RELEASED")}},{"status":"COMPLETED","media":${media(2, "FINISHED")}}]}]}}""")
        assertEquals(listOf(ListedAnime(1, ListStatus.PLANNING, upcoming), ListedAnime(2, ListStatus.COMPLETED, null)), parseWholeList(list))
        // Seules les suites animées pas encore terminées comptent
        fun edge(type: String, node: String) = """{"relationType":"$type","node":$node}"""
        val edges = listOf(edge("SEQUEL", media(1, "NOT_YET_RELEASED")), edge("PREQUEL", media(3, "RELEASING")), edge("SEQUEL", media(4, "NOT_YET_RELEASED", "MANGA")), edge("SEQUEL", media(5, "FINISHED")))
        assertEquals(listOf(upcoming.copy(sequelOf = "Série 0")), parseSequels(json("""{"Page":{"media":[{"title":{"userPreferred":"Série 0"},"relations":{"edges":[${edges.joinToString(",")}]}}]}}""")))
        assertNull(parseSequels(json("""{"Page":null}""")))
    }

    /** MyAnimeList seul : les fiches se retrouvent par leur numéro MyAnimeList. */
    @Test fun readsTheAnnouncedFromAMalList() {
        fun media(id: Int, status: String, more: String = "") = """{"id":$id,"idMal":${id * 10},"type":"ANIME","format":"TV","status":"$status"$more}"""
        val sequel = ""","relations":{"edges":[{"relationType":"SEQUEL","node":${media(3, "NOT_YET_RELEASED")}}]}"""
        val data = json("""{"Page":{"media":[${media(1, "FINISHED", sequel)},${media(2, "NOT_YET_RELEASED")},${media(4, "FINISHED")}]}}""")
        val listed = parseMalSources(data, mapOf(10 to ListStatus.COMPLETED, 20 to ListStatus.PLANNING))!!
        assertEquals("hors de la liste : ignorée", listOf(1 to ListStatus.COMPLETED, 2 to ListStatus.PLANNING), listed.map { it.id to it.status })
        assertEquals(listOf(null, 20), listed.map { it.upcoming?.malId })
        assertEquals(listOf(3 to 30), parseSequels(data)!!.map { it.id to it.malId })
        assertNull(parseMalSources(json("""{"Page":null}"""), emptyMap()))
        val known = Announced(Upcoming(3, "Suite", format = "TV", malId = 30))
        val unknown = Announced(Upcoming(3, "Suite", format = "TV"))
        assertEquals("sans numéro MyAnimeList, rien à ajouter chez lui", listOf(true, false, true), listOf(AnnouncedState(mal = true).canAdd(known), AnnouncedState(mal = true).canAdd(unknown), AnnouncedState().canAdd(unknown)))
    }

    @Test fun readsTheProfileAndTheSavedEntry() {
        assertEquals(Viewer(9, ListOptions(ScoreFormat.POINT_5)), parseViewer(json("""{"Viewer":{"id":9,"mediaListOptions":{"scoreFormat":"POINT_5"}}}""")))
        assertEquals(ListEntry(ListStatus.PAUSED, 4), parseSaved(json("""{"SaveMediaListEntry":{"status":"PAUSED","progress":4,"repeat":0}}""")))
        assertNull(parseSaved(json("""{"SaveMediaListEntry":null}""")))
    }
}
