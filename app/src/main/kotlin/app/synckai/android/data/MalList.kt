package app.synckai.android.data

import android.net.Uri
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.daysWatched
import app.synckai.android.core.profile.orderedStatuses
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection

/** Accolades encodées : `java.net.URL` les laisserait telles quelles. */
private const val MAL_ENTRY = "?fields=num_episodes,my_list_status%7Bstatus,score,num_episodes_watched,is_rewatching,num_times_rewatched%7D"
private const val MAL_COMMENTS = "?fields=my_list_status%7Bcomments%7D"
/** La série n'a pas de fiche sur MyAnimeList. */
private const val NO_ID = 0
private const val MAL_VIEWER = "/users/@me?fields=picture,anime_statistics"

/** Lecture d'une fiche avant d'écrire. `Absent` : MyAnimeList n'a pas cette série. */
sealed interface Reading {
    data class Found(val media: ListMedia) : Reading
    data object Absent : Reading
    data object Failed : Reading
}

/**
 * Liste MyAnimeList de la personne. Les séries sont connues par leur fiche AniList, qui donne leur numéro sur MyAnimeList.
 * MyAnimeList ne sert qu'à la liste et au profil : rien de ce qu'il rend n'est mêlé aux données d'AniList.
 */
class MalList(private val account: MalAccount, private val api: MalApi, private val catalog: AniListList) {
    /** Une écriture relit l'entrée puis la remplace : une seule à la fois. */
    val writing = Mutex()
    // Fil principal seulement
    private val ids = HashMap<Int, Int>()

    val session: Account? get() = account.account.value?.takeIf { it.connected }

    /** Page de la série sur MyAnimeList, `null` si elle n'existe pas ou reste inconnue. */
    suspend fun page(mediaId: Int): String? = idOf(mediaId)?.takeIf { it != NO_ID }?.let(::malPage)

    /** `NO_ID` : pas de fiche ; `null` : AniList ne répond pas. */
    private suspend fun idOf(mediaId: Int): Int? =
        ids[mediaId] ?: (catalog.malId(mediaId) as? ApiReply.Data)?.let { parseMalId(it.data) ?: NO_ID }?.also { if (it != NO_ID) ids[mediaId] = it }

    suspend fun read(session: Account, mediaId: Int): Reading {
        val malId = idOf(mediaId) ?: return Reading.Failed
        if (malId == NO_ID) return Reading.Absent
        val reply = call(session, "GET", "/anime/$malId$MAL_ENTRY") ?: return Reading.Failed
        if (reply.status == HttpURLConnection.HTTP_NOT_FOUND) return Reading.Absent
        return reply.ok?.let(::parseMalMedia)?.let(Reading::Found) ?: Reading.Failed
    }

    /** `false` en cas d'échec. À appeler après `read`, qui connaît le numéro de la fiche. */
    suspend fun save(session: Account, mediaId: Int, form: Map<String, String>): Boolean {
        val malId = ids[mediaId] ?: return false
        return call(session, "PATCH", "/anime/$malId/my_list_status", form)?.ok != null
    }

    /**
     * Reporte un changement fait par la personne. `change` rend ce qu'il faut écrire d'après l'entrée de MyAnimeList, `null` : rien.
     * `false` : le changement n'est pas passé ; sans compte, il n'y a rien à faire.
     */
    suspend fun edit(mediaId: Int, change: (ListMedia) -> Map<String, String>?): Boolean {
        val session = this.session ?: return true
        return writing.withLock {
            when (val reading = read(session, mediaId)) {
                is Reading.Found -> change(reading.media)?.let { save(session, mediaId, it) } ?: true
                Reading.Absent -> true
                Reading.Failed -> false
            }
        }
    }

    /** Commentaire de l'entrée, `null` sans commentaire, sans compte ou en cas d'échec. */
    suspend fun notes(mediaId: Int): String? {
        val session = this.session ?: return null
        val malId = idOf(mediaId)?.takeIf { it != NO_ID } ?: return null
        val entry = call(session, "GET", "/anime/$malId$MAL_COMMENTS")?.ok?.get("my_list_status") as? JsonObject
        return entry?.get("comments")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
    }

    /** `false` : le retrait n'est pas passé. Une série déjà absente est un succès. */
    suspend fun remove(mediaId: Int): Boolean {
        val session = this.session ?: return true
        return writing.withLock {
            val malId = idOf(mediaId) ?: return@withLock false
            malId == NO_ID || call(session, "DELETE", "/anime/$malId/my_list_status")?.status.let { it == HttpURLConnection.HTTP_OK || it == HttpURLConnection.HTTP_NOT_FOUND }
        }
    }

    suspend fun profile(session: Account): Profile? = call(session, "GET", MAL_VIEWER)?.ok?.let(::parseMalProfile)

    /** `null` : session fermée, ou renouvellement impossible pour l'instant. */
    private suspend fun call(session: Account, method: String, path: String, form: Map<String, String>? = null): MalReply? {
        val first = account.token(session.since) as? MalToken.Valid ?: return null
        val reply = api.call(method, path, first.value, form)
        if (reply.status != HttpURLConnection.HTTP_UNAUTHORIZED) return reply
        val second = account.token(session.since, rejected = first.value) as? MalToken.Valid ?: return null
        return api.call(method, path, second.value, form)
    }

    private val MalReply.ok: JsonObject? get() = data?.takeIf { status == HttpURLConnection.HTTP_OK }
}

/** Un revisionnage reste « completed » sur MyAnimeList, avec `is_rewatching`. */
private val MAL_STATUS = mapOf(
    ListStatus.CURRENT to "watching",
    ListStatus.PLANNING to "plan_to_watch",
    ListStatus.COMPLETED to "completed",
    ListStatus.PAUSED to "on_hold",
    ListStatus.DROPPED to "dropped",
    ListStatus.REPEATING to "completed",
)

/** Le statut et `is_rewatching` partent toujours ensemble : toute autre écriture sort d'un revisionnage. */
internal fun ListUpdate.Write.toMalForm(): Map<String, String> = buildMap {
    put("status", MAL_STATUS.getValue(status))
    put("is_rewatching", (status == ListStatus.REPEATING).toString())
    put("num_watched_episodes", progress.toString())
    repeat?.let { put("num_times_rewatched", it.toString()) }
}

/** `score` : sur 10. MyAnimeList ne connaît que les notes entières, arrondies en dessous comme dans l'extension. */
internal fun malScoreForm(score: Double): Map<String, String> = mapOf("score" to score.toInt().coerceIn(1, 10).toString())

fun malPage(malId: Int): String = "https://myanimelist.net/anime/$malId"

internal fun parseMalId(data: JsonObject): Int? = (data["Media"] as? JsonObject)?.get("idMal")?.jsonPrimitive?.intOrNull

/** `null` si la réponse n'a pas la forme attendue : dans le doute, rien n'est écrit. */
internal fun parseMalMedia(data: JsonObject): ListMedia? = try {
    apiJson.decodeFromJsonElement(MalAnime.serializer(), data).toMedia()
} catch (_: SerializationException) {
    null
}

internal fun parseMalProfile(data: JsonObject): Profile? = try {
    apiJson.decodeFromJsonElement(MalUser.serializer(), data).toProfile()
} catch (_: SerializationException) {
    null
}

@Serializable
private data class MalAnime(val id: Int, @SerialName("num_episodes") val episodes: Int = 0, @SerialName("my_list_status") val entry: MalEntry? = null) {
    fun toMedia(): ListMedia? {
        val known = entry?.let { it.toEntry() ?: return null }
        // 0 : nombre d'épisodes inconnu
        return ListMedia(episodes.takeIf { it > 0 }, known)
    }
}

@Serializable
private data class MalEntry(
    val status: String,
    val score: Int = 0,
    @SerialName("num_episodes_watched") val progress: Int,
    @SerialName("is_rewatching") val rewatching: Boolean = false,
    @SerialName("num_times_rewatched") val repeat: Int = 0,
) {
    fun toEntry(): ListEntry? {
        val known = MAL_STATUS.entries.find { it.value == status }?.key ?: return null
        return ListEntry(if (rewatching) ListStatus.REPEATING else known, progress, repeat, score.toDouble())
    }
}

@Serializable
private data class MalStatistics(
    @SerialName("num_items_watching") val watching: Int = 0,
    @SerialName("num_items_completed") val completed: Int = 0,
    @SerialName("num_items_on_hold") val paused: Int = 0,
    @SerialName("num_items_dropped") val dropped: Int = 0,
    @SerialName("num_items_plan_to_watch") val planned: Int = 0,
    @SerialName("num_items") val items: Int = 0,
    @SerialName("num_days") val days: Double = 0.0,
    @SerialName("num_episodes") val episodes: Int = 0,
    @SerialName("num_times_rewatched") val rewatched: Int? = null,
    @SerialName("mean_score") val mean: Double = 0.0,
)

@Serializable
private data class MalUser(val name: String, val picture: String? = null, @SerialName("anime_statistics") val statistics: MalStatistics = MalStatistics()) {
    fun toProfile() = Profile(
        name = name,
        picture = picture?.takeIf { it.startsWith("https://") },
        page = "https://myanimelist.net/profile/${Uri.encode(name)}",
        stats = ProfileStats(
            animes = (statistics.items - statistics.planned).coerceAtLeast(0),
            episodes = statistics.episodes,
            days = daysWatched((statistics.days * 24 * 60).toInt()),
            format = ScoreFormat.POINT_10,
            rewatched = statistics.rewatched,
            mean = (statistics.mean * 10).takeIf { it > 0 },
            statuses = orderedStatuses(
                mapOf(
                    ListStatus.CURRENT to statistics.watching,
                    ListStatus.COMPLETED to statistics.completed,
                    ListStatus.PAUSED to statistics.paused,
                    ListStatus.DROPPED to statistics.dropped,
                    ListStatus.PLANNING to statistics.planned,
                ),
            ),
        ),
    )
}
