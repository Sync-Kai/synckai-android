package app.synckai.android.data

import app.synckai.android.core.profile.AccountChoices
import app.synckai.android.core.list.Likeable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.OwnEntry
import app.synckai.android.core.list.ListCopy
import app.synckai.android.core.list.Listed
import androidx.core.net.toUri
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.NextEpisode
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Release
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.SearchFilters
import app.synckai.android.core.list.Series
import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.add
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerialName

private const val ENTRY = "query(\$id:Int!){Media(id:\$id,type:ANIME){episodes mediaListEntry{status progress repeat score}}}"
private const val SAVE = "mutation(\$id:Int!,\$progress:Int!,\$status:MediaListStatus!,\$repeat:Int){" +
    "SaveMediaListEntry(mediaId:\$id,progress:\$progress,status:\$status,repeat:\$repeat){status progress repeat}}"
private const val COPY = "mutation(\$id:Int!,\$progress:Int,\$status:MediaListStatus,\$repeat:Int,\$score:Float){" +
    "SaveMediaListEntry(mediaId:\$id,progress:\$progress,status:\$status,repeat:\$repeat,score:\$score){status progress repeat}}"
private const val EDIT = "mutation(\$id:Int!,\$progress:Int,\$status:MediaListStatus,\$repeat:Int,\$score:Float,\$started:FuzzyDateInput,\$finished:FuzzyDateInput,\$lists:[String]){" +
    "SaveMediaListEntry(mediaId:\$id,progress:\$progress,status:\$status,repeat:\$repeat,score:\$score,startedAt:\$started,completedAt:\$finished,customLists:\$lists){status progress repeat}}"
private const val MAL_ID = "query(\$id:Int!){Media(id:\$id,type:ANIME){idMal}}"
private const val SCORE = "mutation(\$id:Int!,\$score:Float!){SaveMediaListEntry(mediaId:\$id,score:\$score){status progress repeat}}"
private const val OWN_ENTRY = "query(\$id:Int!){Media(id:\$id,type:ANIME){mediaListEntry{id notes customLists}}}"
private const val NOTES = "mutation(\$id:Int!,\$notes:String){SaveMediaListEntry(mediaId:\$id,notes:\$notes){status progress repeat}}"
private const val REMOVE = "mutation(\$id:Int!){DeleteMediaListEntry(id:\$id){deleted}}"
private const val VIEWER = "{Viewer{id mediaListOptions{scoreFormat}}}"
private const val WATCHING = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME,status_in:[CURRENT,REPEATING]){lists{entries{" +
    "status progress score updatedAt media{id idMal isAdult episodes duration status title{userPreferred}coverImage{extraLarge color}nextAiringEpisode{episode airingAt}externalLinks{url}}}}}}"
private const val COMPARED = "query(\$user:Int!){MediaListCollection(userId:\$user,type:ANIME){lists{entries{" +
    "status progress repeat score media{id idMal isAdult episodes title{userPreferred}coverImage{medium}}}}}}"
private const val BY_MAL = "query(\$ids:[Int]){Page(perPage:50){media(idMal_in:\$ids,type:ANIME){id idMal episodes duration status nextAiringEpisode{episode airingAt}externalLinks{url}}}}"
private const val RELEASES = "query(\$ids:[Int],\$from:Int,\$to:Int,\$page:Int){Page(page:\$page,perPage:50){pageInfo{hasNextPage}" +
    "airingSchedules(mediaId_in:\$ids,airingAt_greater:\$from,airingAt_lesser:\$to,sort:TIME){id mediaId episode airingAt}}}"

/** Fiche et entrée de liste de la personne, lues juste avant d'écrire. */
@Serializable
data class ListMedia(val episodes: Int? = null, val mediaListEntry: ListEntry? = null)

/** Liste AniList de la personne connectée. */
class AniListList(private val api: AniListApi) {
    /** Une écriture relit l'entrée puis la remplace : une seule à la fois, sinon un épisode terminé et un « + » se perdraient. */
    val writing = Mutex()

    suspend fun choices(token: String): ApiReply = api.query(CHOICES, token)

    suspend fun choose(token: String, before: AccountChoices, after: AccountChoices): ApiReply = api.query(CHOOSE, token) { changes(before, after) }

    suspend fun viewer(token: String): ApiReply = api.query(VIEWER, token)

    suspend fun profile(token: String): ApiReply = api.query(PROFILE, token)

    suspend fun watching(token: String, userId: Int): ApiReply = api.query(WATCHING, token) { put("user", userId) }

    /** Fiches publiques de numéros MyAnimeList, lues sans le compte. 50 au plus. */
    suspend fun byMal(malIds: List<Int>): ApiReply = api.query(BY_MAL) { putJsonArray("ids") { malIds.forEach { add(it) } } }

    /** Calendrier public, lu sans le compte. `from` (compris) et `to` (exclu) en ms. */
    suspend fun releases(seriesIds: Set<Int>, from: Long, to: Long, page: Int): ApiReply = api.query(RELEASES) {
        putJsonArray("ids") { seriesIds.forEach { add(it) } }
        put("from", from / 1000 - 1)
        put("to", to / 1000)
        put("page", page)
    }

    /** Liste complète, à comparer avec celle de MyAnimeList. */
    suspend fun compared(token: String, userId: Int): ApiReply = api.query(COMPARED, token) { put("user", userId) }

    /** Toutes les listes, avec les personnalisées. */
    suspend fun lists(token: String, userId: Int): ApiReply = api.query(OWN_LISTS, token) { put("user", userId) }

    /** Toute la liste, avec les dates de fin. */
    suspend fun cast(token: String?, ids: List<Int>): ApiReply = api.query(YEAR_CAST, token) { putJsonArray("ids") { ids.forEach { add(it) } } }

    suspend fun year(token: String, userId: Int): ApiReply = api.query(YEAR_LIST, token) { put("user", userId) }

    suspend fun whole(token: String, userId: Int): ApiReply = api.query(WHOLE_LIST, token) { put("user", userId) }

    /** Fiche complète ; `token` ajoute l'entrée de la personne. */
    suspend fun page(token: String?, mediaId: Int): ApiReply = api.query(ANIME_PAGE, token) { put("id", mediaId) }

    /** Tout AniList. `before` : en ms ; `token` : pour les « J'aime » de la personne. */
    suspend fun globalFeed(token: String?, before: Long?): ApiReply = api.query(GLOBAL_FEED, token) { before?.let { put("before", it / 1000) } }

    suspend fun ownFeed(token: String, userId: Int, before: Long?): ApiReply = api.query(OWN_FEED, token) {
        put("me", userId)
        before?.let { put("before", it / 1000) }
    }

    suspend fun like(token: String, id: Int, kind: Likeable): ApiReply = api.query(LIKE, token) {
        put("id", id)
        put("type", kind.name)
    }

    suspend fun likers(token: String?, id: Int, kind: Likeable, page: Int): ApiReply = api.query(LIKERS, token) {
        put("id", id)
        put("type", kind.name)
        put("page", page)
    }

    /** Une activité, ou un sujet du forum. */
    suspend fun talk(token: String?, id: Int, forum: Boolean): ApiReply = api.query(if (forum) THREAD else ONE_ACTIVITY, token) { put("id", id) }

    suspend fun replies(token: String?, id: Int, forum: Boolean, page: Int): ApiReply = api.query(if (forum) THREAD_COMMENTS else REPLIES, token) {
        put("id", id)
        put("page", page)
    }

    suspend fun branch(token: String?, comment: Int): ApiReply = api.query(THREAD_COMMENT, token) { put("id", comment) }

    suspend fun sendReply(token: String, activity: Int, text: String): ApiReply = api.query(SEND_REPLY, token) {
        put("id", activity)
        put("text", text)
    }

    /** `parent` : le commentaire auquel la personne répond. */
    suspend fun sendComment(token: String, thread: Int, parent: Int?, text: String): ApiReply = api.query(SEND_COMMENT, token) {
        put("id", thread)
        if (parent != null) put("parent", parent)
        put("text", text)
    }

    suspend fun deleteReply(token: String, id: Int, forum: Boolean): ApiReply = api.query(if (forum) DELETE_COMMENT else DELETE_REPLY, token) { put("id", id) }

    /** Nombre de notifications non lues. Ne marque rien comme lu. */
    suspend fun unread(token: String): ApiReply = api.query(UNREAD, token)

    /** `open` : la personne les ouvre, elles deviennent lues sur AniList aussi. */
    suspend fun notifications(token: String, page: Int, open: Boolean): ApiReply = api.query(NOTIFICATIONS, token) {
        put("page", page)
        put("reset", open)
    }

    /** Fiche publique ; avec le compte, elle dit aussi si la personne l'aime. */
    suspend fun person(token: String?, kind: PersonKind, id: Int): ApiReply = api.query(personQuery(kind), token) { put("id", id) }

    suspend fun loved(token: String, kind: String, id: Int): ApiReply = api.query(lovedQuery(kind), token) { put("id", id) }

    suspend fun toggleLoved(token: String, kind: String, id: Int): ApiReply = api.query(toggleLovedQuery(kind), token) { put("id", id) }

    suspend fun origin(token: String, id: Int): ApiReply = api.query(ORIGIN_ENTRY, token) { put("id", id) }

    suspend fun planOrigin(token: String, id: Int): ApiReply = api.query(PLAN_ORIGIN, token) { put("id", id) }

    /** Une critique en entier. */
    suspend fun critique(token: String?, id: Int): ApiReply = api.query(CRITIQUE, token) { put("id", id) }

    /** Notes que les membres suivis ont données à ces animes, les plus hautes d'abord. */
    suspend fun friendScores(token: String, animes: List<Int>, page: Int): ApiReply = api.query(FRIEND_SCORES, token) {
        putJsonArray("ids") { animes.forEach(::add) }
        put("page", page)
    }

    suspend fun friends(token: String, anime: Int): ApiReply = api.query(FRIENDS, token) { put("id", anime) }

    suspend fun topics(token: String?, anime: Int, page: Int): ApiReply = api.query(TOPICS, token) {
        put("id", anime)
        put("page", page)
    }

    /** `on` : ses nouvelles réponses vont dans les notifications. */
    suspend fun subscribe(token: String, thread: Int, on: Boolean): ApiReply = api.query(SUBSCRIBE, token) {
        put("id", thread)
        put("on", on)
    }

    /** Rôles d'un doubleur dans la liste de la personne. */
    suspend fun voice(token: String, id: Int): ApiReply = api.query(VOICE, token) { put("id", id) }

    suspend fun find(token: String?, text: String, filters: SearchFilters, page: Int): ApiReply = api.query(FIND_ANIME, token) {
        put("page", page)
        if (text.isNotEmpty()) put("search", text)
        if (filters.genres.isNotEmpty()) putJsonArray("genres") { filters.genres.forEach { add(it) } }
        if (filters.tags.isNotEmpty()) putJsonArray("tags") { filters.tags.forEach { add(it) } }
        filters.year?.let { put("year", it) }
        filters.season?.let { put("season", it.name) }
        filters.format?.let { put("format", it) }
        filters.status?.let { put("status", it.name) }
        put("sort", filters.sortFor(text).api)
    }

    /** Relations publiques, lues sans le compte. */
    suspend fun sequels(ids: List<Int>): ApiReply = api.query(SEQUELS) { putJsonArray("ids") { ids.forEach { add(it) } } }

    /** Les mêmes, avec la fiche elle-même, à partir des numéros MyAnimeList. */
    suspend fun sequelsByMal(malIds: List<Int>): ApiReply = api.query(BY_MAL_SEQUELS) { putJsonArray("ids") { malIds.forEach { add(it) } } }

    /** Fiches et leurs relations, publiques et lues sans le compte. */
    suspend fun franchise(ids: List<Int>): ApiReply = api.query(FRANCHISE) { putJsonArray("ids") { ids.forEach { add(it) } } }

    /** Entrées de la personne pour ces fiches. */
    suspend fun entries(token: String, ids: List<Int>): ApiReply = api.query(LIST_ENTRIES, token) { putJsonArray("ids") { ids.forEach { add(it) } } }

    suspend fun rated(token: String, userId: Int): ApiReply = api.query(RATED_LIST, token) { put("user", userId) }

    /** « À regarder », avec les fiches. */
    suspend fun planned(token: String, userId: Int): ApiReply = api.query(PLANNED, token) { put("user", userId) }

    suspend fun followed(token: String, userId: Int, page: Int): ApiReply = api.query(FOLLOWED, token) {
        put("me", userId)
        put("page", page)
    }

    suspend fun followers(token: String, userId: Int, page: Int): ApiReply = api.query(FOLLOWERS, token) {
        put("me", userId)
        put("page", page)
    }

    suspend fun circle(token: String, userId: Int): ApiReply = api.query(CIRCLE, token) { put("me", userId) }

    suspend fun members(token: String?, text: String, page: Int): ApiReply = api.query(FIND_MEMBERS, token) {
        put("text", text)
        put("page", page)
    }

    suspend fun bond(token: String, member: Int): ApiReply = api.query(BOND, token) { put("id", member) }

    suspend fun toggleFollow(token: String, member: Int): ApiReply = api.query(FOLLOW, token) { put("id", member) }

    suspend fun chat(token: String, me: Int, them: Int): ApiReply = api.query(CHAT, token) {
        put("me", me)
        put("them", them)
    }

    suspend fun sendMessage(token: String, member: Int, text: String, private: Boolean): ApiReply = api.query(SEND_MESSAGE, token) {
        put("id", member)
        put("text", text)
        put("private", private)
    }

    /** Listes de la personne et d'un membre. */
    suspend fun both(token: String, me: Int, them: Int): ApiReply = api.query(BOTH_LISTS, token) {
        put("me", me)
        put("them", them)
    }

    /** Fiches publiques, lues sans le compte. 50 au plus. */
    suspend fun cards(ids: List<Int>): ApiReply = api.query(CARDS) { putJsonArray("ids") { ids.forEach { add(it) } } }

    /** Recommandations publiques, lues sans le compte. */
    suspend fun recommendations(ids: List<Int>): ApiReply = api.query(RECOMMENDATIONS) { putJsonArray("ids") { ids.forEach { add(it) } } }

    suspend fun relations(ids: List<Int>): ApiReply = api.query(RELATIONS) { putJsonArray("ids") { ids.forEach { add(it) } } }

    suspend fun bestOfSeason(season: AnimeSeason, year: Int): ApiReply = api.query(BEST_OF_SEASON) {
        put("season", season.name)
        put("year", year)
    }

    suspend fun saveScore(token: String, mediaId: Int, score: Double): ApiReply = api.query(SCORE, token) {
        put("id", mediaId)
        put("score", score)
    }

    /** Numéro de l'entrée et commentaire de la personne. */
    suspend fun own(token: String, mediaId: Int): ApiReply = api.query(OWN_ENTRY, token) { put("id", mediaId) }

    suspend fun saveNotes(token: String, mediaId: Int, notes: String): ApiReply = api.query(NOTES, token) {
        put("id", mediaId)
        put("notes", notes)
    }

    /** `entryId` : numéro de l'entrée de liste, pas de la fiche. */
    suspend fun remove(token: String, entryId: Int): ApiReply = api.query(REMOVE, token) { put("id", entryId) }

    /** Numéro de la fiche sur MyAnimeList, public et lu sans le compte. */
    suspend fun malId(mediaId: Int): ApiReply = api.query(MAL_ID) { put("id", mediaId) }

    suspend fun read(token: String, mediaId: Int): ApiReply = api.query(ENTRY, token) { put("id", mediaId) }

    /** Seulement ce qui change ; `score` : au format du profil. */
    suspend fun copy(token: String, mediaId: Int, copy: ListCopy, score: Double?): ApiReply = api.query(COPY, token) {
        put("id", mediaId)
        copy.update?.let {
            put("progress", it.progress)
            put("status", it.status.name)
            it.repeat?.let { repeat -> put("repeat", repeat) }
        }
        score?.let { put("score", it) }
    }

    /** Seulement ce que la personne a changé ; `score` : au format du profil, 0 pour la retirer ; `lists` : toutes celles où il sera, `null` sans changement. */
    suspend fun edit(token: String, mediaId: Int, update: ListUpdate.Write?, before: OwnEntry, after: OwnEntry, score: Double?, lists: List<String>?): ApiReply = api.query(EDIT, token) {
        put("id", mediaId)
        update?.let {
            put("progress", it.progress)
            put("status", it.status.name)
            it.repeat?.let { repeat -> put("repeat", repeat) }
        }
        score?.let { put("score", it) }
        if (after.started != before.started) putDate("started", after.started)
        if (after.finished != before.finished) putDate("finished", after.finished)
        lists?.let { names -> putJsonArray("lists") { names.forEach { add(it) } } }
    }

    suspend fun save(token: String, mediaId: Int, update: ListUpdate.Write): ApiReply = api.query(SAVE, token) {
        put("id", mediaId)
        put("progress", update.progress)
        put("status", update.status.name)
        // Absent : le nombre de revisionnages reste inchangé
        update.repeat?.let { put("repeat", it) }
    }
}

/** `null` partout : la date est effacée. */
private fun JsonObjectBuilder.putDate(key: String, date: PartialDate?) = putJsonObject(key) {
    put("year", date?.year)
    put("month", date?.month)
    put("day", date?.day)
}

/** `null` si la réponse n'a pas la forme attendue : dans le doute, rien n'est écrit. */
internal fun parseListMedia(data: JsonObject): ListMedia? = data.read("Media", ListMedia.serializer())

/** Entrée telle qu'AniList l'a enregistrée. */
internal fun parseSaved(data: JsonObject): ListEntry? = data.read("SaveMediaListEntry", ListEntry.serializer())

/** `null` si la réponse est illisible ; `entry` : `null` quand la série n'est pas dans la liste. */
internal fun parseOwn(data: JsonObject): OwnMedia? = data.read("Media", OwnMedia.serializer())

internal fun parseRemoved(data: JsonObject): Boolean = data.read("DeleteMediaListEntry", Removed.serializer())?.deleted == true

internal fun parseViewer(data: JsonObject): Viewer? = data.read("Viewer", Viewer.serializer())

/** Séries en cours, une seule fois chacune : une série peut être aussi dans une liste personnalisée. */
internal fun parseWatching(data: JsonObject): List<Series>? =
    data.read("MediaListCollection", Collection.serializer())?.lists?.flatMap { it.entries }?.distinctBy { it.media.id }?.map { it.toSeries() }

internal fun parseByMal(data: JsonObject): List<Series>? = data.read("Page", MediaPage.serializer())?.media?.map { it.toSeries() }

/** `more` : AniList a une page de plus. */
internal data class ReleasePage(val releases: List<Release>, val more: Boolean)

internal fun parseReleases(data: JsonObject): ReleasePage? =
    data.read("Page", AiringPage.serializer())?.let { page -> ReleasePage(page.airingSchedules.map { Release(it.id, it.mediaId, it.episode, it.airingAt * 1000) }, page.pageInfo.hasNextPage) }

internal fun <T> JsonObject.read(key: String, serializer: KSerializer<T>): T? = try {
    get(key)?.let { apiJson.decodeFromJsonElement(serializer, it) }
} catch (_: SerializationException) {
    null
}

@Serializable internal data class OwnMedia(@SerialName("mediaListEntry") val entry: OwnNotes? = null)
@Serializable internal data class OwnNotes(val id: Int, val notes: String? = null, val customLists: JsonElement? = null)
@Serializable private data class Removed(val deleted: Boolean = false)
/** Une série par fiche, même rangée dans plusieurs listes. Notes au format du profil. */
internal fun parseCompared(data: JsonObject): List<Listed>? =
    data.read("MediaListCollection", ComparedList.serializer())?.lists?.flatMap { it.entries }?.distinctBy { it.media.id }?.map {
        Listed(it.media.idMal, it.media.title.userPreferred ?: "#${it.media.id}", it.media.coverImage.medium?.takeIf { url -> url.startsWith("https://") }, ListEntry(it.status, it.progress, it.repeat, it.score), it.media.id, it.media.episodes)
    }

@Serializable private data class ComparedList(val lists: List<ComparedGroup> = emptyList())
@Serializable private data class ComparedGroup(val entries: List<ComparedEntry> = emptyList())
@Serializable private data class ComparedEntry(val status: ListStatus, val progress: Int = 0, val repeat: Int = 0, val score: Double = 0.0, val media: ComparedMedia)
@Serializable private data class ComparedMedia(val id: Int, val idMal: Int? = null, val episodes: Int? = null, val title: ComparedTitle = ComparedTitle(), val coverImage: ComparedCover = ComparedCover())
@Serializable private data class ComparedTitle(val userPreferred: String? = null)
@Serializable private data class ComparedCover(val medium: String? = null)

@Serializable data class Viewer(val id: Int, val mediaListOptions: ListOptions = ListOptions())
@Serializable data class ListOptions(val scoreFormat: ScoreFormat = ScoreFormat.POINT_10_DECIMAL)

@Serializable private data class AiringPage(val pageInfo: PageInfo = PageInfo(), val airingSchedules: List<AiringNode>)
@Serializable private data class PageInfo(val hasNextPage: Boolean = false)
@Serializable private data class AiringNode(val id: Int, val mediaId: Int, val episode: Int, val airingAt: Long)

@Serializable private data class Collection(val lists: List<ListedGroup> = emptyList())
@Serializable private data class ListedGroup(val entries: List<ListedEntry> = emptyList())
@Serializable private data class ListedTitle(val userPreferred: String? = null)
@Serializable private data class ListedCover(val extraLarge: String? = null, val color: String? = null)
@Serializable private data class ListedAiring(val episode: Int, val airingAt: Long)
@Serializable private data class ListedLink(val url: String? = null)

@Serializable
private data class ListedMedia(
    val id: Int,
    val idMal: Int? = null,
    val episodes: Int? = null,
    val duration: Int? = null,
    val status: AiringStatus? = null,
    val title: ListedTitle = ListedTitle(),
    val coverImage: ListedCover = ListedCover(),
    val nextAiringEpisode: ListedAiring? = null,
    val externalLinks: List<ListedLink> = emptyList(),
) {
    fun toSeries() = Series(
        id = id,
        title = title.userPreferred ?: "#$id",
        cover = coverImage.extraLarge?.takeIf { it.startsWith("https://") },
        episodes = episodes,
        minutes = duration,
        next = nextAiringEpisode?.let { NextEpisode(it.episode, it.airingAt * 1000) },
        airing = status,
        links = externalLinks.map { it.url }.toPlatformLinks(),
        malId = idMal,
        color = coverImage.color,
    )
}

@Serializable private data class MediaPage(val media: List<ListedMedia> = emptyList())

@Serializable
private data class ListedEntry(val status: ListStatus, val progress: Int = 0, val score: Double = 0.0, val updatedAt: Long = 0, val media: ListedMedia) {
    fun toSeries() = media.toSeries().copy(progress = progress, updatedAt = updatedAt * 1000, status = status, score = score.takeIf { it > 0 })
}

/** Un lien par application suivie. */
internal fun List<String?>.toPlatformLinks(): List<PlatformLink> = mapNotNull { it?.let(::platformLink) }.distinctBy { it.platform }.sortedBy { it.platform }

/** Lien vers une application suivie, `null` pour toute autre adresse. */
private fun platformLink(raw: String): PlatformLink? {
    // Les vieux liens d'AniList sont en http (« http://www.crunchyroll.com/one-piece »)
    val url = if (raw.startsWith("http://")) "https://" + raw.removePrefix("http://") else raw
    val uri = url.toUri()
    if (uri.scheme != "https") return null
    val host = uri.host.orEmpty().removePrefix("www.")
    val platform = when {
        host == "crunchyroll.com" -> Platform.CRUNCHYROLL
        host == "animationdigitalnetwork.com" || host == "animationdigitalnetwork.fr" || host == "animationdigitalnetwork.de" -> Platform.ADN
        host == "netflix.com" -> Platform.NETFLIX
        host == "disneyplus.com" -> Platform.DISNEY
        host == "primevideo.com" || host.startsWith("amazon.") -> Platform.PRIME
        else -> return null
    }
    return PlatformLink(platform, url)
}
