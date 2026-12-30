package app.synckai.android.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.synckai.android.SyncKaiApp
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import coil3.request.Options
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AdultImagesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun json(text: String) = apiJson.parseToJsonElement(text).jsonObject
    private fun clean(text: String) = json(text).withoutAdultImages()

    @Test fun aListKeepsTheTitleAndItsProgress() {
        val listed = parseCompared(
            clean(
                """{"MediaListCollection":{"lists":[{"entries":[
                {"status":"CURRENT","progress":2,"media":{"id":1,"isAdult":true,"title":{"userPreferred":"A"},"coverImage":{"medium":"https://x/a.jpg"}}},
                {"status":"CURRENT","progress":3,"media":{"id":2,"isAdult":false,"title":{"userPreferred":"B"},"coverImage":{"medium":"https://x/b.jpg"}}}]}]}}""",
            ),
        )!!
        assertEquals(listOf(HIDDEN_IMAGE, "https://x/b.jpg"), listed.map { it.cover })
        assertEquals("A" to ListEntry(ListStatus.CURRENT, 2), listed[0].title to listed[0].entry)
    }

    @Test fun thePageOfAnAdultTitle() {
        val related = { id: Int, adult: Boolean -> """{"relationType":"SEQUEL","node":{"id":$id,"type":"ANIME","isAdult":$adult,"coverImage":{"large":"https://x/$id.jpg"}}}""" }
        val page = parseAnimePage(
            clean(
                """{"Media":{"id":1,"isAdult":true,"coverImage":{"extraLarge":"https://x/a.jpg","color":"#d6bb1a"},"bannerImage":"https://x/b.jpg",
                "characters":{"edges":[{"node":{"id":5,"name":{"full":"C"},"image":{"medium":"https://x/c.jpg"}}}]},"relations":{"edges":[${related(2, false)},${related(3, true)}]}}}""",
            ),
        )!!
        assertEquals(Triple(HIDDEN_IMAGE, null, "#d6bb1a"), Triple(page.cover, page.banner, page.color))
        assertEquals(HIDDEN_IMAGE, page.details.characters.single().image)
        assertEquals("chaque titre a son classement", listOf("https://x/2.jpg", HIDDEN_IMAGE), page.details.related.map { it.cover })
    }

    @Test fun theGenreIsEnough() {
        val lists = parseOwnLists(clean("""{"MediaListCollection":{"lists":[{"name":"Watching","status":"CURRENT","entries":[{"media":{"id":1,"genres":["Hentai"],"coverImage":{"medium":"https://x/a.jpg"}}}]}]}}"""))
        assertEquals(HIDDEN_IMAGE, lists!!.flatMap { it.animes }.single().cover)
    }

    @Test fun aVoiceKeepsItsPortrait() {
        val role = parseCast(
            clean(
                """{"Page":{"media":[{"id":1,"isAdult":true,"characters":{"edges":[{"node":{"name":{"full":"C"},"image":{"medium":"https://x/c.jpg"}},
                "voiceActors":[{"id":9,"name":{"full":"V"},"image":{"large":"https://x/v.jpg"}}]}]}}]}}""",
            ),
        )!!.single().roles.single()
        assertEquals("https://x/v.jpg" to HIDDEN_IMAGE, role.picture to role.characterPicture)
    }

    @Test fun aCharacterSeenOnlyInAdultTitles() {
        fun picture(vararg adult: Boolean) = parsePerson(
            PersonKind.CHARACTER,
            clean("""{"Character":{"id":5,"name":{"full":"C"},"image":{"large":"https://x/c.jpg"},"media":{"edges":[${adult.withIndex().joinToString { (id, on) -> """{"node":{"id":$id,"isAdult":$on}}""" }}]}}}"""),
        )!!.picture
        assertEquals(listOf(HIDDEN_IMAGE, "https://x/c.jpg", "https://x/c.jpg"), listOf(picture(true, true), picture(true, false), picture()))
    }

    @Test fun myAnimeListHasItsOwnRating() {
        fun pictures(rating: String) = clean("""{"data":[{"node":{"id":1,$rating,"main_picture":{"medium":"https://x/m.jpg"}}}]}""").toString()
        for (adult in listOf(""""rating":"rx"""", """"nsfw":"black"""")) assertFalse(adult, "https://x/" in pictures(adult))
        assertTrue("r+ et gris : de simples sous-entendus", "https://x/m.jpg" in pictures(""""rating":"r+","nsfw":"gray""""))
    }

    /** Une image demandée sans le classement du titre s'afficherait toujours. */
    @Test fun everyCoverIsAskedWithTheRating() {
        val asked = File("src/main/kotlin/app/synckai/android/data").listFiles()!!.flatMap { it.readLines() }.filter { "coverImage{" in it || "main_picture," in it || ",main_picture\"" in it }
        assertTrue("requêtes trouvées", asked.size >= 12)
        // La recherche écarte déjà ces titres, sur la ligne d'avant
        assertEquals(emptyList<String>(), asked.filterNot { "isAdult" in it || "nsfw,rating" in it || "SerialName" in it || "mediaListEntry{status}}}}" in it })
    }

    @Test fun theDrawingTakesThePlaceOfTheImage() {
        val images = SyncKaiApp().newImageLoader(context).components
        assertTrue(images.map(HIDDEN_IMAGE, Options(context)).toString().startsWith("android.resource://"))
        assertEquals("https://x/a.jpg", images.map("https://x/a.jpg", Options(context)).toString())
    }

    @Test fun coversKeptByAnOlderVersion() {
        val folder = File(context.filesDir, "datastore").apply { mkdirs() }
        val page = File(context.cacheDir, "anilist/page-1").apply { parentFile!!.mkdirs() }
        page.writeText("{}")
        val series = File(folder, "series.json")
        val announced = File(folder, "announced.json")
        series.writeText("""{"series":[{"id":1,"title":"A","cover":"https://x/a.jpg","progress":2,"next":{"episode":3,"at":70}}],"at":50}""")
        announced.writeText("""{"session":3,"at":50,"items":[{"anime":{"id":1,"cover":"https://x/a.jpg"}}]}""")
        forgetOldCovers(context)
        assertEquals("relue tout de suite, sans toucher à l'heure de l'épisode", """{"series":[{"id":1,"title":"A","cover":null,"progress":2,"next":{"episode":3,"at":70}}],"at":1}""", series.readText())
        assertEquals("""{"session":3,"at":1,"items":[{"anime":{"id":1,"cover":null}}]}""", announced.readText())
        assertFalse(page.exists())
        series.writeText("""{"cover":"https://x/b.jpg"}""")
        forgetOldCovers(context)
        assertEquals("une seule fois", """{"cover":"https://x/b.jpg"}""", series.readText())
    }
}
