package app.synckai.android.data

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.list.isAhead
import app.synckai.android.core.list.LikerPage
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedPart
import app.synckai.android.core.list.Like
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.Reply
import app.synckai.android.core.list.ReplyPage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.Serializable

private const val FEED_SIZE = 30

/** Changements de liste seulement : les messages libres des membres ne sont pas demandés. */
internal const val ACTIVITY = "{... on ListActivity{id createdAt status progress likeCount isLiked replyCount isLocked user{id name avatar{medium}}media{id type isAdult title{userPreferred}coverImage{medium}mediaListEntry{status progress}}}}"

/** Texte d'un message sous le même nom que celui d'un statut. */
internal const val MESSAGE = "id createdAt text:message likeCount isLiked replyCount isLocked isPrivate user:messenger{id name avatar{medium}}"

/** Depuis une notification seulement, où il s'agit de la personne : les fils, eux, ne demandent pas ces textes libres. */
internal val ANY_ACTIVITY = "{... on TextActivity{id createdAt text likeCount isLiked replyCount isLocked user{id name avatar{medium}}}... on MessageActivity{$MESSAGE}" + ACTIVITY.drop(1)

/** Comme sur le site : seulement les activités commentées. Les toutes dernières ont quelques secondes, personne n'y a réagi. */
internal const val GLOBAL_FEED = "query(\$before:Int){Page(perPage:$FEED_SIZE){pageInfo{hasNextPage}activities(type:ANIME_LIST,hasRepliesOrTypeText:true,sort:ID_DESC,createdAt_lesser:\$before)$ACTIVITY}}"

/** Les membres suivis, et la personne elle-même. */
internal const val OWN_FEED = "query(\$me:Int,\$before:Int){Page(perPage:$FEED_SIZE){pageInfo{hasNextPage}activities(type:ANIME_LIST,sort:ID_DESC,isFollowing:true,createdAt_lesser:\$before)$ACTIVITY}" +
    "mine:Page(perPage:$FEED_SIZE){pageInfo{hasNextPage}activities(type:ANIME_LIST,sort:ID_DESC,userId:\$me,createdAt_lesser:\$before)$ACTIVITY}}"

private const val REPLY = "{id createdAt text likeCount isLiked user{id name avatar{medium}}}"
internal const val REPLIES = "query(\$id:Int,\$page:Int){Page(page:\$page,perPage:$FEED_SIZE){pageInfo{hasNextPage}activityReplies(activityId:\$id)$REPLY}}"
internal const val SEND_REPLY = "mutation(\$id:Int,\$text:String){SaveActivityReply(activityId:\$id,text:\$text)$REPLY}"
internal const val DELETE_REPLY = "mutation(\$id:Int){DeleteActivityReply(id:\$id){deleted}}"

/** Bascule : AniList rend le nouvel état. */
internal const val LIKE = "mutation(\$id:Int,\$type:LikeableType){ToggleLikeV2(id:\$id,type:\$type){... on ListActivity{likeCount isLiked}... on TextActivity{likeCount isLiked}... on MessageActivity{likeCount isLiked}... on ActivityReply{likeCount isLiked}}}"

/** Membres qui aiment une activité ou un commentaire. */
internal const val LIKERS = "query(\$id:Int,\$type:LikeableType,\$page:Int){Page(page:\$page,perPage:50){pageInfo{hasNextPage}likes(likeableId:\$id,type:\$type){id name avatar{medium}}}}"

/** Membres que la personne suit. */
internal const val FOLLOWED = "query(\$me:Int!,\$page:Int){Page(page:\$page,perPage:50){pageInfo{hasNextPage}following(userId:\$me,sort:USERNAME){id name avatar{medium}}}}"

internal fun parseFollowed(data: JsonObject): LikerPage? = data.read("Page", RawFollowed.serializer())?.let { page -> LikerPage(page.following.mapNotNull { it?.toLink() }, page.pageInfo.hasNextPage) }

internal fun parseLikers(data: JsonObject): LikerPage? = data.read("Page", RawLikers.serializer())?.let { page -> LikerPage(page.likes.mapNotNull { it?.toLink() }, page.pageInfo.hasNextPage) }

internal fun parseLike(data: JsonObject): Like? = data.read("ToggleLikeV2", RawLike.serializer())?.let { Like(it.likeCount, it.isLiked) }

internal fun parseReplies(data: JsonObject, me: Int?): ReplyPage? = data.read("Page", RawReplies.serializer())?.let { page -> ReplyPage(page.activityReplies.mapNotNull { it.toReply(me) }, page.pageInfo.hasNextPage) }

internal fun parseReply(data: JsonObject, me: Int?): Reply? = data.read("SaveActivityReply", RawReply.serializer())?.toReply(me)

internal fun parseReplyDeleted(data: JsonObject): Boolean = data.read("DeleteActivityReply", RawDeleted.serializer())?.deleted == true

/** `null` si la réponse n'a pas la forme attendue. `me` : numéro de la personne. */
internal fun parseFeed(data: JsonObject, me: Int?): List<FeedPart>? {
    val page = data.read("Page", RawFeed.serializer()) ?: return null
    return listOfNotNull(page, data.read("mine", RawFeed.serializer())).map { part ->
        FeedPart(part.activities.mapNotNull { it.toItem(me) }, part.activities.mapNotNull { it.createdAt }.minOrNull()?.times(1000), part.pageInfo.hasNextPage)
    }
}

private val ACTIONS = mapOf(
    "watched episode" to FeedAction.WATCHED,
    "completed" to FeedAction.COMPLETED,
    "plans to watch" to FeedAction.PLANNED,
    "dropped" to FeedAction.DROPPED,
    "paused watching" to FeedAction.PAUSED,
    "rewatched episode" to FeedAction.REWATCHED_EPISODE,
    "rewatched" to FeedAction.REWATCHED,
)

/** Une page peut être incomplète (activités retirées par AniList) : seul `hasNextPage` dit s'il y a une suite. */
@Serializable private data class RawFeed(val activities: List<RawActivity>, val pageInfo: RawNext = RawNext())
@Serializable internal data class RawNext(val hasNextPage: Boolean = false)
@Serializable internal data class RawMember(val id: Int, val name: String, val avatar: RoleImage? = null) {
    fun toLink() = PersonLink(PersonKind.MEMBER, id, name, avatar?.medium.image())
}

@Serializable internal data class FeedMedia(val id: Int, val type: String? = null, val isAdult: Boolean? = null, val title: RoleTitle = RoleTitle(), val coverImage: RoleImage = RoleImage(), val mediaListEntry: ListEntry? = null)

@Serializable
internal data class RawActivity(val id: Int = 0, val createdAt: Long? = null, val status: String? = null, val progress: String? = null, val user: RawMember? = null, val media: FeedMedia? = null, val likeCount: Int = 0, val isLiked: Boolean = false, val replyCount: Int = 0, val isLocked: Boolean = false, val text: String? = null, val isPrivate: Boolean = false) {
    fun toItem(me: Int?): FeedItem? {
        if (user != null && createdAt != null && !text.isNullOrBlank())
            return FeedItem(id, createdAt * 1000, user.toLink(), FeedAction.STATUS, null, 0, "", null, user.id == me, Like(likeCount, isLiked), replyCount, isLocked, text = text, private = isPrivate)
        val action = ACTIONS[status?.trim()?.lowercase()] ?: return null
        val anime = media?.takeIf { it.isAdult != true && it.type != "MANGA" } ?: return null
        if (user == null || createdAt == null) return null
        return FeedItem(id, createdAt * 1000, user.toLink(), action, progress?.trim()?.ifEmpty { null }, anime.id, anime.title.userPreferred ?: "#${anime.id}", anime.coverImage.medium.image(), user.id == me, Like(likeCount, isLiked), replyCount, isLocked, user.id != me && isAhead(action, progress, anime.mediaListEntry?.status, anime.mediaListEntry?.progress ?: 0))
    }
}

@Serializable private data class RawLike(val likeCount: Int, val isLiked: Boolean = false)
@Serializable private data class RawFollowed(val following: List<RawMember?>, val pageInfo: RawNext = RawNext())
@Serializable private data class RawLikers(val likes: List<RawMember?>, val pageInfo: RawNext = RawNext())
@Serializable private data class RawDeleted(val deleted: Boolean = false)
@Serializable private data class RawReplies(val activityReplies: List<RawReply>, val pageInfo: RawNext = RawNext())

@Serializable
private data class RawReply(val id: Int, val createdAt: Long, val text: String? = null, val likeCount: Int = 0, val isLiked: Boolean = false, val user: RawMember? = null) {
    fun toReply(me: Int?): Reply? = user?.let { Reply(id, createdAt * 1000, it.toLink(), text.orEmpty(), Like(likeCount, isLiked), it.id == me) }
}
