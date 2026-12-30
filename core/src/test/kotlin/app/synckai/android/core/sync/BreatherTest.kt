package app.synckai.android.core.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class BreatherTest {
    @Test fun `the wait asked by AniList stays reasonable`() {
        assertEquals(40, waitSeconds("40"))
        assertEquals(40, waitSeconds(" 40 "))
        assertEquals(60, waitSeconds(null))
        assertEquals("une date", 60, waitSeconds("Wed, 30 Dec 2026 09:00:00 GMT"))
        assertEquals(1, waitSeconds("0"))
        assertEquals(1, waitSeconds("-5"))
        assertEquals(120, waitSeconds("86400"))
    }

    @Test fun `counts whole seconds down to the end`() {
        assertEquals(40, secondsLeft(41_000, 1_000))
        assertEquals(40, secondsLeft(41_000, 1_001))
        assertEquals(39, secondsLeft(41_000, 2_000))
        assertEquals(1, secondsLeft(41_000, 40_999))
        assertEquals(0, secondsLeft(41_000, 41_000))
        assertEquals("aucune pause", 0, secondsLeft(0, 41_000))
    }

    @Test fun `a phone clock set back does not block AniList`() {
        assertEquals(0, secondsLeft(3_600_000, 0))
    }
}
