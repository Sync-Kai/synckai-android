package app.synckai.android.data

import app.synckai.android.core.list.ListAnime
import app.synckai.android.core.list.OwnEntry
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.Listed
import app.synckai.android.core.model.Platform
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.AiringStatus
import android.net.Uri
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MalListTest {
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject

    @Test fun onlyTheAnswerToOurRequestIsAccepted() {
        fun read(answer: String) = parseMalRedirect(Uri.parse("synckai://mal$answer"), "abc")
        assertEquals("def.1-2", read("?code=def.1-2&state=abc"))
        assertNull("autre state", read("?code=def&state=autre"))
        assertNull("sans state", read("?code=def"))
        assertNull("refusé", read("?error=access_denied&state=abc"))
        assertNull("vide", read(""))
    }

    @Test fun readsTheTokens() {
        assertEquals(MalGrant("a", "r", 3600), parseMalGrant(json("""{"token_type":"Bearer","expires_in":3600,"access_token":"a","refresh_token":"r"}""")))
        assertNull("sans renouvellement", parseMalGrant(json("""{"expires_in":3600,"access_token":"a"}""")))
        assertNull("erreur", parseMalGrant(json("""{"error":"invalid_grant"}""")))
    }

    @Test fun readsTheListEntry() {
        fun media(entry: String, episodes: Int = 12) = parseMalMedia(json("""{"id":1,"title":"X","num_episodes":$episodes$entry}"""))
        fun entry(status: String, more: String = "") = ""","my_list_status":{"status":"$status","score":0,"num_episodes_watched":3$more}"""
        assertEquals("absente de la liste", ListMedia(12, null), media(""))
        assertEquals("nombre inconnu", ListMedia(null, null), media("", episodes = 0))
        assertEquals(ListMedia(12, ListEntry(ListStatus.PAUSED, 3)), media(entry("on_hold")))
        assertEquals("un revisionnage", ListMedia(12, ListEntry(ListStatus.REPEATING, 3, 2)), media(entry("completed", ""","is_rewatching":true,"num_times_rewatched":2""")))
        assertNull("statut inconnu : rien n'est écrit", media(entry("new")))
    }

    @Test fun writesAsTheExtensionDoes() {
        assertEquals(mapOf("status" to "watching", "is_rewatching" to "false", "num_watched_episodes" to "5"), ListUpdate.Write(5, ListStatus.CURRENT).toMalForm())
        assertEquals(mapOf("status" to "completed", "is_rewatching" to "true", "num_watched_episodes" to "5"), ListUpdate.Write(5, ListStatus.REPEATING).toMalForm())
        assertEquals("fin d'un revisionnage", mapOf("status" to "completed", "is_rewatching" to "false", "num_watched_episodes" to "12", "num_times_rewatched" to "1"), ListUpdate.Write(12, ListStatus.COMPLETED, 1).toMalForm())
        assertEquals(listOf("1", "8", "10"), listOf(0.5, 8.5, 10.0).map { malScoreForm(it)["score"] })
        assertEquals("a=1%262&b=%C3%A9", mapOf("a" to "1&2", "b" to "é").encoded())
    }

    @Test fun sendsOnlyWhatTheFormChanged() {
        val before = OwnEntry(ListStatus.CURRENT, 5, score = 8.0, started = PartialDate(2026, 12, 1), finished = PartialDate(2026, 12, 2))
        fun form(after: OwnEntry, update: ListUpdate.Write? = null) = malEditForm(update, before, after)
        assertEquals("rien", emptyMap<String, String>(), form(before))
        assertEquals("champs vides : effacés", mapOf("score" to "0", "start_date" to "", "finish_date" to ""), form(OwnEntry(ListStatus.CURRENT, 5)))
        assertEquals(mapOf("finish_date" to "2026-12-27"), form(before.copy(finished = PartialDate(2026, 12, 27))))
        assertEquals(mapOf("status" to "completed", "is_rewatching" to "false", "num_watched_episodes" to "12", "num_times_rewatched" to "2", "score" to "9"), form(before.copy(score = 9.0), ListUpdate.Write(12, ListStatus.COMPLETED, 2)))
    }

    @Test fun readsTheWatchingList() {
        val listed = parseMalWatching(json("""{"data":[
            {"node":{"id":59978,"title":"Sousou no Frieren 2nd Season","num_episodes":0,"main_picture":{"medium":"https://x/m.jpg","large":"https://x/l.jpg"},"status":"currently_airing"},
             "list_status":{"status":"watching","score":8,"num_episodes_watched":3,"is_rewatching":false,"updated_at":"2026-12-27T07:00:00+00:00"}}],"paging":{}}"""))!!.single()
        assertEquals(Series(-59978, "Sousou no Frieren 2nd Season", "https://x/l.jpg", 3, null, updatedAt = 1798354800000, airing = AiringStatus.RELEASING, score = 8.0, malId = 59978), listed)
        val known = parseByMal(json("""{"Page":{"media":[{"id":182255,"idMal":59978,"episodes":10,"duration":24,"status":"RELEASING","nextAiringEpisode":{"episode":5,"airingAt":100},"externalLinks":[{"url":"https://www.crunchyroll.com/frieren"}]}]}}"""))!!.single()
        val series = listed.with(known)
        assertEquals("la fiche d'AniList, la progression de MyAnimeList", listOf(182255, 3, 10, 24), listOf(series.id, series.progress, series.episodes, series.minutes))
        assertEquals(listOf(listed.title, listed.cover, listed.updatedAt, listed.score), listOf(series.title, series.cover, series.updatedAt, series.score))
        assertEquals(NextEpisode(5, 100_000), series.next)
        assertEquals(Platform.CRUNCHYROLL, series.links.single().platform)
        assertEquals("inconnue d'AniList", listed, listed.with(null))
        assertNull("réponse inattendue", parseMalWatching(json("""{"error":"x"}""")))
        assertEquals("liste vide", emptyList<Series>(), parseMalWatching(json("""{"data":[]}""")))
    }

    @Test fun fillsTheAnimePage() {
        val page = AnimePage(10, "X", malId = 1)
        fun fill(entry: String) = page.withMal(json("""{"id":1,"title":"X"$entry}"""))
        assertEquals("absente de la liste : à ajouter", page, fill(""))
        val entry = ""","my_list_status":{"status":"completed","score":8,"num_episodes_watched":12,"is_rewatching":false,"num_times_rewatched":1,"comments":" Tr&egrave;s bien ","start_date":"2026-10","finish_date":"2026-12-27"}"""
        assertEquals(page.copy(listed = ListEntry(ListStatus.COMPLETED, 12, 1, 8.0), comment = "Très bien", myScore = 8.0, startedOn = PartialDate(2026, 10), finishedOn = PartialDate(2026, 12, 27)), fill(entry))
        val bare = fill(""","my_list_status":{"status":"plan_to_watch","score":0,"num_episodes_watched":0,"comments":""}""")!!
        assertEquals("ni note, ni date, ni commentaire", listOf(ListStatus.PLANNING, null, null, null), listOf(bare.listed?.status, bare.myScore, bare.startedOn, bare.comment))
        assertNull("statut inconnu : rien n'est proposé", fill(entry.replace("completed", "new")))
    }

    @Test fun readsTheCommentAsItWasWritten() {
        fun notes(text: String) = parseMalNotes(json("""{"id":1,"my_list_status":{"comments":"$text"}}"""))
        assertEquals("é & \"l'été\" <3", notes("&eacute; &amp; &quot;l&#039;&#xe9;t&eacute;&quot; &lt;3"))
        assertEquals("les lignes restent", "a\nb\nc", notes("a\\nb&#10;c"))
        assertEquals("décodé une seule fois", "&eacute;", notes("&amp;eacute;"))
        assertEquals("rien à décoder", "R&B; & co", notes("R&B; & co"))
        assertEquals("sans entrée", "", parseMalNotes(json("""{"id":1}""")))
    }

    @Test fun readsTheLatestChanges() {
        fun entry(id: Int, status: String, progress: Int, day: Int, more: String = "") =
            """{"node":{"id":$id,"title":"T$id"},"list_status":{"status":"$status","num_episodes_watched":$progress,"updated_at":"2026-12-${day}T07:00:00+00:00"$more}}"""
        val rows = listOf(entry(1, "completed", 12, 20), entry(2, "watching", 5, 27), entry(3, "completed", 3, 26, ",\"is_rewatching\":true"), entry(4, "plan_to_watch", 0, 25), entry(5, "new", 1, 24), entry(6, "watching", 0, 23), entry(7, "watching", 1, 22).replace("updated_at", "autre"))
        val items = parseMalLatest(json("""{"data":[${rows.joinToString(",")}]}"""))!!
        assertEquals("le plus récent d'abord ; ni statut inconnu, ni sans date", listOf(2, 3, 4, 6, 1), items.map { it.id })
        assertEquals(listOf(FeedAction.WATCHED to "5", FeedAction.REWATCHED_EPISODE to "3", FeedAction.PLANNED to null, FeedAction.WATCHED to null, FeedAction.COMPLETED to "12"), items.map { it.action to it.episodes })
        assertEquals(FeedItem(2, 1798354800000, null, FeedAction.WATCHED, "5", -2, "T2", null, mine = true), items.first())
        assertNull("réponse inattendue", parseMalLatest(json("""{"error":"x"}""")))
    }

    @Test fun arrangesTheListsByStatus() {
        fun listed(id: Int, status: ListStatus, score: Double = 0.0) = Listed(id, "T$id", null, ListEntry(status, 2, 0, score), episodes = 12, english = "E$id")
        val lists = listOf(listed(1, ListStatus.COMPLETED, 7.0), listed(2, ListStatus.CURRENT), listed(3, ListStatus.COMPLETED, 9.0)).byStatus()
        assertEquals(listOf(ListStatus.CURRENT to listOf(-2), ListStatus.COMPLETED to listOf(-3, -1)), lists.map { list -> list.status to list.animes.map { it.id } })
        assertEquals(ListAnime(-3, "T3", null, 2, 12, 9.0, "E3"), lists.last().animes.first())
    }

    @Test fun readsTheWholeList() {
        val page = """{"data":[{"node":{"id":1,"title":"X","num_episodes":12,"main_picture":{"medium":"https://x/m.jpg"}},"list_status":{"status":"completed","score":8,"num_episodes_watched":3,"is_rewatching":true,"num_times_rewatched":2}}],"paging":{}}"""
        assertEquals(listOf(Listed(1, "X", "https://x/m.jpg", ListEntry(ListStatus.REPEATING, 3, 2, 8.0), episodes = 12)), parseMalListed(json(page)))
        assertEquals("Y", parseMalListed(json(page.replace("\"title\":\"X\"", "\"title\":\"X\",\"alternative_titles\":{\"en\":\"Y\"}")))!!.single().english)
        assertNull("statut inconnu : rien n'est comparé", parseMalListed(json(page.replace("completed", "new"))))
        assertNull(parseMalListed(json("""{"error":"x"}""")))
    }

    @Test fun readsTheWholeAniListOnce() {
        val entry = """{"status":"CURRENT","progress":3,"repeat":0,"score":8.5,"media":{"id":10,"idMal":1,"episodes":12,"title":{"userPreferred":"X"},"coverImage":{"medium":"https://x/m.jpg"}}}"""
        val list = parseCompared(json("""{"MediaListCollection":{"lists":[{"entries":[$entry]},{"entries":[$entry]}]}}"""))
        assertEquals("dans deux listes", listOf(Listed(1, "X", "https://x/m.jpg", ListEntry(ListStatus.CURRENT, 3, 0, 8.5), mediaId = 10, episodes = 12)), list)
    }

    @Test fun findsTheEntryFromAniList() {
        assertEquals(52991, parseMalId(json("""{"Media":{"idMal":52991}}""")))
        assertNull(parseMalId(json("""{"Media":{"idMal":null}}""")))
    }

    @Test fun readsTheProfile() {
        val profile = parseMalProfile(json("""{"id":1,"name":"Exemple","picture":"http://x/y.jpg","anime_statistics":{"num_items_watching":2,"num_items_completed":10,"num_items_plan_to_watch":5,"num_items":17,"num_days":12.34,"num_episodes":300,"mean_score":7.65}}"""))!!
        assertNull("image non chiffrée", profile.picture)
        assertEquals("https://myanimelist.net/profile/Exemple", profile.page)
        assertEquals(listOf<Number>(12, 300, 12.0), profile.stats.let { listOf(it.animes, it.episodes, it.days) })
        assertEquals(76.5, profile.stats.mean!!, 0.001)
        assertEquals(mapOf(ListStatus.CURRENT to 2, ListStatus.COMPLETED to 10, ListStatus.PLANNING to 5), profile.stats.statuses)
    }
}
