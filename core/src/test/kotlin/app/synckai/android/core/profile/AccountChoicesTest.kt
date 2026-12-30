package app.synckai.android.core.profile

import app.synckai.android.core.sync.ListStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountChoicesTest {
    private val choices = AccountChoices(mapOf(ListStatus.CURRENT to false, ListStatus.PLANNING to true), mapOf("ACTIVITY_LIKE" to true, "THREAD_LIKE" to false, "AIRING" to true), false)

    @Test fun whatIsPublished() {
        assertEquals(listOf(true, false, true), listOf(ListStatus.CURRENT, ListStatus.PLANNING, ListStatus.DROPPED).map(choices::publishes))
        val quiet = choices.publishing(ListStatus.CURRENT, false)
        assertEquals(mapOf(ListStatus.CURRENT to true, ListStatus.REPEATING to true, ListStatus.PLANNING to true), quiet.silent)
    }

    @Test fun whatRings() {
        assertEquals(listOf(false, true, false, false), NoticeGroup.entries.map(choices::rings))
        assertEquals("le reste est gardé, rien n'est inventé", mapOf("ACTIVITY_LIKE" to false, "THREAD_LIKE" to false, "AIRING" to true), choices.ringing(NoticeGroup.LIKES, false).notices)
    }
}
