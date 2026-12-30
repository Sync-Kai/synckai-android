package app.synckai.android.data

import kotlinx.coroutines.Dispatchers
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
private const val DEFAULT_WAIT_S = 60L

/** Un champ `null` prend sa valeur par défaut. */
internal val apiJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

sealed interface ApiReply {
    data class Data(val data: JsonObject) : ApiReply
    data object InvalidToken : ApiReply
    data object Failed : ApiReply
}

/** Seul accès au réseau de l'application. Le jeton ne part que vers AniList et n'est jamais noté. */
class AniListApi {
    @Volatile private var pausedUntil = 0L

    /** Fin de la dernière modification de la liste : ce qui a été lu avant n'est plus sûr. */
    @Volatile var wroteAt = 0L
        private set

    suspend fun query(query: String, token: String? = null, variables: JsonObjectBuilder.() -> Unit = {}): ApiReply = withContext(Dispatchers.IO) {
        if (System.currentTimeMillis() < pausedUntil) return@withContext ApiReply.Failed
        val body = buildJsonObject {
            put("query", query)
            putJsonObject("variables", variables)
        }
        try {
            send(body.toString(), token)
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
            connection.outputStream.use { it.write(body.encodeToByteArray()) }
            val status = connection.responseCode
            if (status == TOO_MANY_REQUESTS) {
                val wait = connection.getHeaderField("Retry-After")?.toLongOrNull() ?: DEFAULT_WAIT_S
                pausedUntil = System.currentTimeMillis() + wait * 1000
            }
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
        status == HttpURLConnection.HTTP_OK && reply.errors.isEmpty() && reply.data != null -> ApiReply.Data(reply.data)
        else -> ApiReply.Failed
    }
}

@Serializable private data class Reply(val data: JsonObject? = null, val errors: List<ApiError> = emptyList())
@Serializable private data class ApiError(val message: String = "")
