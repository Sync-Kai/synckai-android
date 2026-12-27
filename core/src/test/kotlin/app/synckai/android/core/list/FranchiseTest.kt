package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cas de l'extension (`franchise.test.ts`). Les captures d'AniList sont rejouées dans `AniListFranchiseTest`. */
class FranchiseTest {
    private fun entry(id: Int, format: String? = "TV", minutes: Int? = 24) = FranchiseEntry(id, "Titre $id", format = format, status = AiringStatus.FINISHED, minutes = minutes, year = 2000 + id, month = 1, day = 1)
    private fun page(id: Int, vararg related: Pair<String, FranchiseEntry>, format: String = "TV") = FranchisePage(entry(id, format), related.map { Related(it.first, it.second) })

    private fun walk(start: Int, vararg pages: FranchisePage): Franchise {
        var franchise = Franchise(start)
        repeat(MAX_ROUNDS) { franchise = franchise.with(pages.filter { it.entry.id in franchise.pending }) }
        assertEquals(emptyList<Int>(), franchise.pending)
        return franchise.finished()
    }

    @Test fun followsTheSequelsWithoutLooping() {
        val franchise = walk(
            1,
            page(1, "SEQUEL" to entry(2), "PREQUEL" to entry(3), "OTHER" to entry(9)),
            page(2, "PREQUEL" to entry(1), "SEQUEL" to entry(3), "SIDE_STORY" to entry(4)),
            page(3, "PREQUEL" to entry(2), "SEQUEL" to entry(1)),
        )
        assertEquals(listOf(1, 2, 3), franchise.releaseOrder().map { it.id })
        assertEquals(listOf(1, 2, 3, 4), franchise.releaseOrder(all = true).map { it.id })
        assertFalse(franchise.capped)
    }

    @Test fun trailersAndMusicNeverAppear() {
        val franchise = Franchise(1).with(
            listOf(
                page(
                    1, "SEQUEL" to entry(2, "MUSIC"), "SEQUEL" to entry(3, minutes = 5), "SIDE_STORY" to entry(5, "MUSIC"),
                    "SIDE_STORY" to entry(6, minutes = 4), "SIDE_STORY" to entry(8, minutes = null), "SEQUEL" to entry(9),
                ),
            ),
        )
        assertEquals(listOf(1, 9), franchise.main)
        assertEquals(listOf(8), franchise.extras)
        assertEquals(listOf(9), franchise.pending)
    }

    @Test fun cutsALongFranchise() {
        var franchise = Franchise(1)
        while (franchise.pending.isNotEmpty()) franchise = franchise.with(franchise.pending.map { page(it, "SEQUEL" to entry(it + 1)) })
        assertEquals(MAX_MAIN, franchise.main.size)
        assertTrue(franchise.capped)
        val extras = Array(MAX_EXTRAS + 10) { "SIDE_STORY" to entry(100 + it) }
        assertEquals(MAX_EXTRAS, Franchise(1).with(listOf(page(1, *extras))).extras.size)
        // Le départ y est toujours, même au-delà de la limite
        val start = walk(10, page(10, "PARENT" to entry(1)), page(1, *extras))
        assertTrue(10 in start.extras)
    }

    @Test fun aSideStoryShowsTheChainOfItsParent() {
        val franchise = walk(
            10,
            page(10, "PARENT" to entry(20), format = "OVA"),
            page(20, "SIDE_STORY" to entry(10, "OVA"), "SEQUEL" to entry(21)),
            page(21, "PREQUEL" to entry(20)),
        )
        assertEquals(listOf(20, 21), franchise.main)
        assertEquals(listOf(10), franchise.extras)
    }

    @Test fun recapsLeaveTheChain() {
        val franchise = walk(
            1,
            page(1, "SEQUEL" to entry(2), "SEQUEL" to entry(3)),
            page(2, "PREQUEL" to entry(1)),
            page(3, "PREQUEL" to entry(1), "COMPILATION" to entry(2)),
        )
        assertEquals(listOf(1, 3), franchise.main)
        assertEquals(listOf(2), franchise.extras)
        // La 3 n'est déclarée que par la 2, elle-même récapitulatif : elle reste
        val chained = walk(
            1,
            page(1, "SEQUEL" to entry(2), "SUMMARY" to entry(2)),
            page(2, "PREQUEL" to entry(1), "SEQUEL" to entry(3), "SUMMARY" to entry(3)),
            page(3, "PREQUEL" to entry(2)),
        )
        assertEquals(listOf(1, 3), chained.main)
        assertFalse(chained.keepsRecapRoot)
        // Deux fiches qui se déclarent l'une l'autre : aucune ne disparaît
        val mutual = walk(
            1,
            page(1, "SEQUEL" to entry(2)),
            page(2, "SEQUEL" to entry(3), "SUMMARY" to entry(3)),
            page(3, "PREQUEL" to entry(2), "SUMMARY" to entry(2)),
        )
        assertEquals(listOf(1, 2, 3), mutual.main)
        assertTrue(walk(1, page(1, "SEQUEL" to entry(2)), page(2, "SUMMARY" to entry(1))).keepsRecapRoot)
    }

    /** Fiche supprimée ou fusionnée : jamais redemandée. */
    @Test fun aMissingEntryIsNotAskedAgain() {
        val franchise = walk(1, page(1, "SEQUEL" to entry(2)))
        assertEquals(listOf(1, 2), franchise.main)
        assertEquals(emptyList<FranchiseEntry>(), walk(1).releaseOrder())
    }

    @Test fun incompleteDatesComeAfterCompleteOnes() {
        val entries = listOf(entry(1).copy(year = 2020), entry(2).copy(year = null), entry(3).copy(year = 2027, month = null, day = null), entry(4).copy(year = 2018, month = 6), entry(5).copy(year = null), entry(6).copy(year = 2027, month = 12))
        assertEquals(listOf(4, 1, 6, 3, 2, 5), Franchise(1, entries.associateBy { it.id }, entries.map { it.id }).releaseOrder().map { it.id })
    }

    private val main = listOf(entry(1), entry(2), entry(3), entry(4).copy(status = AiringStatus.NOT_YET_RELEASED))
    private fun list(vararg entries: Pair<Int, ListStatus>) = entries.associate { it.first to ListEntry(it.second) }

    @Test fun nextIsTheFirstReleasedAfterTheFurthest() {
        fun next(vararg entries: Pair<Int, ListStatus>) = main.progress(list(*entries)).next?.id
        assertEquals(1, next())
        assertEquals(3, next(2 to ListStatus.COMPLETED))
        assertEquals(3, next(1 to ListStatus.COMPLETED, 2 to ListStatus.CURRENT))
        assertEquals(1, next(1 to ListStatus.PLANNING))
        // Pas d'annonce tant que tout n'est pas vu
        assertNull(next(1 to ListStatus.COMPLETED, 2 to ListStatus.COMPLETED, 3 to ListStatus.CURRENT))
        val done = main.progress(list(1 to ListStatus.COMPLETED, 2 to ListStatus.REPEATING, 3 to ListStatus.COMPLETED))
        assertEquals(FranchiseProgress(3, 3, main[3]), done)
        assertTrue(done.allWatched)
        assertFalse(emptyList<FranchiseEntry>().progress(emptyMap()).allWatched)
    }

    @Test fun watchedEntriesFoldByThree() {
        val entries = (1..8).map { entry(it) }
        val watched = list(*(1..7).filter { it != 4 }.map { it to ListStatus.COMPLETED }.toTypedArray())
        fun folded(current: Int) = entries.foldWatched(watched, current).map { group -> group.map { it.id } }
        assertEquals(listOf(listOf(1, 2, 3), listOf(4), listOf(5, 6, 7), listOf(8)), folded(4))
        assertEquals(listOf(listOf(1), listOf(2), listOf(3), listOf(4), listOf(5, 6, 7), listOf(8)), folded(2))
    }

    @Test fun shortTitles() {
        val aot = "Shingeki no Kyojin"
        assertEquals("Season 2", shortTitle(aot, "Shingeki no Kyojin Season 2"))
        assertEquals("The Final Season", shortTitle(aot, "Shingeki no Kyojin: The Final Season"))
        assertEquals("THE MOVIE ~Heroes:Rising~", shortTitle("Boku no Hero Academia", "Boku no Hero Academia: THE MOVIE ~Heroes:Rising~"))
        listOf(
            "Mushoku Tensei: Isekai Ittara Honki Dasu" to "Mushoku Tensei II: Isekai Ittara Honki Dasu", "Naru" to "Naruto", "Gundam" to "Gundam",
            "Boku no Hero Academia" to "Boku no Hero Academia 5 (ONA)", "Overlord" to "Overlord II", "Kidou Senshi Gundam" to "Kidou Senshi Gundam II: Ai Senshi-hen", "Toaru Kagaku no Railgun" to "Toaru Kagaku no Railgun S",
        ).forEach { (root, title) -> assertEquals(title, shortTitle(root, title)) }
    }
}
