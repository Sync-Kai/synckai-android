package app.synckai.android.data

import app.synckai.android.core.list.Birthday
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.PersonRole
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AniListPeopleTest {
    private fun read(kind: PersonKind, json: String) = parsePerson(kind, apiJson.parseToJsonElement(json).jsonObject)

    @Test fun character() {
        val person = read(PersonKind.CHARACTER, """{"Character":{"id":7,"siteUrl":"https://anilist.co/character/7/Frieren","name":{"full":"Frieren","native":"フリーレン","alternative":["Frieren the Slayer"," "]},
            "image":{"large":"https://x/f.png"},"favourites":23116,"description":"__Height:__ 155cm\n\nAn elf from [the party](https://anilist.co/character/8). ~!She dies!~","age":"1000+","dateOfBirth":{"year":null,"month":2,"day":29},
            "media":{"edges":[{"characterRole":"MAIN","voiceActors":[{"id":3,"name":{"full":"Atsumi Tanezaki"},"image":{"medium":"https://x/a.png"}}],"node":{"id":1,"title":{"userPreferred":"Sousou no Frieren"},"coverImage":{"medium":"https://x/1.jpg"},"seasonYear":2023}},
            {"characterRole":"SUPPORTING","voiceActors":[],"node":{"id":2,"isAdult":true}}]}}}""")!!
        assertEquals("Height: 155cm\n\nAn elf from the party.", person.about)
        assertEquals(listOf("Frieren the Slayer") to "1000+", person.otherNames to person.age)
        assertEquals(Birthday(2, 29), person.birthday)
        assertEquals(listOf(PersonRole(1, "Sousou no Frieren", "https://x/1.jpg", 2023, main = true, link = PersonLink(PersonKind.STAFF, 3, "Atsumi Tanezaki", "https://x/a.png"))), person.roles)
    }

    @Test fun staff() {
        val person = read(PersonKind.STAFF, """{"Staff":{"id":3,"name":{"full":"Keiichirou Saitou"},"age":33,"dateOfBirth":{"year":1993},"primaryOccupations":["Director"],
            "characterMedia":{"edges":[{"characterRole":"MAIN","characters":[null,{"id":7,"name":{"full":"Frieren"}}],"node":{"id":1,"title":{"userPreferred":"A"}}}]},
            "staffMedia":{"edges":[{"staffRole":"Director ","node":{"id":1,"title":{"userPreferred":"A"}}},{"staffRole":"Storyboard (ep 1)","node":{"id":1,"title":{"userPreferred":"A"}}},{"staffRole":"Director","node":null}]}}}""")!!
        assertEquals("33" to null, person.age to person.birthday)
        assertEquals("https://anilist.co/staff/3", person.page)
        assertEquals(PersonLink(PersonKind.CHARACTER, 7, "Frieren"), person.roles.single().link)
        assertEquals(listOf(PersonRole(1, "A", job = "Director, Storyboard (ep 1)")), person.works)
    }

    /** Seulement ses rôles dans les séries commencées ; deux rôles dans la même série ne comptent qu'une fois. */
    @Test fun voice() {
        fun edge(anime: Int, character: Int, entry: String) = """{"characterRole":"MAIN","characters":[{"id":$character,"name":{"full":"P$character"}}],"node":{"id":$anime,"title":{"userPreferred":"A$anime"},"mediaListEntry":$entry}}"""
        val edges = listOf(edge(1, 7, """{"status":"COMPLETED","progress":28}"""), edge(1, 8, """{"status":"COMPLETED","progress":28}"""), edge(2, 9, """{"status":"CURRENT","progress":5}"""), edge(3, 10, """{"status":"PLANNING","progress":0}"""), edge(4, 11, "null"))
        val voice = parseVoice(apiJson.parseToJsonElement("""{"Staff":{"id":3,"name":{"full":"Atsumi Tanezaki"},"characterMedia":{"pageInfo":{"hasNextPage":false},"edges":[${edges.joinToString()}]}}}""").jsonObject)!!
        assertEquals(PersonLink(PersonKind.STAFF, 3, "Atsumi Tanezaki"), voice.actor)
        assertEquals(listOf("P7", "P8", "P9"), voice.roles.map { it.role.link?.name })
        assertEquals(33 to false, voice.episodes to voice.more)
    }

    @Test fun studio() {
        val person = read(PersonKind.STUDIO, """{"Studio":{"id":11,"name":"MADHOUSE","favourites":5,"media":{"edges":[{"node":{"id":1,"title":{"userPreferred":"A"},"seasonYear":2023}}]}}}""")!!
        assertEquals(listOf(PersonRole(1, "A", year = 2023)), person.works)
    }

    @Test fun member() {
        val person = read(PersonKind.MEMBER, """{"User":{"id":5,"name":"Membre","siteUrl":"https://anilist.co/user/Membre","avatar":{"large":"https://x/m.png"},"statistics":{"anime":{"count":0}},
            "favourites":{"anime":{"nodes":[{"id":1,"title":{"userPreferred":"A"}}]},"characters":{"nodes":[{"id":7,"name":{"full":"Frieren"}}]}}}}""")!!
        assertNull("aucun anime, aucune statistique", person.stats)
        assertEquals(listOf(1) to listOf("Frieren"), person.works.map { it.anime } to person.characters.map { it.name })
        assertNull(read(PersonKind.MEMBER, """{"User":null}"""))
    }
}
