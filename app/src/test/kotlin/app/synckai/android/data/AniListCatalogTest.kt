package app.synckai.android.data

import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.anime.CatalogEntry
import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AniListCatalogTest {
    @Test fun readsAnAnswer() {
        val answer = """{"data":{"Page":{"media":[{"title":{"romaji":"Kimetsu no Yaiba","english":"Demon Slayer","native":null},"synonyms":["DS"],
            "format":"TV","episodes":26,"duration":24,"relations":{"edges":[{"relationType":"SEQUEL"}]},"externalLinks":[{"url":"https://www.netflix.com/title/1"},{"url":null}]}]}}}"""
        val expected = CatalogEntry(listOf("Kimetsu no Yaiba", "Demon Slayer", "DS"), "TV", 26, 24, true, listOf("https://www.netflix.com/title/1"))
        assertEquals(listOf(expected), parseCatalog(answer))
        assertEquals(emptyList<CatalogEntry>(), parseCatalog("""{"data":{"Page":{"media":[]}}}"""))
        assertNull("erreur", parseCatalog("""{"errors":[{"message":"x"}],"data":null}"""))
        assertNull("page d'un proxy", parseCatalog("<html>"))
    }

    /** La réponse de la personne l'emporte sur toute recherche. */
    @Test fun theUserHasTheLastWord() {
        val user = AnimeAnswer(Platform.NETFLIX, "One Piece", anime = true, byUser = true)
        val answers = emptyMap<String, AnimeAnswer>().with(user).with(user.copy(anime = false, byUser = false))
        assertEquals(AnimeVerdict.ANIME, answers.verdictOf(Platform.NETFLIX, "ONE PIECE"))
        assertEquals(AnimeVerdict.UNKNOWN, answers.verdictOf(Platform.DISNEY, "One Piece"))
        assertEquals(AnimeVerdict.NOT_ANIME, answers.with(user.copy(anime = false)).verdictOf(Platform.NETFLIX, "One Piece"))
    }
}
