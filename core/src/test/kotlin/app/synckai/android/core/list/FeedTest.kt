package app.synckai.android.core.list

import org.junit.Assert.assertEquals
import org.junit.Test

class FeedTest {
    private fun item(id: Int, at: Long) = FeedItem(id, at, PersonLink(PersonKind.MEMBER, 1, "A"), FeedAction.WATCHED, "1", 1, "T", null)
    private fun part(full: Boolean, vararg items: FeedItem) = FeedPart(items.toList(), items.minOfOrNull { it.at }, full)

    @Test fun merged() {
        val friends = part(true, item(9, 90), item(8, 80), item(7, 70))
        val mine = part(false, item(6, 85), item(5, 20), item(9, 90))
        val page = listOf(friends, mine).merged()
        assertEquals("rien sous la limite du fil incomplet, aucun doublon", listOf(9, 6, 8, 7), page.items.map { it.id })
        assertEquals(70L, page.before)
        assertEquals("fin du fil", null, listOf(mine).merged().before)
        assertEquals(FeedPage(emptyList(), null), listOf(part(false)).merged())
    }
}
