package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cas de l'extension (`recommendations.test.ts`). La capture d'AniList est rejouée dans `AniListRecoTest`. */
class RecommendationsTest {
    private fun entry(id: Int, score: Double?, status: ListStatus = ListStatus.COMPLETED) = RatedEntry(id, status, score)
    private fun card(id: Int, vararg genres: String, format: String = "TV", tags: List<String> = emptyList()) = RecoCard(id, "Titre $id", format, genres = genres.toList(), tags = tags)
    private fun seed(id: Int, weight: Double, vararg genres: String, tags: List<String> = emptyList(), rated: Boolean = true) = Seed(Liked(id, weight, rated), "Aimée $id", genres.toList(), tags)

    @Test fun likedSeries() {
        val list = listOf(entry(1, 7.0), entry(2, 9.5), entry(3, 8.0, ListStatus.REPEATING), entry(4, 6.5), entry(5, 10.0, ListStatus.CURRENT), entry(6, 9.0, ListStatus.PLANNING), entry(7, null))
        assertEquals(listOf(2, 3, 1), list.liked().map { it.id })
        assertEquals(MAX_SEEDS, (1..80).map { entry(it, 8.0) }.liked().size)
        // Complétées par des séries terminées sans note, jamais présentées comme notées
        assertEquals(listOf(Liked(1, 8.0, true), Liked(2, 6.0, false), Liked(3, 6.0, false)), listOf(entry(1, 8.0), entry(2, null), entry(3, null), entry(4, null), entry(5, 5.0)).liked())
        // Trop peu de séries terminées, ou toutes mal notées
        assertEquals(emptyList<Liked>(), listOf(entry(1, 9.0), entry(2, 8.0), entry(3, 9.0, ListStatus.CURRENT)).liked())
        assertEquals(emptyList<Liked>(), listOf(entry(1, 5.0), entry(2, 6.0), entry(3, 4.0)).liked())
    }

    @Test fun neverSuggestsWhatIsListedAdultDismissedOrTooEarly() {
        val found = listOf(
            Candidate(card(10), 5), Candidate(card(11), 5, adult = true), Candidate(card(12), 5), Candidate(card(13), 5), Candidate(card(14), 5, prequels = listOf(2)), Candidate(card(15), 5, prequels = listOf(3)),
            Candidate(card(16), 5, prequels = listOf(99)),
        )
        val list = listOf(entry(1, 9.0), entry(2, null, ListStatus.CURRENT), entry(3, null, ListStatus.PLANNING), entry(12, null, ListStatus.DROPPED))
        assertEquals(listOf(10, 14), recommend(listOf(seed(1, 9.0)), mapOf(1 to found), list, setOf(13)).map { it.card.id })
        assertEquals(listOf(10, 14), found.bestOfSeason(list, setOf(13)).map { it.card.id })
    }

    @Test fun votesAddUpAndTheStrongestExplains() {
        val seeds = listOf(seed(1, 10.0, "Drama", "Fantasy", tags = listOf("Elf")), seed(2, 8.0, "Drama"))
        val both = card(10, "Drama", "Fantasy", "Action", tags = listOf("Elf", "Magic"))
        val found = mapOf(1 to listOf(Candidate(both, 3), Candidate(card(11), 4)), 2 to listOf(Candidate(both, 2)))
        val items = recommend(seeds, found, emptyList(), emptySet())
        assertEquals(listOf(10, 11), items.map { it.card.id })
        assertEquals(RecoReason("Aimée 1", 10.0, listOf("Drama", "Fantasy", "Elf")), items[0].reason)
        // (30 + 16) × (1 + (1 + 10/18 + 0,5 × 10/18) / (3 + 2 × 0,5))
        assertEquals(46 * (1 + (1 + 10 / 18.0 + 5 / 18.0) / 4), items[0].score, 1e-9)
        assertEquals(40.0, items[1].score, 1e-9)
        assertNull(recommend(listOf(seed(1, 6.0, rated = false)), found, emptyList(), emptySet()).first().reason?.score)
        assertEquals(BATCH_SIZE, recommend(seeds, mapOf(1 to (1..80).map { Candidate(card(100 + it), it) }), emptyList(), emptySet()).size)
    }

    @Test fun drawsByWeight() {
        val items = listOf(10.0, 30.0, 60.0).mapIndexed { index, score -> RecoItem(card(index + 1), score) }
        assertEquals(listOf(1, 2, 3, 3), listOf(0.0, 0.15, 0.5, 0.9999).map { items.draw(it)?.card?.id })
        // Une saison sans note reste tirable
        assertEquals(1, listOf(RecoItem(card(1), 0.0)).draw(0.5)?.card?.id)
        assertNull(emptyList<RecoItem>().draw(0.5))
    }

    @Test fun filters() {
        assertTrue(RecoFilter("Drama").accepts(card(1, "Action", "Drama")))
        assertFalse(RecoFilter("Drama").accepts(card(1, "Action")))
        assertTrue(RecoFilter("Action", RecoFormat.MOVIES).accepts(card(1, "Action", format = "MOVIE")))
        assertFalse(RecoFilter("Action", RecoFormat.SERIES).accepts(card(1, "Action", format = "MOVIE")))
        assertFalse(RecoFilter(format = RecoFormat.SERIES).accepts(card(1, format = "MUSIC")))
        assertEquals(listOf("Drama", "Action", "Comedy"), listOf(card(1, "Drama", "Action", "Action"), card(2, "Comedy", "Drama")).map { RecoItem(it, 1.0) }.genres())
    }

    @Test fun similarSeriesLeaveOutWhatIsKnown() {
        val found = (1..9).map { Candidate(RecoCard(it, "Série $it"), adult = it == 1, prequels = if (it == 2) listOf(50) else emptyList()) }
        assertEquals(listOf(5, 6, 7, 8, 9), found.similar(listOf(RatedEntry(3, ListStatus.PLANNING, null)), setOf(4)).map { it.id })
    }
}
