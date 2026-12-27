package app.synckai.android.service

import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.FoundAnime
import app.synckai.android.data.apiJson
import app.synckai.android.data.parseFound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test

class AnimeSearchTest {
    private val asked = mutableListOf<String>()
    private var answer: List<FoundAnime>? = emptyList()

    /** Une requête par pause dans la frappe, pas par lettre. */
    @Test fun typing() = runBlocking {
        val job = Job()
        val search = AnimeSearch(CoroutineScope(coroutineContext + job)) { asked += it; answer }
        listOf("f", "fr", "fri", "frieren ").forEach(search::type)
        assertTrue(search.state.value.searching)
        delay(TYPING_MS + 200)
        assertEquals(listOf("frieren"), asked)
        assertEquals(emptyList<FoundAnime>(), search.state.value.results)
        search.type("frieren")
        assertFalse("mêmes mots", search.state.value.searching)
        answer = null
        search.now()
        delay(100)
        assertTrue(search.state.value.failed)
        search.type("")
        assertEquals(SearchState(), search.state.value)
        job.cancel()
    }

    @Test fun results() {
        val data = apiJson.parseToJsonElement("""{"Page":{"media":[
            {"id":1,"title":{"userPreferred":"Hotaru no Yomeiri","english":"Firefly Wedding"},"coverImage":{"medium":"https://x/1.jpg"},"format":"TV","seasonYear":null,"startDate":{"year":2026},"episodes":12,"averageScore":78,"mediaListEntry":{"status":"CURRENT"}},
            {"id":2,"title":{"userPreferred":null,"english":null},"coverImage":{"medium":"http://x/2.jpg"},"mediaListEntry":null}]}}""").jsonObject
        assertEquals(
            listOf(FoundAnime(1, "Hotaru no Yomeiri", "Firefly Wedding", "https://x/1.jpg", "TV", 2026, 12, 78, ListStatus.CURRENT), FoundAnime(2, "#2", null, null, null, null, null, null, null)),
            parseFound(data),
        )
    }
}
