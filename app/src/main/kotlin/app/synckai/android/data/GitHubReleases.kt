package app.synckai.android.data

import app.synckai.android.core.update.versionNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val REPOSITORY = "Sync-Kai/synckai-android"
private const val LATEST = "https://api.github.com/repos/$REPOSITORY/releases/latest"
private const val FILES = "https://github.com/$REPOSITORY/releases/download/"
private const val TIMEOUT_MS = 20_000

/** Une version publiée. `size` : celle de son APK, en octets. */
data class Release(val version: Int, val apk: String, val size: Long)

interface ReleaseSource {
    /** La dernière version publiée, `null` sans réponse ou sans APK. */
    suspend fun latest(): Release?

    /** Bloquant : hors du fil principal. */
    fun open(release: Release): InputStream
}

@Serializable
private class GitHubRelease(@SerialName("tag_name") val tag: String, val assets: List<GitHubFile> = emptyList())

@Serializable
private class GitHubFile(val name: String, val size: Long, @SerialName("browser_download_url") val url: String)

/** `null` : pas une version, ou aucun APK de ce dépôt. */
internal fun parseRelease(body: String): Release? {
    val release = try {
        apiJson.decodeFromString(GitHubRelease.serializer(), body)
    } catch (_: SerializationException) {
        return null
    }
    val file = release.assets.firstOrNull { it.name.endsWith(".apk") && it.url.startsWith(FILES) && it.size > 0 } ?: return null
    return Release(versionNumber(release.tag) ?: return null, file.url, file.size)
}

/** Les versions publiées sur la page GitHub de SyncKai. */
object GitHubReleases : ReleaseSource {
    override suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        try {
            read(LATEST).use { parseRelease(it.readBytes().decodeToString()) }
        } catch (_: IOException) {
            null
        }
    }

    override fun open(release: Release) = read(release.apk)

    private fun read(url: String): InputStream {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "SyncKai-Android")
        // Un refus (404, 403) lève une IOException
        return connection.inputStream
    }
}
