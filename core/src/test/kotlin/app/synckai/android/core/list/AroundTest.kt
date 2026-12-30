package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AroundTest {
    private fun friend(id: Int, status: ListStatus, progress: Int = 0, score: Double? = null) = Friend(PersonLink(PersonKind.MEMBER, id, "Membre $id"), status, progress, score)

    @Test fun `ceux qui ont fini, puis les plus avancés`() {
        val friends = listOf(friend(1, ListStatus.PLANNING), friend(2, ListStatus.CURRENT, 3), friend(3, ListStatus.COMPLETED, 12), friend(4, ListStatus.CURRENT, 6), friend(5, ListStatus.COMPLETED, 12, 9.0))
        assertEquals(listOf(5, 3, 4, 2, 1), friends.inOrder().map { it.member.id })
    }

    @Test fun `un ami plus avancé ne gâche rien`() {
        val lou = friend(1, ListStatus.CURRENT, 6, 10.0)
        assertEquals(true, lou.ahead(5))
        assertEquals(false, lou.ahead(6))
        assertEquals("pas dans la liste de la personne", false, lou.ahead(null))
        assertEquals("l'avoir fini ne dit rien de la suite", false, friend(2, ListStatus.COMPLETED, 12).ahead(5))
    }

    @Test fun `ce que la personne a vu`() {
        assertNull(seenOf(null, 0, 12))
        assertEquals(7, seenOf(ListStatus.CURRENT, 7, 12))
        assertEquals(12, seenOf(ListStatus.REPEATING, 2, 12))
        assertEquals(Int.MAX_VALUE, seenOf(ListStatus.COMPLETED, 0, null))
    }

    @Test fun `les épisodes d'après le titre`() {
        fun of(title: String) = Topic(1, title).episodes
        assertEquals(5..5, of("[Spoilers] Rail 9 - Episode 5 Discussion"))
        assertEquals(1..4, of("[Spoilers] Rail 9 - Episodes 1-4 Discussion"))
        assertEquals(12..13, of("Rail 9 Episode 12 & 13 Discussion"))
        // Titres relevés sur AniList, espaces et retour à la ligne compris
        assertEquals(28..28, of("[Spoilers] Sousou No Frieren - Episode 28 Discussion "))
        assertEquals(9..9, of("[Spoilers] Sousou No Frieren - Episode 9 Discussion\n"))
        assertEquals(1..4, of("[Spoilers] Sousou No Frieren - Premiere/Episodes 1-4 Discussion"))
        assertEquals(1139..1139, of("One Piece - Episode 1139 Discussion"))
        assertNull(of("Should I continue from where episode 16 leaves off in the manga?"))
        assertNull(of("Rail 9 - Episode 12.5 Discussion"))
        assertNull(of("Episode 5 was the best"))
        assertNull(of("General Discussion"))
    }

    @Test fun `ce que mes amis ont aimé`() {
        val scores = listOf(50 to friend(1, ListStatus.COMPLETED, score = 9.5), 60 to friend(2, ListStatus.CURRENT, score = 9.0), 50 to friend(3, ListStatus.COMPLETED, score = 8.0), 70 to friend(1, ListStatus.COMPLETED, score = 7.9))
        assertEquals(mapOf(50 to listOf(1, 3), 60 to listOf(2)), scores.loved(emptySet()).mapValues { (_, friends) -> friends.map { it.member.id } })
        assertEquals("membre masqué", setOf(50), scores.loved(setOf(2)).keys)
        assertEquals(listOf(true, false), listOf(scores.reachesLower(), scores.dropLast(1).reachesLower()))
    }

    @Test fun `une discussion par épisode, et la bonne en premier`() {
        val topics = listOf(
            Topic(1, "Rail 9 - Episode 7 Discussion", 84), Topic(2, "Rail 9 - Episode 7 Discussion", 2, 50), Topic(3, "Rail 9 - Episode 9 Discussion", 61),
            Topic(4, "Rail 9 - Episode 5 Discussion", 49), Topic(5, "Favorite character?", 46, 90), Topic(6, "Rail 9 Season 2 - Episode 25 Discussion", 8, 10),
        )
        val talks = topics.talks(12)
        assertEquals(listOf(3, 1, 4), talks.episodes.map { it.id })
        assertEquals(listOf(5, 2, 6), talks.others.map { it.id })
        assertEquals(1, talks.last(7)?.id)
        assertEquals("pas de sujet pour le 6", 4, talks.last(6)?.id)
        assertNull(talks.last(null))
        assertEquals(listOf(true, false, false), talks.episodes.map { it.ahead(7) })
    }
}
