package app.synckai.android.data

import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.Tally
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Profils inventés. */
class AniListProfileTest {
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject

    @Test fun readsTheProfileAndItsStatistics() {
        val anime = """{"count":120,"episodesWatched":1500,"minutesWatched":36000,"meanScore":76.2,
            "statuses":[{"status":"PLANNING","count":30},{"status":"CURRENT","count":8},{"status":"NEW","count":1}],
            "scores":[{"score":65,"count":4},{"score":60,"count":1}],
            "genres":[{"genre":"Fantasy","count":50,"meanScore":78.5},{"genre":"Drama","count":20,"meanScore":0}],
            "formats":[{"format":"TV","count":90},{"format":null,"count":1}],
            "studios":[{"studio":{"name":"Studio Un"},"count":12},{"studio":null,"count":1}],
            "releaseYears":[{"releaseYear":2021,"count":3},{"releaseYear":2024,"count":2},{"releaseYear":null,"count":1}]}"""
        val stats = ProfileStats(
            120, 1500, 25.0, ScoreFormat.POINT_10_DECIMAL, 76.2,
            statuses = mapOf(ListStatus.CURRENT to 8, ListStatus.PLANNING to 30),
            scores = (1..10).associateWith { if (it == 6) 5 else 0 },
            genres = listOf(Tally("Fantasy", 50, 78.5), Tally("Drama", 20)),
            formats = listOf(Tally("TV", 90)),
            studios = listOf(Tally("Studio Un", 12)),
            decades = mapOf(2020 to 5),
        )
        val viewer = """{"Viewer":{"id":9,"name":"Exemple","siteUrl":"https://anilist.co/user/Exemple","avatar":{"medium":"https://s4.anilist.co/x.png"},"mediaListOptions":{"scoreFormat":"POINT_10_DECIMAL"},"statistics":{"anime":$anime}}}"""
        assertEquals(Profile("Exemple", "https://s4.anilist.co/x.png", "https://anilist.co/user/Exemple", stats), parseProfile(json(viewer)))
    }

    @Test fun aNewAccountHasNoBlock() {
        val viewer = """{"Viewer":{"id":9,"name":"Exemple","siteUrl":"https://evil.example/user/Exemple","avatar":{"medium":"http://s4.anilist.co/x.png"},"mediaListOptions":null,"statistics":null}}"""
        assertEquals(Profile("Exemple", null, "https://anilist.co/user/9", ProfileStats()), parseProfile(json(viewer)))
        assertNull(parseProfile(json("""{"Viewer":null}""")))
    }

    /** Sans le format, le sens des notes est inconnu. */
    @Test fun scoresWithoutTheirFormatAreLeftOut() {
        val viewer = """{"Viewer":{"id":9,"name":"Exemple","mediaListOptions":{"scoreFormat":"POINT_7"},"statistics":{"anime":{"count":1,"scores":[{"score":8,"count":1}]}}}}"""
        assertEquals(ProfileStats(animes = 1), parseProfile(json(viewer))?.stats)
    }
}
