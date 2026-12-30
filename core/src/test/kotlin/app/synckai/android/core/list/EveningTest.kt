package app.synckai.android.core.list

import org.junit.Assert.assertEquals
import org.junit.Test

class EveningTest {
    private val rail = Series(1, "Rail", progress = 7, episodes = 12, minutes = 24, airing = AiringStatus.FINISHED, updatedAt = 9)
    private val short = Series(2, "Court", progress = 4, episodes = 24, minutes = 12, airing = AiringStatus.FINISHED, updatedAt = 5)
    private val film = Series(3, "Film", progress = 0, episodes = 1, minutes = 110, airing = AiringStatus.FINISHED, updatedAt = 1)
    private val upToDate = Series(4, "À jour", progress = 3, minutes = 24, next = NextEpisode(4, 1_000), updatedAt = 10)
    private val all = listOf(film, upToDate, short, rail)
    private fun plans(budget: Int) = all.evenings(budget, 500).map { plan -> plan.map { Triple(it.series.title, it.first, it.last) } }

    @Test fun fillsTheTime() {
        assertEquals(listOf(listOf(Triple("Rail", 8, 8), Triple("Court", 5, 5)), listOf(Triple("Court", 5, 7))), plans(45))
        // Jamais plus d'épisodes qu'il n'en reste
        assertEquals(listOf(Triple("Rail", 8, 12), Triple("Court", 5, 6)), plans(150).first())
        assertEquals(listOf(Triple("Film", 1, 1), Triple("Court", 5, 5)), plans(125).last())
    }

    @Test fun nothingFits() = assertEquals(emptyList<Any>(), plans(10))

    @Test fun theSamePlanOnlyOnce() = assertEquals(1, listOf(rail.copy(progress = 11), short.copy(progress = 23)).evenings(45, 500).size)

    @Test fun countsTheMinutes() = assertEquals(120, EveningPart(rail, 8, 12).minutes)
}
