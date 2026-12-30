package app.synckai.android.data

import java.text.Collator
import app.synckai.android.core.list.arranged
import app.synckai.android.core.list.ListAnime
import app.synckai.android.core.list.AnimeList
import app.synckai.android.core.list.toIso
import app.synckai.android.core.list.OwnEntry
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.fits
import app.synckai.android.core.list.ListSide
import app.synckai.android.core.list.ListDiff
import app.synckai.android.core.list.ListCopy
import app.synckai.android.core.list.Listed
import java.time.format.DateTimeParseException
import java.time.OffsetDateTime
import kotlinx.serialization.builtins.ListSerializer
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.AiringStatus
import android.net.Uri
import android.text.Html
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
private const val MAL_PAGE = "?fields=my_list_status%7Bstatus,score,num_episodes_watched,is_rewatching,num_times_rewatched,comments,start_date,finish_date%7D"
private const val MAL_WRITTEN_DATES = "?fields=my_list_status%7Bstart_date,finish_date%7D"
private val MAL_DATES = setOf("start_date", "finish_date")
private const val MAL_COMMENTS = "?fields=my_list_status%7Bcomments%7D"
/** Une page suffit pour une liste « en cours ». Sans `nsfw`, MyAnimeList tait certaines séries. */
private const val MAL_WATCHING = "/users/@me/animelist?status=watching&sort=list_updated_at&limit=1000&nsfw=true&fields=list_status,num_episodes,main_picture,nsfw,rating,status"
/** Liste complète, page par page. */
private const val MAL_ALL = "/users/@me/animelist?limit=1000&nsfw=true&fields=list_status%7Bstatus,score,num_episodes_watched,is_rewatching,num_times_rewatched%7D,num_episodes,main_picture,nsfw,rating,alternative_titles"
/** Derniers changements, tous statuts. Autant qu'une page d'AniList, pour ne lui faire qu'une demande. */
private const val MAL_LATEST = "/users/@me/animelist?sort=list_updated_at&limit=50&nsfw=true&fields=list_status,main_picture,nsfw,rating"
private const val CATALOG_PAGE = 50
/** La série n'a pas de fiche sur MyAnimeList. */
private const val NO_ID = 0
private const val MAL_VIEWER = "/users/@me?fields=picture,anime_statistics"

/** `CHANGED` : l'entrée n'est plus celle qui était attendue, rien n'est écrit. */
enum class CopyResult { DONE, CHANGED, FAILED }

/** Lecture d'une fiche avant d'écrire. `Absent` : MyAnimeList n'a pas cette série. */
sealed interface Reading {
    data class Found(val media: ListMedia) : Reading
    data object Absent : Reading
    data object Failed : Reading
}

/**
 * Liste MyAnimeList de la personne. Les séries sont connues par leur fiche AniList, qui donne leur numéro sur MyAnimeList.
 * MyAnimeList ne sert qu'à la liste et au profil : rien de ce qu'il rend n'est écrit sur AniList, sauf si la personne le demande dans les écarts.
 */
class MalList(val account: MalAccount, private val api: MalApi, private val catalog: AniListList) {
    /** Une écriture relit l'entrée puis la remplace : une seule à la fois. */
    val writing = Mutex()
    // Fil principal seulement
    private val ids = HashMap<Int, Int>()

    val session: Account? get() = account.account.value?.takeIf { it.connected }

    /** `NO_ID` : pas de fiche ; `null` : AniList ne répond pas. */
    private suspend fun idOf(mediaId: Int): Int? = if (mediaId < 0) -mediaId else
        ids[mediaId] ?: (catalog.malId(mediaId) as? ApiReply.Data)?.let { parseMalId(it.data) ?: NO_ID }?.also { if (it != NO_ID) ids[mediaId] = it }

    suspend fun read(session: Account, mediaId: Int): Reading {
        val malId = idOf(mediaId) ?: return Reading.Failed
        if (malId == NO_ID) return Reading.Absent
        val reply = call(session, "GET", "/anime/$malId$MAL_ENTRY") ?: return Reading.Failed
        if (reply.status == HttpURLConnection.HTTP_NOT_FOUND) return Reading.Absent
        return reply.ok?.let(::parseMalMedia)?.let(Reading::Found) ?: Reading.Failed
    }

    /** `false` en cas d'échec. */
    suspend fun save(session: Account, mediaId: Int, form: Map<String, String>): Boolean {
        val malId = idOf(mediaId)?.takeIf { it != NO_ID } ?: return false
        return call(session, "PATCH", "/anime/$malId/my_list_status", form)?.ok != null
    }

    /** Ce que la personne a changé dans la fiche. Les dates sont relues : la documentation de l'API ne parle pas de leur écriture. */
    suspend fun edit(session: Account, mediaId: Int, update: ListUpdate.Write?, before: OwnEntry, after: OwnEntry): Boolean {
        val form = malEditForm(update, before, after)
        // Les listes personnalisées n'existent que sur AniList
        if (form.isEmpty()) return true
        if (!save(session, mediaId, form)) return false
        val dates = form.filterKeys { it in MAL_DATES }
        if (dates.isEmpty()) return true
        val entry = call(session, "GET", "/anime/${idOf(mediaId)}$MAL_WRITTEN_DATES")?.ok?.get("my_list_status") as? JsonObject ?: return false
        return dates.all { (key, date) -> entry[key]?.jsonPrimitive?.contentOrNull.orEmpty() == date }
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

    /**
     * Séries en cours. AniList, lu sans le compte, donne leur fiche, le prochain épisode et les plateformes ; une série
     * qu'il ne connaît pas porte son numéro MyAnimeList en négatif. `null` en cas d'échec d'un des deux.
     */
    suspend fun watching(session: Account): List<Series>? {
        val listed = call(session, "GET", MAL_WATCHING)?.ok?.let(::parseMalWatching) ?: return null
        val known = HashMap<Int, Series>()
        for (page in listed.chunked(CATALOG_PAGE)) {
            val reply = catalog.byMal(page.mapNotNull(Series::malId)) as? ApiReply.Data ?: return null
            parseByMal(reply.data)?.forEach { series -> series.malId?.let { known.putIfAbsent(it, series) } } ?: return null
        }
        return listed.map { it.with(known[it.malId]) }.onEach { series -> series.malId?.let { if (series.id > 0) ids[series.id] = it } }
    }

    /** Dernier changement de chaque série, du plus récent au plus ancien : MyAnimeList ne garde pas les précédents. `null` en cas d'échec. */
    suspend fun latest(session: Account): List<FeedItem>? {
        val items = call(session, "GET", MAL_LATEST)?.ok?.let(::parseMalLatest) ?: return null
        if (items.isEmpty()) return items
        // Sans AniList, les fiches s'ouvrent sur MyAnimeList
        val known = (catalog.byMal(items.map(FeedItem::id)) as? ApiReply.Data)?.let { parseByMal(it.data) }.orEmpty().associateBy(Series::malId)
        return items.map { item -> known[item.id]?.let { item.copy(anime = it.id) } ?: item }
    }

    /** Liste complète. `null` en cas d'échec : une liste incomplète ferait croire à des séries absentes. */
    suspend fun all(session: Account): List<Listed>? {
        val listed = mutableListOf<Listed>()
        while (true) {
            val page = call(session, "GET", "$MAL_ALL&offset=${listed.size}")?.ok ?: return null
            val items = parseMalListed(page) ?: return null
            listed += items
            if ((page["paging"] as? JsonObject)?.get("next") == null || items.isEmpty()) return listed.distinctBy { it.malId }
        }
    }

    /** Une liste par statut. AniList n'est pas interrogé : `id` est le numéro MyAnimeList, en négatif. */
    suspend fun lists(session: Account): List<AnimeList>? = all(session)?.byStatus()

    /** La fiche AniList d'une série, demandée seulement à son ouverture. `null` : inconnue, ou AniList ne répond pas. */
    suspend fun mediaId(malId: Int): Int? = ids.entries.find { it.value == malId }?.key
        ?: (catalog.byMal(listOf(malId)) as? ApiReply.Data)?.let { parseByMal(it.data) }?.firstOrNull { it.malId == malId }?.id?.also { ids[it] = malId }

    /** Copie une entrée d'AniList, si celle d'ici est toujours celle de la comparaison et si la fiche convient. */
    suspend fun copy(session: Account, diff: ListDiff, copy: ListCopy): CopyResult = writing.withLock {
        when (val reading = read(session, -diff.malId)) {
            is Reading.Found -> when {
                reading.media.mediaListEntry != diff.mal || !diff.fits(ListSide.ANILIST, reading.media.episodes) -> CopyResult.CHANGED
                save(session, -diff.malId, copy.update?.toMalForm().orEmpty() + copy.score?.let(::malScoreForm).orEmpty()) -> CopyResult.DONE
                else -> CopyResult.FAILED
            }
            else -> CopyResult.FAILED
        }
    }

    /** La fiche d'AniList, lue sans le compte, avec l'entrée de la personne chez MyAnimeList. */
    suspend fun fill(session: Account, page: AnimePage): AnimePage =
        page.malId?.let { call(session, "GET", "/anime/$it$MAL_PAGE") }?.ok?.let(page::withMal) ?: page.copy(canList = false)

    /** Commentaire de l'entrée, vide sans commentaire ; `null` en cas d'échec. */
    suspend fun notes(session: Account, mediaId: Int): String? {
        val malId = idOf(mediaId) ?: return null
        if (malId == NO_ID) return ""
        val data = call(session, "GET", "/anime/$malId$MAL_COMMENTS")?.ok ?: return null
        return parseMalNotes(data)
    }

    /** `false` : le retrait n'est pas passé. Une série déjà absente est un succès. */
    suspend fun remove(session: Account, mediaId: Int): Boolean {
        val malId = idOf(mediaId) ?: return false
        return malId == NO_ID || call(session, "DELETE", "/anime/$malId/my_list_status")?.status.let { it == HttpURLConnection.HTTP_OK || it == HttpURLConnection.HTTP_NOT_FOUND }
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

/** Un champ vide efface la date, 0 retire la note. */
internal fun malEditForm(update: ListUpdate.Write?, before: OwnEntry, after: OwnEntry): Map<String, String> = buildMap {
    update?.let { putAll(it.toMalForm()) }
    if (after.score != before.score) putAll(after.score?.let(::malScoreForm) ?: mapOf("score" to "0"))
    if (after.started != before.started) put("start_date", after.started?.toIso().orEmpty())
    if (after.finished != before.finished) put("finish_date", after.finished?.toIso().orEmpty())
}

fun malPage(malId: Int): String = "https://myanimelist.net/anime/$malId"

internal fun parseMalId(data: JsonObject): Int? = (data["Media"] as? JsonObject)?.get("idMal")?.jsonPrimitive?.intOrNull

/** `null` si la réponse n'a pas la forme attendue : dans le doute, rien n'est écrit. */
internal fun parseMalMedia(data: JsonObject): ListMedia? = try {
    apiJson.decodeFromJsonElement(MalAnime.serializer(), data).toMedia()
} catch (_: SerializationException) {
    null
}

/** `null` si la réponse n'a pas la forme attendue. Sans entrée, la fiche est rendue telle quelle. */
internal fun AnimePage.withMal(data: JsonObject): AnimePage? = try {
    val entry = apiJson.decodeFromJsonElement(MalAnime.serializer(), data).entry
    if (entry == null) this else entry.toEntry()?.let {
        copy(listed = it, comment = entry.comments?.unescaped()?.trim()?.ifEmpty { null }, myScore = it.score.takeIf { score -> score > 0 }, startedOn = parsePartialDate(entry.start), finishedOn = parsePartialDate(entry.finish))
    }
} catch (_: SerializationException) {
    null
}

internal fun parseMalNotes(data: JsonObject): String =
    (data["my_list_status"] as? JsonObject)?.get("comments")?.jsonPrimitive?.contentOrNull.orEmpty().unescaped()

private val ENTITY = Regex("&(?:#(\\d{1,7})|#?\\w+);")

/** MyAnimeList rend ses commentaires échappés (« &eacute; ») : enregistrés ainsi, ils seraient abîmés. */
private fun String.unescaped(): String = ENTITY.replace(this) { found ->
    // Html retirerait un retour à la ligne écrit « &#10; »
    found.groupValues[1].toIntOrNull()?.takeIf(Character::isValidCodePoint)?.let { String(Character.toChars(it)) }
        ?: Html.fromHtml(found.value, Html.FROM_HTML_MODE_LEGACY).toString()
}

/** « 2026-12-27 », « 2026-12 » ou « 2026 ». */
private fun parsePartialDate(text: String?): PartialDate? {
    val parts = text?.split('-')?.map { it.toIntOrNull() } ?: return null
    return PartialDate(parts[0] ?: return null, parts.getOrNull(1)?.takeIf { it in 1..12 }, parts.getOrNull(2)?.takeIf { it > 0 })
}

internal fun parseMalProfile(data: JsonObject): Profile? = try {
    apiJson.decodeFromJsonElement(MalUser.serializer(), data).toProfile()
} catch (_: SerializationException) {
    null
}

/** Séries en cours de MyAnimeList, sans rien d'AniList : `id` est leur numéro en négatif. */
internal fun parseMalWatching(data: JsonObject): List<Series>? = data.read("data", ListSerializer(MalListed.serializer()))?.map { it.toSeries() }

/** `id` : le numéro MyAnimeList ; `anime` : le même en négatif, sans rien d'AniList. */
internal fun parseMalLatest(data: JsonObject): List<FeedItem>? = data.read("data", ListSerializer(MalListed.serializer()))?.mapNotNull { it.toFeed() }?.sortedByDescending { it.at }

/** `null` si une entrée est illisible : dans le doute, rien n'est comparé. */
internal fun parseMalListed(data: JsonObject): List<Listed>? = data.read("data", ListSerializer(MalListed.serializer()))?.map {
    Listed(it.node.id, it.node.title, it.node.cover, it.entry.toEntry() ?: return null, episodes = it.node.episodes.takeIf { count -> count > 0 }, english = it.node.titles?.en?.ifBlank { null })
}

internal fun List<Listed>.byStatus(): List<AnimeList> = groupBy { it.entry.status }.map { (status, listed) ->
    AnimeList(status, animes = listed.mapNotNull { one -> one.malId?.let { ListAnime(-it, one.title, one.cover, one.entry.progress, one.episodes, one.entry.score, one.english) } })
}.arranged(emptyList(), Collator.getInstance()::compare)

/** Ce que MyAnimeList ne dit pas vient de la fiche publique d'AniList ; titre, image et progression restent les siens. */
internal fun Series.with(known: Series?): Series = if (known == null) this else known.copy(
    title = title,
    cover = cover,
    progress = progress,
    episodes = episodes ?: known.episodes,
    updatedAt = updatedAt,
    airing = known.airing ?: airing,
    status = status,
    score = score,
    malId = malId,
)

private val MAL_AIRING = mapOf(
    "currently_airing" to AiringStatus.RELEASING,
    "finished_airing" to AiringStatus.FINISHED,
    "not_yet_aired" to AiringStatus.NOT_YET_RELEASED,
)

@Serializable private data class MalTitles(val en: String? = null)
@Serializable private data class MalPicture(val medium: String? = null, val large: String? = null)

@Serializable
private data class MalNode(val id: Int, val title: String, @SerialName("num_episodes") val episodes: Int = 0, @SerialName("main_picture") val picture: MalPicture? = null, val status: String? = null, @SerialName("alternative_titles") val titles: MalTitles? = null) {
    val cover get() = picture?.let { it.large ?: it.medium }?.takeIf { it.startsWith("https://") }
}

@Serializable
private data class MalListed(val node: MalNode, @SerialName("list_status") val entry: MalEntry) {
    fun toSeries() = Series(
        id = -node.id,
        title = node.title,
        cover = node.cover,
        progress = entry.progress,
        episodes = node.episodes.takeIf { it > 0 },
        updatedAt = entry.updatedAt?.let(::parseMalDate) ?: 0,
        airing = MAL_AIRING[node.status],
        status = if (entry.rewatching) ListStatus.REPEATING else ListStatus.CURRENT,
        score = entry.score.toDouble().takeIf { it > 0 },
        malId = node.id,
    )

    /** `null` sans date, ou avec un statut inconnu. */
    fun toFeed(): FeedItem? {
        val action = when (entry.toEntry()?.status ?: return null) {
            ListStatus.CURRENT -> FeedAction.WATCHED
            ListStatus.REPEATING -> FeedAction.REWATCHED_EPISODE
            ListStatus.COMPLETED -> FeedAction.COMPLETED
            ListStatus.PLANNING -> FeedAction.PLANNED
            ListStatus.PAUSED -> FeedAction.PAUSED
            ListStatus.DROPPED -> FeedAction.DROPPED
        }
        return FeedItem(node.id, entry.updatedAt?.let(::parseMalDate) ?: return null, null, action, entry.progress.takeIf { it > 0 }?.toString(), -node.id, node.title, node.cover, mine = true)
    }
}

private fun parseMalDate(text: String): Long? = try {
    OffsetDateTime.parse(text).toInstant().toEpochMilli()
} catch (_: DateTimeParseException) {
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
    @SerialName("updated_at") val updatedAt: String? = null,
    val comments: String? = null,
    @SerialName("start_date") val start: String? = null,
    @SerialName("finish_date") val finish: String? = null,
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
