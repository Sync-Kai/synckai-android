package app.synckai.android.service

import app.synckai.android.data.apiJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** `LruCache` vient d'Android. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class CritiqueReaderTest {
    private val asked = mutableListOf<Int>()
    private var down = false
    private val reader = CritiqueReader(CoroutineScope(Dispatchers.Unconfined)) { id ->
        asked += id
        if (down) null else answer(id)
    }

    private fun answer(id: Int): JsonObject = apiJson.parseToJsonElement("""{"Review":{"id":$id,"summary":"Beau","body":"Texte $id","createdAt":1,"user":{"id":7,"name":"A"}}}""").jsonObject

    @Test fun readOnce() {
        listOf(3, 4, 3).forEach(reader::open)
        assertEquals(listOf(3, 4), asked)
        assertEquals("Texte 3", reader.state.value?.critique?.body)
    }

    @Test fun aFailureCanBeAskedAgain() {
        down = true
        reader.open(3)
        assertEquals(true, reader.state.value?.failed)
        assertNull(reader.state.value?.critique)
        down = false
        reader.open(3)
        assertEquals("Texte 3" to false, reader.state.value?.let { it.critique?.body to it.failed })
    }
}
