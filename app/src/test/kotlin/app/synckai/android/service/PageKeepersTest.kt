package app.synckai.android.service

import app.synckai.android.core.list.Like
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.OriginEntry
import app.synckai.android.data.OriginRead
import app.synckai.android.data.parseLoved
import app.synckai.android.data.parseOriginEntry
import app.synckai.android.data.toggleLovedQuery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageKeepersTest {
    private var loved: Like? = Like(10, false)
    private var entry: OriginEntry? = null
    private var answers = true
    private val done = mutableListOf<String>()
    private val source = object : PageSource {
        override suspend fun loved(page: String): Like? = loved
        override suspend fun toggleLoved(page: String): Boolean = answers.also {
            done += page
            if (it) loved = loved?.toggled()
        }
        override suspend fun origin(id: Int): OriginRead? = OriginRead(entry).takeIf { answers }
        override suspend fun planOrigin(id: Int): OriginEntry? = OriginEntry(70, ListStatus.PLANNING).also {
            done += "ajout"
            entry = it
        }
        override suspend fun removeOrigin(entry: Int): Boolean = true.also { done += "retrait $entry" }
    }
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private var changes = 0

    @Test fun theHeartNeverDoesTheOpposite() {
        val hearts = HeartKeeper(scope, source) { changes++ }
        hearts.press("character/7", Like(10, false))
        assertEquals(Heart(Like(11, true)), hearts.state.value["character/7"])
        // Déjà aimé sur le site : la fiche, plus ancienne, ne le savait pas
        hearts.press("character/7", Like(10, false))
        assertEquals(listOf("character/7") to Like(11, true), done to hearts.state.value["character/7"]?.like)
        answers = false
        hearts.press("character/7", Like(11, true))
        assertEquals("refusé : rien n'a changé", Heart(Like(11, true), failed = true), hearts.state.value["character/7"])
        loved = null
        hearts.press("studio/2", Like(3, false))
        assertEquals("sans réponse, pas d'essai", Heart(Like(3, false), failed = true), hearts.state.value["studio/2"])
        assertEquals(listOf("character/7", "character/7") to 2, done to changes)
    }

    @Test fun theOriginIsAddedOnceAndTakenBack() {
        val origins = OriginKeeper(scope, source)
        origins.plan(9)
        assertEquals(OriginState(ListStatus.PLANNING, 70), origins.state.value[9])
        origins.drop(9)
        assertEquals(OriginState(), origins.state.value[9])
        assertEquals(listOf("ajout", "retrait 70"), done)
    }

    @Test fun anEntryOfThePersonIsNeverTouched() {
        val origins = OriginKeeper(scope, source)
        entry = OriginEntry(5, ListStatus.CURRENT, 12)
        origins.plan(9)
        assertEquals("déjà là", OriginState(ListStatus.CURRENT), origins.state.value[9])
        origins.drop(9)
        entry = null
        origins.plan(8)
        // Commencée sur le site depuis
        entry = OriginEntry(70, ListStatus.CURRENT, 1)
        origins.drop(8)
        assertEquals(OriginState(ListStatus.CURRENT), origins.state.value[8])
        assertEquals(listOf("ajout"), done)
        answers = false
        origins.plan(7)
        assertTrue(origins.state.value[7]!!.failed)
    }

    @Test fun answersOfAniList() {
        fun json(text: String) = Json.parseToJsonElement(text).jsonObject
        assertEquals(Like(12, true), parseLoved(json("""{"it":{"isFavourite":true,"favourites":12}}""")))
        assertEquals(OriginEntry(5, ListStatus.PAUSED, 3), parseOriginEntry(json("""{"Media":{"id":9,"mediaListEntry":{"id":5,"status":"PAUSED","progress":3}}}"""))?.entry)
        assertNull("pas dans la liste", parseOriginEntry(json("""{"Media":{"id":9,"mediaListEntry":null}}"""))!!.entry)
        assertNull(parseOriginEntry(json("""{"Media":null}""")))
        assertEquals(listOf("animeId", "characterId", "staffId", "studioId"), listOf("anime", "character", "staff", "studio").map { toggleLovedQuery(it).substringAfter("ToggleFavourite(").substringBefore(':') })
    }
}
