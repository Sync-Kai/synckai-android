package app.synckai.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val MAL_API = "https://api.myanimelist.net/v2"
private const val MAL_TOKEN = "https://myanimelist.net/v1/oauth2/token"
private const val MAL_TIMEOUT_MS = 10_000
private const val MAL_TOO_MANY = 429
private const val MAL_WAIT_S = 60L

/** `status` : 0 quand MyAnimeList n'a pas pu être joint ; `data` : `null` si la réponse n'est pas un objet JSON. */
data class MalReply(val status: Int, val data: JsonObject? = null)

/** Seul accès à MyAnimeList. Les jetons ne partent que vers lui et ne sont jamais notés. */
class MalApi {
    @Volatile private var pausedUntil = 0L

    /** Fin de la dernière modification de la liste : ce qui a été lu avant n'est plus sûr. */
    @Volatile var wroteAt = 0L
        private set

    /** Échange d'un code ou renouvellement, en client public : aucun secret. */
    suspend fun token(params: Map<String, String>): MalReply = send("POST", MAL_TOKEN, null, params + ("client_id" to MAL_CLIENT_ID))

    suspend fun call(method: String, path: String, token: String, form: Map<String, String>? = null): MalReply = try {
        send(method, MAL_API + path, token, form)
    } finally {
        if (method != "GET") wroteAt = System.currentTimeMillis()
    }

    private suspend fun send(method: String, url: String, token: String?, form: Map<String, String>?): MalReply = withContext(Dispatchers.IO) {
        if (System.currentTimeMillis() < pausedUntil) return@withContext MalReply(0)
        try {
            exchange(method, url, token, form)
        } catch (_: IOException) {
            MalReply(0)
        }
    }

    private fun exchange(method: String, url: String, token: String?, form: Map<String, String>?): MalReply {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = MAL_TIMEOUT_MS
            connection.readTimeout = MAL_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "SyncKai-Android")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (form != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                connection.outputStream.use { it.write(form.encoded().encodeToByteArray()) }
            }
            val status = connection.responseCode
            if (status == MAL_TOO_MANY) {
                val wait = connection.getHeaderField("Retry-After")?.toLongOrNull() ?: MAL_WAIT_S
                pausedUntil = System.currentTimeMillis() + wait * 1000
            }
            val stream = if (status < HttpURLConnection.HTTP_BAD_REQUEST) connection.inputStream else connection.errorStream
            return MalReply(status, parseObject(stream?.use { it.readBytes().decodeToString() }.orEmpty()))
        } finally {
            connection.disconnect()
        }
    }
}

private fun parseObject(body: String): JsonObject? = try {
    (apiJson.parseToJsonElement(body) as? JsonObject)?.withoutAdultImages()
} catch (_: SerializationException) {
    null
}

internal fun Map<String, String>.encoded(): String = entries.joinToString("&") { (key, value) -> URLEncoder.encode(key, "UTF-8") + "=" + URLEncoder.encode(value, "UTF-8") }
