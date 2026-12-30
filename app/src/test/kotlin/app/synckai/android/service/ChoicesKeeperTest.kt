package app.synckai.android.service

import app.synckai.android.core.profile.AccountChoices
import app.synckai.android.core.sync.ListStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test

class ChoicesKeeperTest {
    private val source = object : ChoicesSource {
        var held: AccountChoices? = AccountChoices(mapOf(ListStatus.CURRENT to false), mapOf("FOLLOWING" to true), false)
        var down = false
        val sent = mutableListOf<AccountChoices>()
        override suspend fun read() = held
        override suspend fun write(before: AccountChoices, after: AccountChoices) = if (down) null else after.also { held = it; sent += it }
    }
    private val keeper = ChoicesKeeper(CoroutineScope(Dispatchers.Unconfined), source)

    @Test fun nothingIsWrittenWithoutAPress() {
        keeper.change { it.copy(followedOnly = true) }
        assertEquals("pas encore lu", emptyList<AccountChoices>(), source.sent)
        keeper.open()
        assertEquals(source.held, keeper.state.value.choices)
        assertEquals(emptyList<AccountChoices>(), source.sent)
    }

    @Test fun savesThenUndoes() {
        val first = source.held!!
        keeper.open()
        // Changé sur le site pendant que la page est ouverte
        source.held = first.copy(notices = mapOf("FOLLOWING" to false))
        keeper.change { it.copy(followedOnly = true) }
        assertEquals(first.copy(notices = mapOf("FOLLOWING" to false), followedOnly = true), source.held)
        keeper.undo()
        assertEquals(first.copy(notices = mapOf("FOLLOWING" to false)), source.held)
        assertEquals(null, keeper.state.value.undo)
    }

    @Test fun aRefusedChoiceComesBack() {
        val first = source.held!!
        keeper.open()
        source.down = true
        keeper.change { it.copy(followedOnly = true) }
        assertEquals(ChoicesState(first, refused = true), keeper.state.value)
        source.held = null
        keeper.clear()
        keeper.open()
        assertEquals(ChoicesState(failed = true), keeper.state.value)
    }
}
