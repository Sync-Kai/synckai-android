package app.synckai.android.data

import app.synckai.android.core.list.Origin
import app.synckai.android.core.list.AnimeList
import app.synckai.android.core.list.ListAnime
import app.synckai.android.core.list.MediaReview
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeCharacter
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.Ranking
import app.synckai.android.core.list.RelatedAnime
import app.synckai.android.core.list.Relation
import app.synckai.android.core.list.StaffMember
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
class AniListPageTest {
    private fun page(media: String) = parseAnimePage(apiJson.parseToJsonElement("""{"Media":$media}""").jsonObject)

    @Test fun wholePage() {
        val page = page(
            """{"id":154587,"idMal":52991,"title":{"userPreferred":"Sousou no Frieren","english":"Frieren: Beyond Journey’s End"},"coverImage":{"extraLarge":"https://x/c.jpg","color":"#d6bb1a"},
            "bannerImage":"http://x/b.jpg","format":"TV","season":"FALL","seasonYear":2023,"startDate":{"year":2023},"episodes":28,"duration":24,"averageScore":91,"genres":["Drama"],"status":"RELEASING",
            "description":"An elf.<br>~!Spoiler!~","nextAiringEpisode":{"episode":6,"airingAt":1798340000},"studios":{"nodes":[{"name":"MADHOUSE"}]},
            "externalLinks":[{"url":"https://www.crunchyroll.com/series/x"},{"url":"https://twitter.com/x"}],"mediaListEntry":{"status":"CURRENT","progress":5,"repeat":0,"notes":" Très beau. ","score":8.5,"startedAt":{"year":2026,"month":12,"day":3},"completedAt":{"year":null},"customLists":{"S (9.5-10)":true,"À revoir":false}},"meanScore":89,
            "producers":{"nodes":[{"id":17,"name":"Aniplex"}]},"stats":{"statusDistribution":[{"status":"PLANNING","amount":4},{"status":"CURRENT","amount":9}]},"reviews":{"nodes":[{"id":3,"summary":"Beau","score":90,"rating":41,"ratingAmount":50,"user":{"id":7,"name":"A"}},{"id":4,"summary":null}]},"harsh":{"nodes":[{"id":5,"summary":"Long","score":20,"user":null}]}}""",
        )!!
        assertEquals("Frieren: Beyond Journey’s End", page.english)
        assertEquals("https://x/c.jpg", page.cover)
        assertNull("http seulement", page.banner)
        assertEquals(AnimeSeason.FALL to 2023, page.season to page.year)
        assertEquals("An elf.", page.synopsis)
        assertEquals("MADHOUSE", page.studio)
        assertEquals(AiringStatus.RELEASING, page.airing)
        assertEquals(NextEpisode(6, 1_798_340_000_000), page.next)
        assertEquals(listOf(Platform.CRUNCHYROLL), page.links.map { it.platform })
        assertEquals(ListEntry(ListStatus.CURRENT, 5) to "Très beau.", page.listed to page.comment)
        assertEquals(Triple(8.5, PartialDate(2026, 12, 3), null), Triple(page.myScore, page.startedOn, page.finishedOn))
        assertEquals(mapOf("S (9.5-10)" to true, "À revoir" to false), page.customLists)
        assertEquals(listOf(ListStatus.CURRENT to 9, ListStatus.PLANNING to 4), page.details.statuses.toList())
        assertEquals(listOf(MediaReview(3, "A", "Beau", 90, 7, 41, 50)) to "Aniplex", page.details.reviews to page.details.producers.single().name)
        assertEquals(listOf(MediaReview(5, "", "Long", 20)), page.details.harsh)
    }

    @Test fun wholeReview() {
        val read = parseCritique(apiJson.parseToJsonElement("""{"Review":{"id":3,"summary":" Beau ","body":"~~~Très~~~","score":90,"rating":41,"ratingAmount":50,"createdAt":1700000000,"user":{"id":7,"name":"A","avatar":{"medium":"https://x/a.png"}}}}""").jsonObject)!!
        assertEquals(listOf("Beau", "~~~Très~~~", 90, 41, 50, 1_700_000_000_000L, 7), listOf(read.summary, read.body, read.score, read.found, read.votes, read.at, read.member.id))
        assertNull(parseCritique(apiJson.parseToJsonElement("""{"Review":null}""").jsonObject))
    }

    @Test fun readsMyLists() {
        fun lists(collection: String) = parseOwnLists(apiJson.parseToJsonElement("""{"MediaListCollection":$collection}""").jsonObject)
        val entry = """{"progress":12,"score":9.5,"createdAt":1700000000,"completedAt":{"year":null},"media":{"startDate":{"year":2020},"id":1,"episodes":12,"duration":24,"format":"TV","averageScore":91,"genres":["Drama"],"title":{"userPreferred":"X"},"coverImage":{"medium":"https://x/m.jpg"}}}"""
        val read = lists("""{"user":{"mediaListOptions":{"animeList":{"customLists":["S+","S"]}}},"lists":[{"name":"Completed","isCustomList":false,"status":"COMPLETED","entries":[$entry]},{"name":"S","isCustomList":true,"status":null,"entries":[$entry]}]}""")!!
        assertEquals(listOf("S+" to 0, "S" to 1, null to 1), read.map { it.name to it.animes.size })
        assertEquals(ListAnime(1, "X", "https://x/m.jpg", 12, 12, 9.5, null, 24, "TV", listOf("Drama"), 91, 1_700_000_000_000L, 2020, dated = false), read.last().animes.single())
        val animes = listOf(ListAnime(1, "Boku no Hero Academia", english = "My Hero Academia"), ListAnime(2, "Pokémon"))
        assertEquals(listOf(listOf(1), listOf(1), listOf(2), emptyList(), listOf(1, 2)), listOf("academia  HERO", "my", "pokemon", "my pokemon", " ").map { words -> animes.matching(words).map { it.id } })
        assertEquals("aucune liste", emptyList<AnimeList>(), lists("""{"user":{"mediaListOptions":{"animeList":{"customLists":[]}}},"lists":[]}"""))
        assertNull(lists("""{"lists":"x"}"""))
        assertEquals("sans liste, AniList rend un tableau", emptyMap<String, Boolean>(), page("""{"id":3,"mediaListEntry":{"status":"CURRENT","customLists":[]}}""")?.customLists)
    }

    @Test fun almostEmptyPage() {
        val page = page("""{"id":3,"title":{"userPreferred":"Film","english":"FILM"},"startDate":{"year":2027},"season":"FALL","status":null,"mediaListEntry":null}""")!!
        assertNull("le même titre", page.english)
        assertEquals(null to 2027, page.season to page.year)
        assertNull(page.listed)
        assertNull(page("null"))
    }

    @Test fun details() {
        val details = page(
            """{"id":1,"title":{"userPreferred":"Sousou no Frieren","english":"Frieren","native":"葬送のフリーレン"},"synonyms":["Frieren","Frieren at the Funeral","Фрирен","芙莉蓮",""],"averageScore":91,"source":"MANGA",
            "startDate":{"year":2023,"month":9,"day":29},"endDate":{"year":2024,"month":3,"day":null},"popularity":400000,"favourites":0,"trailer":{"id":"qgQY_UTtbCA","site":"youtube"},
            "rankings":[{"rank":1,"type":"RATED","allTime":false,"season":"FALL","year":2023},{"rank":2,"type":"RATED","allTime":true,"season":null,"year":null},{"rank":7,"type":"POPULAR","allTime":false,"season":null,"year":2023},{"rank":140,"type":"POPULAR","allTime":true}],
            "tags":[{"name":"Travel","rank":80,"isMediaSpoiler":false,"isGeneralSpoiler":false},{"name":"Elf","rank":96},{"name":"Death","rank":99,"isMediaSpoiler":true}],
            "stats":{"scoreDistribution":[{"score":90,"amount":3},{"score":100,"amount":5}]},
            "characters":{"edges":[{"role":"MAIN","node":{"name":{"full":"Frieren"},"image":{"medium":"https://x/f.png"}},"voiceActors":[{"name":{"full":"Atsumi Tanezaki"}}]},{"role":"SUPPORTING","node":{"name":{"full":"Himmel"},"image":null},"voiceActors":[]}]},
            "staff":{"edges":[{"role":"Director ","node":{"name":{"full":"Keiichirou Saitou"}}}]},
            "relations":{"edges":[{"relationType":"SOURCE","node":{"id":9,"type":"MANGA","title":{"userPreferred":"Manga"}}},{"relationType":"SEQUEL","node":{"id":2,"type":"ANIME","title":{"userPreferred":"Season 2"},"coverImage":{"large":"https://x/2.jpg"}}},{"relationType":"CHARACTER","node":{"id":3,"type":"ANIME"}}]}}""",
        )!!.details
        assertEquals("葬送のフリーレン" to listOf("Frieren at the Funeral"), details.native to details.otherTitles)
        assertEquals(PartialDate(2023, 9, 29) to PartialDate(2024, 3), details.start to details.end)
        assertEquals(400_000 to null, details.popularity to details.favourites)
        assertEquals("le plus large, dans les cent premiers", listOf(Ranking(2, false), Ranking(7, true, year = 2023)), details.rankings)
        assertEquals("sans révélation", listOf(AnimeTag("Elf", 96), AnimeTag("Travel", 80)), details.tags)
        assertEquals(listOf(0, 3, 5), listOf(1, 9, 10).map { details.scores[it] })
        assertEquals(listOf(AnimeCharacter("Frieren", "https://x/f.png", true, "Atsumi Tanezaki"), AnimeCharacter("Himmel", null, false, null)), details.characters)
        assertEquals(listOf(StaffMember("Keiichirou Saitou", "Director")), details.staff)
        assertEquals("https://www.youtube.com/watch?v=qgQY_UTtbCA", details.trailer)
        assertEquals(listOf(RelatedAnime(2, "Season 2", "https://x/2.jpg", Relation.SEQUEL)), details.related)
        assertEquals("le manga d'origine", 9 to "Manga", details.origin?.let { it.id to it.title })
        assertEquals("sans compte, ou pas aimé", false, details.loved)
    }

    @Test fun theOriginalWork() {
        fun origin(node: String) = page("""{"id":1,"isFavourite":true,"relations":{"edges":[{"relationType":"SOURCE","node":$node}]}}""")!!.details
        // One Piece, le 30/12/2026 : quatre œuvres d'origine, le manga en deuxième
        val several = listOf(100001 to 1353, 100002 to 240404, 100003 to 6512, 100004 to 1620).joinToString("""},{"relationType":"SOURCE","node":""") { (id, popularity) -> """{"id":$id,"type":"MANGA","popularity":$popularity}""" }
        assertEquals(100002, origin(several).origin?.id)
        val details = origin("""{"id":9,"type":"MANGA","format":"NOVEL","status":"RELEASING","chapters":null,"volumes":12,"startDate":{"year":2019},"endDate":{"year":null},"title":{"userPreferred":"Roman"},"coverImage":{"large":"https://x/n.jpg"},"mediaListEntry":{"status":"PLANNING"}}""")
        assertEquals(Origin(9, "Roman", "https://x/n.jpg", "NOVEL", AiringStatus.RELEASING, null, 12, 2019, null, ListStatus.PLANNING), details.origin)
        assertEquals(true, details.loved)
        assertNull("pour adultes", origin("""{"id":9,"type":"MANGA","isAdult":true}""").origin)
    }
}
