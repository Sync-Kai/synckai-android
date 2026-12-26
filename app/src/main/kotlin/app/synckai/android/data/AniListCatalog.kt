package app.synckai.android.data

import app.synckai.android.core.anime.CatalogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

private const val API = "https://graphql.anilist.co"
private const val TIMEOUT_MS = 10_000
private const val TOO_MANY_REQUESTS = 429
private const val DEFAULT_WAIT_S = 60L
private const val QUERY = "query(\$search:String){Page(perPage:10){media(search:\$search,type:ANIME){" +
    "title{romaji english native}synonyms format episodes duration relations{edges{relationType}}externalLinks{url}}}}"

private val json = Json { ignoreUnknownKeys = true }
private val ACCENTS = Regex("\\p{Mn}+")

/** Recherche publique d'AniList : seul le titre est envoyé, jamais un compte ni un identifiant. */
class AniListCatalog {
    private var pausedUntil = 0L

    /** `null` si la recherche n'a pas pu se faire, liste vide si AniList ne trouve rien. */
    suspend fun search(title: String): List<CatalogEntry>? = withContext(Dispatchers.IO) {
        val found = request(title)
        // AniList ignore les synonymes accentués : « Moi, quand je me réincarne en Slime » ne se trouve que sans accents
        val plain = title.withoutAccents()
        if (found?.isEmpty() == true && plain != title) request(plain) else found
    }

    private fun request(search: String): List<CatalogEntry>? {
        if (System.currentTimeMillis() < pausedUntil) return null
        val body = buildJsonObject {
            put("query", QUERY)
            putJsonObject("variables") { put("search", search) }
        }
        return try {
            val connection = URL(API).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", "SyncKai-Android")
                connection.outputStream.use { it.write(body.toString().encodeToByteArray()) }
                if (connection.responseCode == TOO_MANY_REQUESTS) {
                    val wait = connection.getHeaderField("Retry-After")?.toLongOrNull() ?: DEFAULT_WAIT_S
                    pausedUntil = System.currentTimeMillis() + wait * 1000
                }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) null
                else parseCatalog(connection.inputStream.use { it.readBytes().decodeToString() })
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        }
    }
}

private fun String.withoutAccents(): String = Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACCENTS, "")

/** Réponse d'AniList en fiches, `null` si elle n'a pas la forme attendue. */
internal fun parseCatalog(response: String): List<CatalogEntry>? = try {
    json.decodeFromString(Response.serializer(), response).data?.page?.media?.map { media ->
        CatalogEntry(
            titles = listOfNotNull(media.title.romaji, media.title.english, media.title.native) + media.synonyms,
            format = media.format,
            episodes = media.episodes,
            minutes = media.duration,
            hasSequel = media.relations?.edges.orEmpty().any { it.relationType == "SEQUEL" },
            links = media.externalLinks.orEmpty().mapNotNull { it.url },
        )
    }
} catch (_: SerializationException) {
    null
}

@Serializable private data class Response(val data: Data? = null)
@Serializable private data class Data(@SerialName("Page") val page: Page? = null)
@Serializable private data class Page(val media: List<Media> = emptyList())
@Serializable private data class Title(val romaji: String? = null, val english: String? = null, val native: String? = null)
@Serializable private data class Relations(val edges: List<Edge> = emptyList())
@Serializable private data class Edge(val relationType: String? = null)
@Serializable private data class Link(val url: String? = null)

@Serializable
private data class Media(
    val title: Title,
    val synonyms: List<String> = emptyList(),
    val format: String? = null,
    val episodes: Int? = null,
    val duration: Int? = null,
    val relations: Relations? = null,
    val externalLinks: List<Link>? = null,
)
