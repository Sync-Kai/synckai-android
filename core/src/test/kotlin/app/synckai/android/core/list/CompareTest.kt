package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus.COMPLETED
import app.synckai.android.core.sync.ListStatus.CURRENT
import app.synckai.android.core.sync.ListStatus.PLANNING
import app.synckai.android.core.sync.ListStatus.REPEATING
import app.synckai.android.core.sync.ListUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompareTest {
    private fun listed(malId: Int?, entry: ListEntry, title: String = "Série $malId") = Listed(malId, title, null, entry)
    private fun diff(aniList: ListEntry?, mal: ListEntry?, format: ScoreFormat = ScoreFormat.POINT_10_DECIMAL) =
        compareLists(listOfNotNull(aniList?.let { listed(1, it) }), listOfNotNull(mal?.let { listed(1, it) }), format).items.singleOrNull()

    @Test fun pairsTheTwoLists() {
        val seen = ListEntry(CURRENT, 3)
        val result = compareLists(
            listOf(listed(1, seen), listed(2, seen, "b"), listed(null, seen), listed(2, seen, "doublon"), listed(3, seen, "A")),
            listOf(listed(1, seen), listed(2, seen.copy(progress = 2)), listed(9, seen, "c")),
            ScoreFormat.POINT_10,
        )
        assertEquals(listOf("A" to setOf(Difference.ONLY_ANILIST), "b" to setOf(Difference.PROGRESS), "c" to setOf(Difference.ONLY_MAL)), result.items.map { it.title to it.differences })
        assertEquals("comparées, non comparables", 4 to 2, result.compared to result.skipped)
    }

    @Test fun aRoundedScoreIsNotADifference() {
        fun same(format: ScoreFormat, raw: Double, mal: Double) = diff(ListEntry(COMPLETED, 12, score = raw), ListEntry(COMPLETED, 12, score = mal), format) == null
        assertEquals(listOf(true, false, true, false), listOf(8.5 to 8.0, 8.5 to 9.0, 0.0 to 0.0, 0.0 to 8.0).map { (raw, mal) -> same(ScoreFormat.POINT_10_DECIMAL, raw, mal) })
        assertEquals("78 sur 100 vaut 7, pas 8", listOf(true, false), listOf(7.0, 8.0).map { same(ScoreFormat.POINT_100, 78.0, it) })
        assertEquals("2 smileys valent 5 à 7", listOf(false, true, true, true, false), listOf(4.0, 5.0, 6.0, 7.0, 8.0).map { same(ScoreFormat.POINT_3, 2.0, it) })
        assertEquals("4 étoiles valent 7 ou 8", listOf(true, true, false), listOf(7.0, 8.0, 9.0).map { same(ScoreFormat.POINT_5, 4.0, it) })
    }

    @Test fun copiesOnlyWhatDiffers() {
        val here = ListEntry(COMPLETED, 12, 1, 85.0)
        fun copy(aniList: ListEntry?, mal: ListEntry?) = diff(aniList, mal, ScoreFormat.POINT_100)?.toCopy(ListSide.ANILIST)
        assertEquals("absente : tout", ListCopy(ListUpdate.Write(12, COMPLETED, 1), 8.5), copy(here, null))
        assertEquals("sans note ni revisionnage", ListCopy(ListUpdate.Write(0, PLANNING), null), copy(ListEntry(PLANNING), null))
        assertEquals("statut et progression ensemble", ListCopy(ListUpdate.Write(12, COMPLETED), null), copy(here, ListEntry(COMPLETED, 11, 1, 8.0)))
        assertEquals("la note seule", ListCopy(null, 8.5), copy(here, ListEntry(COMPLETED, 12, 1, 6.0)))
        assertEquals(ListCopy(ListUpdate.Write(2, REPEATING, 0), null), copy(ListEntry(REPEATING, 2), ListEntry(REPEATING, 1, 4)))
        assertNull("une note de MyAnimeList n'est jamais effacée", copy(here.copy(score = 0.0), ListEntry(COMPLETED, 12, 1, 6.0)))
        assertNull("absente d'AniList : rien n'est retiré", copy(null, here))
    }

    /** Cas vus sur de vraies listes. */
    @Test fun someCopiesAreOnlyMadeOneByOne() {
        fun one(aniList: Listed?, mal: Listed?) = compareLists(listOfNotNull(aniList), listOfNotNull(mal), ScoreFormat.POINT_10).items.single()
        val film = one(listed(1, ListEntry(PLANNING)).copy(episodes = 1), listed(1, ListEntry(COMPLETED, 1, score = 9.0)).copy(episodes = 1))
        assertEquals("un film terminé redeviendrait à voir ; dans l'autre sens, il avance", listOf(CopyDoubt.SETBACK, null), ListSide.entries.map { film.doubt(it) })
        val split = one(listed(1, ListEntry(COMPLETED, 26)).copy(episodes = 26), listed(1, ListEntry(COMPLETED, 13)).copy(episodes = 13))
        assertNull("26 épisodes ne tiennent pas dans 13", split.toCopy(ListSide.ANILIST))
        assertEquals(CopyDoubt.SPLIT, split.doubt(ListSide.MAL))
        val twins = compareLists(listOf(listed(1, ListEntry(PLANNING), "SEKIRO: NO DEFEAT")), listOf(listed(2, ListEntry(PLANNING), "Sekiro: No Defeat"), listed(3, ListEntry(PLANNING))), ScoreFormat.POINT_10).items
        assertEquals(setOf(1, 2), twins.filter { it.twin }.map { it.malId }.toSet())
        assertEquals(CopyDoubt.TWIN, twins.first { it.malId == 1 }.doubt(ListSide.ANILIST))
        val paired = compareLists(listOf(listed(1, ListEntry(PLANNING), "SEKIRO: NO DEFEAT")), listOf(listed(1, ListEntry(PLANNING), "SEKIRO: NO DEFEAT"), listed(2, ListEntry(PLANNING), "Sekiro: No Defeat")), ScoreFormat.POINT_10).items.single()
        assertEquals("déjà appariée avec une autre", CopyDoubt.TWIN, paired.doubt(ListSide.MAL))
        assertNull("la note seule ne fait rien reculer", diff(ListEntry(COMPLETED, 12, score = 5.0), ListEntry(COMPLETED, 12, score = 9.0))!!.doubt(ListSide.ANILIST))
    }

    @Test fun aNewSeriesMustHaveTheSameEpisodes() {
        val missing = compareLists(listOf(listed(1, ListEntry(CURRENT, 5)).copy(episodes = 26)), emptyList(), ScoreFormat.POINT_10).items.single()
        assertEquals(listOf(true, true, false, false), listOf(26, null, 13, 4).map { missing.fits(ListSide.ANILIST, it) })
        val behind = diff(ListEntry(CURRENT, 5), ListEntry(CURRENT, 3))!!
        assertEquals("déjà là : seule la place compte", listOf(true, false), listOf(13, 4).map { behind.fits(ListSide.ANILIST, it) })
    }

    @Test fun copiesTheOtherWay() {
        fun copy(aniList: ListEntry?, mal: ListEntry?) = diff(aniList, mal, ScoreFormat.POINT_100)?.toCopy(ListSide.MAL)
        assertEquals("absente d'AniList", ListCopy(ListUpdate.Write(12, COMPLETED, 2), 8.0), copy(null, ListEntry(COMPLETED, 12, 2, 8.0)))
        assertEquals(ListCopy(ListUpdate.Write(5, CURRENT), 9.0), copy(ListEntry(CURRENT, 3, score = 60.0), ListEntry(CURRENT, 5, score = 9.0)))
        assertEquals("85 et 8 sont la même note : 85 reste", ListCopy(ListUpdate.Write(5, CURRENT), null), copy(ListEntry(CURRENT, 3, score = 85.0), ListEntry(CURRENT, 5, score = 8.0)))
        assertNull("la note d'AniList n'est jamais effacée", copy(ListEntry(CURRENT, 3, score = 60.0), ListEntry(CURRENT, 3)))
        assertNull("absente de MyAnimeList : rien n'est retiré", copy(ListEntry(CURRENT, 3), null))
    }
}
