package app.synckai.android.data

import app.synckai.android.core.anime.CatalogEntry
import app.synckai.android.core.matching.CatalogRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

private const val API = "https://graphql.anilist.co"
private const val TIMEOUT_MS = 10_000
private const val TOO_MANY_REQUESTS = 429
private const val DEFAULT_WAIT_S = 60L
private const val PER_PAGE = 20
private const val MAX_CACHED = 50

/** Champs lus par le moteur de correspondance (engine/media.ts) et par `judgeAnime`. */
private const val FIELDS = "id format episodes duration status countryOfOrigin seasonYear startDate{year month day}endDate{year month day}" +
    "title{romaji english native}synonyms externalLinks{url}relations{edges{relationType node{id type format}}}"
private const val SEARCH = "query(\$search:String){Page(perPage:$PER_PAGE){media(search:\$search,type:ANIME){$FIELDS}}}"
private const val BY_IDS = "query(\$ids:[Int]){Page(perPage:50){media(id_in:\$ids,type:ANIME){$FIELDS}}}"

private val json = Json { ignoreUnknownKeys = true }
private val ACCENTS = Regex("\\p{Mn}+")

/** Recherche publique d'AniList : seul le titre est envoyé, jamais un compte ni un identifiant. */
class AniListCatalog {
    private var pausedUntil = 0L

    /** Réponses gardées le temps du processus : le filtre « anime » et le moteur posent les mêmes questions. */
    private val cache = object : LinkedHashMap<String, JsonArray>() {
        override fun removeEldestEntry(eldest: Map.Entry<String, JsonArray>) = size > MAX_CACHED
    }
    private val oneAtATime = Mutex()

    /** `null` si la recherche n'a pas pu se faire, liste vide si AniList ne trouve rien. */
    suspend fun search(title: String): List<CatalogEntry>? = media(title)?.toEntries()

    /** Réponse aux demandes du moteur de correspondance, `null` dès que l'une d'elles échoue. */
    suspend fun answer(request: CatalogRequest): List<JsonArray>? = when (request) {
        is CatalogRequest.Search -> request.titles.map { media(it) ?: return null }
        is CatalogRequest.ByIds -> {
            val ids = request.ids.sorted()
            cached("ids:$ids", BY_IDS) { putJsonArray("ids") { ids.forEach { add(it) } } }?.let(::listOf)
        }
    }

    private suspend fun media(title: String): JsonArray? {
        val found = cached("search:${title.lowercase()}", SEARCH) { put("search", title) }
        // AniList ignore les synonymes accentués : « Moi, quand je me réincarne en Slime » ne se trouve que sans accents
        val plain = title.withoutAccents()
        return if (found?.isEmpty() == true && plain != title) media(plain) else found
    }

    private suspend fun cached(key: String, query: String, variables: JsonObjectBuilder.() -> Unit): JsonArray? = oneAtATime.withLock {
        cache[key] ?: withContext(Dispatchers.IO) { request(query, variables) }?.also { cache[key] = it }
    }

    private fun request(query: String, variables: JsonObjectBuilder.() -> Unit): JsonArray? {
        if (System.currentTimeMillis() < pausedUntil) return null
        val body = buildJsonObject {
            put("query", query)
            putJsonObject("variables", variables)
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
                else parsePage(connection.inputStream.use { it.readBytes().decodeToString() })
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        }
    }
}

private fun String.withoutAccents(): String = Normalizer.normalize(this, Normalizer.Form.NFD).replace(ACCENTS, "")

/** Fiches d'une réponse d'AniList, `null` si elle n'a pas la forme attendue. */
internal fun parsePage(response: String): JsonArray? = try {
    json.decodeFromString(Response.serializer(), response).data?.page?.media?.also { it.toEntries() }
} catch (_: SerializationException) {
    null
}

internal fun JsonArray.toEntries(): List<CatalogEntry> = map { element ->
    val media = json.decodeFromJsonElement(Media.serializer(), element)
    CatalogEntry(
        titles = listOfNotNull(media.title.romaji, media.title.english, media.title.native) + media.synonyms,
        format = media.format,
        episodes = media.episodes,
        minutes = media.duration,
        hasSequel = media.relations?.edges.orEmpty().any { it.relationType == "SEQUEL" },
        links = media.externalLinks.orEmpty().mapNotNull { it.url },
    )
}

@Serializable private data class Response(val data: Data? = null)
@Serializable private data class Data(@SerialName("Page") val page: Page? = null)
@Serializable private data class Page(val media: JsonArray = JsonArray(emptyList()))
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
