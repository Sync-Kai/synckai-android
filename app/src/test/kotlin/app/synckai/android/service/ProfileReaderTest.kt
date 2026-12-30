package app.synckai.android.service

import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.data.Account
import app.synckai.android.data.Profile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileReaderTest {
    @Test fun aRecentProfileIsReadAgainAfterAFailure() {
        var answer: Profile? = Profile("Kai", null, "https://anilist.co/user/1/", ProfileStats())
        val known = answer
        var asked = 0
        val reader = ProfileReader(CoroutineScope(Dispatchers.Unconfined), MutableStateFlow(Account(token = "x", expiresAt = Long.MAX_VALUE, since = 1))) { asked++; answer }
        reader.refresh()
        reader.refresh()
        assertEquals("encore récent", 1, asked)
        answer = null
        reader.refresh(force = true)
        assertTrue(reader.state.value.failed)
        assertEquals("le dernier reste affiché", known, reader.state.value.profile)
        answer = known
        reader.refresh()
        assertEquals(3, asked)
        assertFalse(reader.state.value.failed)
    }
}
