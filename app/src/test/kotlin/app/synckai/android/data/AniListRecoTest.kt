package app.synckai.android.data

import app.synckai.android.core.list.Liked
import app.synckai.android.core.list.RatedEntry
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.recommend
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** `recommendations.json` : réponse d'AniList capturée pour l'extension (Frieren, Kaguya-sama, Slime et Vinland Saga). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AniListRecoTest {
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
    private val liked = listOf(154587 to 10.0, 101348 to 9.0, 140960 to 9.0, 108465 to 8.0).map { Liked(it.first, it.second, rated = true) }
    private val page = parseRecommendations(json(javaClass.getResource("/recommendations.json")!!.readText()), liked)!!

    private fun ids(vararg list: RatedEntry, dismissed: Set<Int> = emptySet()) = recommend(page.seeds, page.found, list.toList(), dismissed).map { it.card.id }

    @Test fun drawsFromTheCapturedReply() {
        assertEquals(liked.map { it.id }, page.seeds.map { it.liked.id })
        assertEquals(1, ids().count { it == 114535 })
        assertTrue(101280 in ids())
        val without = ids(RatedEntry(21827, ListStatus.COMPLETED, null), dismissed = setOf(153518))
        assertFalse(21827 in without || 153518 in without)
    }

    @Test fun aSequelWaitsForItsPrequel() {
        assertFalse(108511 in ids() || 125367 in ids())
        val seen = ids(RatedEntry(161802, ListStatus.COMPLETED, null))
        assertTrue(108511 in seen)
        assertFalse(125367 in seen)
    }

    /** Vu sur AniList : ONE PIECE désigne « Gyojin Tou-hen » comme résumé, qui ne connaît que son œuvre d'origine. */
    @Test fun recapsAreNamedByTheirSeries() {
        val arc = """{"id":183423,"format":"TV","relations":{"edges":[{"relationType":"PARENT","node":{"id":21}},{"relationType":"PREQUEL","node":{"id":182469}}]}}"""
        val candidate = parseSeason(json("""{"Page":{"media":[$arc]}}"""))!!.single()
        assertEquals(listOf(21), candidate.parents)
        assertEquals(listOf(182469), candidate.prequels)
        val series = """{"relations":{"edges":[{"relationType":"SUMMARY","node":{"id":183423}},{"relationType":"SIDE_STORY","node":{"id":182469}}]}}"""
        assertEquals(setOf(183423), parseRecaps(json("""{"Page":{"media":[$series]}}""")))
    }

    @Test fun plannedAnimes() {
        fun entry(id: Int, more: String = "", at: Int = 5) = """{"createdAt":$at,"media":{"id":$id,"title":{"userPreferred":"A$id"}$more}}"""
        val sequel = ""","relations":{"edges":[{"relationType":"PREQUEL","node":{"id":1}}]}"""
        val entries = listOf(entry(1), entry(2, sequel), entry(3, ""","status":"NOT_YET_RELEASED""""), entry(4, ""","isAdult":true"""), entry(5, at = 0)).joinToString()
        val items = parsePlanned(json("""{"MediaListCollection":{"lists":[{"entries":[$entries]},{"entries":[$entries]}]}}"""))!!
        assertEquals("ni suite, ni à venir, ni adulte, ni doublon", listOf(1 to 5000L, 5 to null), items.map { it.card.id to it.since })
    }

    @Test fun scoresOutOfTen() {
        val entries = """[{"status":"COMPLETED","score":85,"media":{"id":1}},{"status":"PLANNING","score":0,"media":{"id":2}}]"""
        val list = parseRatedList(json("""{"MediaListCollection":{"lists":[{"entries":$entries},{"entries":$entries}]}}"""), ScoreFormat.POINT_100)
        assertEquals(listOf(RatedEntry(1, ListStatus.COMPLETED, 8.5), RatedEntry(2, ListStatus.PLANNING, null)), list)
    }

    @Test fun adultSeedsAndUnsafeImagesAreDropped() {
        val card = """{"id":3,"title":{"userPreferred":"A"},"averageScore":80,"coverImage":{"large":"http://x/y.jpg","color":"#aabbcc"},"tags":[{"name":"Magic","rank":90},{"name":"Twist","rank":90,"isMediaSpoiler":true},{"name":"School","rank":30}]}"""
        val reply = parseRecommendations(json("""{"Page":{"media":[{"id":154587,"isAdult":true,"recommendations":{"nodes":[]}}]}}"""), liked)!!
        assertTrue(reply.seeds.isEmpty())
        val found = parseSeason(json("""{"Page":{"media":[$card]}}"""))!!.single().card
        assertEquals(null, found.cover)
        assertEquals(listOf("Magic"), found.tags)
    }

    @Test fun friendScores() {
        val page = parseFriendScores(json("""{"Page":{"pageInfo":{"hasNextPage":true},"mediaList":[{"mediaId":50,"status":"COMPLETED","progress":12,"score":9.5,"user":{"id":7,"name":"A","avatar":null}},null,{"mediaId":51,"status":"CURRENT","score":0,"user":null}]}}"""))!!
        assertEquals(true, page.more)
        assertEquals(listOf(50 to 9.5), page.scores.map { (anime, friend) -> anime to friend.score })
    }
}
