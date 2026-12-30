package app.synckai.android.core.list

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedTest {
    private fun item(id: Int, at: Long) = FeedItem(id, at, PersonLink(PersonKind.MEMBER, 1, "A"), FeedAction.WATCHED, "1", 1, "T", null)
    private fun part(full: Boolean, vararg items: FeedItem) = FeedPart(items.toList(), items.minOfOrNull { it.at }, full)

    @Test fun aheadOfThePerson() {
        assertEquals(true, isAhead(FeedAction.WATCHED, "9", ListStatus.CURRENT, 7))
        assertEquals("le dernier de la suite compte", true, isAhead(FeedAction.WATCHED, "5 - 8", ListStatus.PAUSED, 7))
        assertEquals(false, isAhead(FeedAction.WATCHED, "7", ListStatus.CURRENT, 7))
        assertEquals("prévue, pas commencée", true, isAhead(FeedAction.WATCHED, "1", ListStatus.PLANNING, 0))
        assertEquals("la fin", true, isAhead(FeedAction.COMPLETED, null, ListStatus.CURRENT, 7))
        assertEquals(false, isAhead(FeedAction.PLANNED, null, ListStatus.CURRENT, 7))
        // Déjà vue en entier, abandonnée, ou pas dans la liste
        listOf(ListStatus.COMPLETED, ListStatus.REPEATING, ListStatus.DROPPED, null).forEach { assertEquals("$it", false, isAhead(FeedAction.WATCHED, "9", it, 0)) }
    }

    @Test fun merged() {
        val friends = part(true, item(9, 90), item(8, 80), item(7, 70))
        val mine = part(false, item(6, 85), item(5, 20), item(9, 90))
        val page = listOf(friends, mine).merged()
        assertEquals("rien sous la limite du fil incomplet, aucun doublon", listOf(9, 6, 8, 7), page.items.map { it.id })
        assertEquals(70L, page.before)
        assertEquals("fin du fil", null, listOf(mine).merged().before)
        assertEquals(FeedPage(emptyList(), null), listOf(part(false)).merged())
    }

    private fun by(id: Int, member: Int, action: FeedAction, episodes: String?, anime: Int = 1, mine: Boolean = false, seen: Int? = 6) =
        FeedItem(id, 100L - id, PersonLink(PersonKind.MEMBER, member, "M$member"), action, episodes, anime, "T$anime", null, mine, total = 12, seen = seen)

    @Test fun byAnime() {
        val items = listOf(
            by(1, 2, FeedAction.PAUSED, null),
            by(2, 3, FeedAction.COMPLETED, null, anime = 2, seen = null),
            by(3, 2, FeedAction.WATCHED, "5 - 8"),
            by(4, 4, FeedAction.WATCHED, "6"),
            by(5, 5, FeedAction.PLANNED, null),
            by(6, 9, FeedAction.WATCHED, "7", mine = true),
            by(7, 4, FeedAction.WATCHED, "5"),
            // Un texte libre n'a pas d'anime
            by(8, 4, FeedAction.STATUS, null, anime = 0),
        )
        val (first, second) = items.byAnime().also { assertEquals(2, it.size) }
        assertEquals("une ligne par membre, la dernière, et l'épisode le plus récent connu", listOf(1 to 8, 4 to 6, 5 to null, 6 to 7), first.steps.map { it.item.id to it.episode })
        assertEquals("ses activités d'avant restent à portée", listOf(listOf(3), listOf(7), emptyList(), emptyList()), first.steps.map { step -> step.older.map { it.id } })
        assertEquals("sa propre activité est plus fraîche que sa liste", 7, first.seen)
        assertEquals(listOf(1), first.ahead.map { it.item.id })
        assertEquals(emptyList<FeedStep>(), first.level)
        assertEquals("terminé : le dernier épisode", 12, second.steps.single().episode)
        assertEquals("pas dans sa liste : personne n'est devant", null to 0, second.seen to second.ahead.size)
        assertEquals("sans elle, sa liste fait foi", listOf(4), listOf(by(4, 4, FeedAction.WATCHED, "6")).byAnime().single().level.map { it.item.id })
    }

    @Test fun spread() {
        assertEquals(listOf(0f, 18f, 100f), listOf(0f, 5f, 100f).spread(18f, 200f))
        assertEquals("poussés vers la gauche au bout", listOf(164f, 182f, 200f), listOf(195f, 200f, 200f).spread(18f, 200f))
        assertEquals("trop nombreux : serrés", listOf(0f, 10f, 20f), listOf(0f, 0f, 0f).spread(18f, 20f))
        assertEquals(listOf(50f), listOf(50f).spread(18f, 200f))
        assertEquals(emptyList<Float>(), emptyList<Float>().spread(18f, 200f))
    }
}
