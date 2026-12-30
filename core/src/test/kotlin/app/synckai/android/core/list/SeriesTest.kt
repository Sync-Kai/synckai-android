package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val NOW = 1_798_340_000_000L
private const val HOUR = 3_600_000L

class SeriesTest {
    private fun series(title: String, progress: Int, episodes: Int? = 12, next: NextEpisode? = null, airing: AiringStatus? = AiringStatus.RELEASING, updatedAt: Long = 0) =
        Series(title.hashCode(), title, progress = progress, episodes = episodes, next = next, airing = airing, updatedAt = updatedAt)

    @Test fun badges() {
        val inTwoHours = NextEpisode(5, NOW + 2 * HOUR)
        assertEquals(Badge.Available(4), series("a", 3, next = inTwoHours).badge(NOW))
        assertEquals(Badge.Upcoming(5, 2 * HOUR), series("a", 4, next = inTwoHours).badge(NOW))
        assertEquals("l'heure est passée depuis la lecture", Badge.Available(5), series("a", 4, next = NextEpisode(5, NOW - HOUR)).badge(NOW))
        assertEquals(Badge.Soon, series("a", 4).badge(NOW))
        assertEquals(Badge.Available(5), series("a", 4, airing = AiringStatus.FINISHED).badge(NOW))
        assertEquals(Badge.Finished, series("a", 12, airing = AiringStatus.FINISHED).badge(NOW))
        assertEquals(Badge.Unknown, series("a", 4, airing = AiringStatus.HIATUS).badge(NOW))
    }

    @Test fun sorts() {
        val later = series("Éden", 4, next = NextEpisode(5, NOW + 9 * HOUR))
        val sooner = series("Zeta", 4, next = NextEpisode(5, NOW + HOUR))
        val soon = series("Bientôt", 4, updatedAt = 9)
        val over = series("Fini", 12, airing = AiringStatus.FINISHED)
        val old = series("Ancien", 1, airing = AiringStatus.FINISHED, updatedAt = 1)
        val recent = series("Récent", 10, airing = AiringStatus.FINISHED, updatedAt = 5)
        val all = listOf(over, soon, later, old, sooner, recent)
        val titles = java.text.Collator.getInstance(java.util.Locale.FRENCH).let { c -> Comparator<String> { a, b -> c.compare(a, b) } }
        assertEquals(listOf(recent, old, sooner, later, soon, over), all.sortedFor(SeriesSort.NEXT_EPISODE, NOW, titles))
        assertEquals(listOf(soon, recent, old), all.sortedFor(SeriesSort.RECENT, NOW, titles).take(3))
        assertEquals(listOf("Ancien", "Bientôt", "Éden"), all.sortedFor(SeriesSort.TITLE, NOW, titles).take(3).map { it.title })
        assertEquals(listOf("Éden", "Fini", "Zeta", "Récent", "Ancien", "Bientôt"), all.sortedFor(SeriesSort.REMAINING, NOW, titles).map { it.title })
    }

    @Test fun timeLeft() {
        assertEquals(7 * 24, series("a", 5, airing = AiringStatus.FINISHED).copy(minutes = 24).remainingMinutes(NOW))
        assertEquals("durée inconnue", 0, series("a", 5, airing = AiringStatus.FINISHED).remainingMinutes(NOW))
        assertEquals(RoundedTime.Minutes(25), roundedTime(24))
        assertEquals(RoundedTime.Hours(1.0), roundedTime(58))
        assertEquals(RoundedTime.Hours(3.0), roundedTime(7 * 24))
        assertEquals(RoundedTime.Hours(3.5), roundedTime(9 * 24))
        assertEquals(RoundedTime.Hours(10.0), roundedTime(585))
    }

    @Test fun dormantSeries() {
        val old = series("a", 5, airing = AiringStatus.FINISHED, updatedAt = NOW - 31 * 24 * HOUR)
        assertEquals(true, old.isDormant(NOW))
        assertEquals("seuil plus long", false, old.isDormant(NOW, 90))
        assertEquals(listOf(Platform.ADN, Platform.CRUNCHYROLL), listOf(PlatformLink(Platform.CRUNCHYROLL, "c"), PlatformLink(Platform.ADN, "a")).preferring(Platform.ADN).map { it.platform })
        assertEquals("jamais", false, old.isDormant(NOW, 0))
        assertEquals("retard inconnu", true, old.copy(airing = AiringStatus.HIATUS).isDormant(NOW))
        assertEquals("vue récemment", false, old.copy(updatedAt = NOW - 29 * 24 * HOUR).isDormant(NOW))
        assertEquals("à jour, attend la suite", false, old.copy(next = NextEpisode(6, NOW + HOUR), airing = AiringStatus.RELEASING).isDormant(NOW))
        assertEquals("rien de sorti", false, old.copy(progress = 0, next = NextEpisode(1, NOW + HOUR), airing = AiringStatus.NOT_YET_RELEASED).isDormant(NOW))
        assertEquals("revisionnage", false, old.copy(status = ListStatus.REPEATING).isDormant(NOW))
    }

    @Test fun oneEpisodeMoreOrLess() {
        fun step(delta: Int, entry: ListEntry, episodes: Int? = 12) = ListEdit.Step(delta).decide(entry, episodes)
        val watching = ListEntry(ListStatus.CURRENT, 5)
        assertEquals(ListUpdate.Write(6, ListStatus.CURRENT), step(1, watching))
        assertEquals(ListUpdate.Write(4, ListStatus.CURRENT), step(-1, watching))
        assertEquals("dernier épisode", ListUpdate.Write(12, ListStatus.COMPLETED), step(1, watching.copy(progress = 11)))
        assertEquals("terminée : redevient en cours", ListUpdate.Write(11, ListStatus.CURRENT), step(-1, ListEntry(ListStatus.COMPLETED, 12)))
        assertEquals("fin d'un revisionnage", ListUpdate.Write(12, ListStatus.COMPLETED, 2), step(1, ListEntry(ListStatus.REPEATING, 11, 1)))
        assertNull(step(1, watching.copy(progress = 12)))
        assertNull(step(-1, watching.copy(progress = 0)))
        assertEquals("total inconnu", ListUpdate.Write(1200, ListStatus.CURRENT), step(1, watching.copy(progress = 1199), null))
    }

    @Test fun statusChanges() {
        fun to(status: ListStatus, entry: ListEntry, episodes: Int? = 12) = ListEdit.Status(status).decide(entry, episodes)
        val watching = ListEntry(ListStatus.CURRENT, 5)
        assertEquals(ListUpdate.Write(5, ListStatus.PAUSED), to(ListStatus.PAUSED, watching))
        assertEquals(ListUpdate.Write(12, ListStatus.COMPLETED), to(ListStatus.COMPLETED, watching))
        assertEquals("total inconnu : progression gardée", ListUpdate.Write(5, ListStatus.COMPLETED), to(ListStatus.COMPLETED, watching, null))
        assertEquals(ListUpdate.Write(12, ListStatus.COMPLETED, 1), to(ListStatus.COMPLETED, ListEntry(ListStatus.REPEATING, 3)))
        assertNull("déjà fait ailleurs", to(ListStatus.DROPPED, ListEntry(ListStatus.DROPPED, 5)))
    }

    @Test fun scoresInTheFormatOfTheProfile() {
        fun written(score: Double) = ScoreFormat.entries.map { it.encode(score) }
        assertEquals(listOf(85.0, 8.5, 8.0, 4.0, 3.0), written(8.5))
        assertEquals(listOf(5.0, 0.5, 1.0, 1.0, 1.0), written(0.5))
        assertEquals(listOf(8.5, 8.5, 8.0, 8.0, 6.5), ScoreFormat.entries.zip(listOf(85.0, 8.5, 8.0, 4.0, 2.0)) { format, raw -> format.decode(raw) })
    }

    /** Vu sur un profil en notes entières : 9,5 choisi, 9 enregistré. */
    @Test fun onlyScoresTheProfileKeepsAreOffered() {
        assertEquals((1..10).map { it.toDouble() }, ScoreFormat.POINT_10.choices)
        assertEquals((1..20).map { it / 2.0 } to (1..20).map { it / 2.0 }, ScoreFormat.POINT_10_DECIMAL.choices to ScoreFormat.POINT_100.choices)
        assertEquals(listOf(2.0, 4.0, 6.0, 8.0, 10.0) to listOf(3.5, 6.5, 10.0), ScoreFormat.POINT_5.choices to ScoreFormat.POINT_3.choices)
        for (format in ScoreFormat.entries) assertEquals("$format", format.choices, format.choices.map { format.decode(format.encode(it)) })
    }

    /** L'écran montrait 5, la liste est déjà à 6 : un second « + » ajouterait un épisode jamais vu. */
    @Test fun anOutdatedScreenWritesNothing() {
        val series = Series(1, "Frieren", progress = 5, status = ListStatus.CURRENT)
        assertEquals(false, series.isOutdated(ListEntry(ListStatus.CURRENT, 5)))
        assertEquals(true, series.isOutdated(ListEntry(ListStatus.CURRENT, 6)))
        assertEquals(true, series.isOutdated(ListEntry(ListStatus.COMPLETED, 5)))
    }
}
