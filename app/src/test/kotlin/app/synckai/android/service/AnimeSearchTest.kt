package app.synckai.android.service

import app.synckai.android.core.list.SearchFilters
import app.synckai.android.core.list.SearchSort
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.FoundAnime
import app.synckai.android.data.FoundPage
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
        val search = AnimeSearch(CoroutineScope(coroutineContext + job)) { words, _, _ -> asked += words; answer?.let { FoundPage(it) } }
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

    /** Les filtres suffisent, et « Voir plus » garde ce qui est déjà lu. */
    @Test fun filtersAndPages() = runBlocking {
        val job = Job()
        val calls = mutableListOf<Triple<String, SearchFilters, Int>>()
        fun anime(id: Int) = FoundAnime(id, "$id", null, null, null, null, null, null, null)
        val search = AnimeSearch(CoroutineScope(coroutineContext + job)) { words, filters, page ->
            calls += Triple(words, filters, page)
            if (page == 1) FoundPage(listOf(anime(1), anime(2)), more = true) else FoundPage(listOf(anime(2), anime(3)))
        }
        val drama = SearchFilters(genres = setOf("Drama"))
        search.filter(drama)
        delay(TYPING_MS + 200)
        search.more()
        delay(100)
        assertEquals(listOf(Triple("", drama, 1), Triple("", drama, 2)), calls)
        assertEquals(listOf(1, 2, 3) to null, search.state.value.results?.map { it.id } to search.state.value.next)
        assertEquals(SearchSort.POPULAR to SearchSort.MATCH, drama.sortFor("") to drama.sortFor("frieren"))
        search.filter(SearchFilters())
        assertNull("rien à chercher", search.state.value.results)
        search.filter(drama)
        search.clear()
        delay(TYPING_MS + 200)
        assertEquals("rien ne revient après l'effacement", SearchState(), search.state.value)
        job.cancel()
    }

    /** Un tag touché sur une fiche remplace la recherche, que « retour » remet. */
    @Test fun aTagAndBack() = runBlocking {
        val job = Job()
        val calls = mutableListOf<Pair<String, Set<String>>>()
        val search = AnimeSearch(CoroutineScope(coroutineContext + job)) { words, filters, _ -> calls += words to filters.tags; FoundPage(emptyList()) }
        search.type("frieren")
        delay(TYPING_MS + 200)
        val before = search.state.value
        search.openTag("Travel", listOf("Travel", "Elf"))
        delay(100)
        assertEquals(listOf("Travel", "Elf") to "", search.state.value.let { it.offered to it.query })
        search.goBack()
        assertEquals(before, search.state.value)
        assertEquals(listOf("frieren" to emptySet(), "" to setOf("Travel")), calls)
        search.goBack()
        assertEquals("rien d'autre à remettre", SearchState(), search.state.value)
        job.cancel()
    }

    @Test fun results() {
        val data = apiJson.parseToJsonElement("""{"Page":{"media":[
            {"id":1,"title":{"userPreferred":"Hotaru no Yomeiri","english":"Firefly Wedding"},"coverImage":{"medium":"https://x/1.jpg"},"format":"TV","seasonYear":null,"startDate":{"year":2026},"episodes":12,"averageScore":78,"mediaListEntry":{"status":"CURRENT"}},
            {"id":2,"title":{"userPreferred":null,"english":null},"coverImage":{"medium":"http://x/2.jpg"},"mediaListEntry":null}]}}""").jsonObject
        assertEquals(
            listOf(FoundAnime(1, "Hotaru no Yomeiri", "Firefly Wedding", "https://x/1.jpg", "TV", 2026, 12, 78, ListStatus.CURRENT), FoundAnime(2, "#2", null, null, null, null, null, null, null)),
            parseFound(data)?.items,
        )
    }
}
