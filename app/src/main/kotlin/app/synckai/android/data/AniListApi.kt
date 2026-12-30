package app.synckai.android.data

import app.synckai.android.core.sync.secondsLeft
import app.synckai.android.core.sync.waitSeconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val API = "https://graphql.anilist.co"
private const val TIMEOUT_MS = 10_000
private const val TOO_MANY_REQUESTS = 429

/** Un champ `null` prend sa valeur par défaut. */
internal val apiJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

sealed interface ApiReply {
    data class Data(val data: JsonObject) : ApiReply
    data object InvalidToken : ApiReply
    data object Failed : ApiReply
}

/** Seul accès au réseau de l'application. Le jeton ne part que vers AniList et n'est jamais noté. `titles` : langue des titres choisie dans l'app, `null` pour celle du compte. */
class AniListApi(private val titles: () -> TitleLanguage? = { null }) {
    private val pause = MutableStateFlow(0L)

    /** Date de fin de la pause demandée par AniList, 0 s'il n'en a pas demandé. Passée, elle ne compte plus : `secondsLeft`. */
    val pausedUntil = pause.asStateFlow()

    /** Fin de la dernière modification de la liste : ce qui a été lu avant n'est plus sûr. */
    @Volatile var wroteAt = 0L
        private set

    /** Ce qui a été lu avant n'est plus bon : la langue des titres a changé. */
    fun expire() {
        wroteAt = System.currentTimeMillis()
    }

    suspend fun query(query: String, token: String? = null, variables: JsonObjectBuilder.() -> Unit = {}): ApiReply = withContext(Dispatchers.IO) {
        if (secondsLeft(pause.value, System.currentTimeMillis()) > 0) return@withContext ApiReply.Failed
        val language = titles()
        val body = buildJsonObject {
            put("query", language?.let(query::titledIn) ?: query)
            putJsonObject("variables", variables)
        }
        try {
            send(body.toString(), token).let { if (language != null && it is ApiReply.Data) ApiReply.Data(it.data.withUsualTitles()) else it }
        } catch (_: IOException) {
            ApiReply.Failed
        } finally {
            if (query.startsWith("mutation")) wroteAt = System.currentTimeMillis()
        }
    }

    private fun send(body: String, token: String?): ApiReply {
        val connection = URL(API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "SyncKai-Android")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            val bytes = body.encodeToByteArray()
            // Sans taille annoncée, Android peut renvoyer seul la requête si la connexion tombe : un message partirait deux fois
            connection.setFixedLengthStreamingMode(bytes.size)
            connection.outputStream.use { it.write(bytes) }
            val status = connection.responseCode
            if (status == TOO_MANY_REQUESTS) pause.value = System.currentTimeMillis() + waitSeconds(connection.getHeaderField("Retry-After")) * 1000
            val stream = if (status < HttpURLConnection.HTTP_BAD_REQUEST) connection.inputStream else connection.errorStream
            return parseReply(status, stream?.use { it.readBytes().decodeToString() }.orEmpty(), token != null)
        } finally {
            connection.disconnect()
        }
    }
}

/** AniList répond souvent 400 « Invalid token », et pas 401, pour un jeton révoqué. */
internal fun parseReply(status: Int, body: String, signedIn: Boolean): ApiReply {
    val reply = try {
        apiJson.decodeFromString(Reply.serializer(), body)
    } catch (_: SerializationException) {
        Reply()
    }
    return when {
        signedIn && (status == HttpURLConnection.HTTP_UNAUTHORIZED || reply.errors.any { it.message.contains("invalid token", ignoreCase = true) }) -> ApiReply.InvalidToken
        status == HttpURLConnection.HTTP_OK && reply.errors.isEmpty() && reply.data != null -> ApiReply.Data(reply.data.withoutAdultImages())
        else -> ApiReply.Failed
    }
}

@Serializable private data class Reply(val data: JsonObject? = null, val errors: List<ApiError> = emptyList())
@Serializable private data class ApiError(val message: String = "")
