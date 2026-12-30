package app.synckai.android.data

import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.BellItem
import app.synckai.android.core.list.BellKind
import app.synckai.android.core.list.BellPage
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

private const val BELL_SIZE = 30
private const val SITE = "https://anilist.co"
private const val USER = "user{id name avatar{medium}}"
private const val MEDIA = "media{id type isAdult siteUrl title{userPreferred}coverImage{medium}}"

internal const val UNREAD = "{Viewer{unreadNotificationCount}}"

/** `reset` : la personne les ouvre, AniList les marque comme lues. Sinon la lecture ne change rien. */
internal val NOTIFICATIONS = "query(\$page:Int,\$reset:Boolean){Page(page:\$page,perPage:$BELL_SIZE){pageInfo{hasNextPage}notifications(resetNotificationCount:\$reset){__typename " +
    "... on AiringNotification{id type createdAt episode $MEDIA}" +
    listOf("RelatedMediaAddition", "MediaDataChange", "MediaMerge").joinToString("") { "... on ${it}Notification{id type createdAt $MEDIA}" } +
    "... on MediaDeletionNotification{id type createdAt deletedMediaTitle}" +
    listOf("Following", "FollowRequest", "FollowRequestAccepted").joinToString("") { "... on ${it}Notification{id type createdAt $USER}" } +
    "... on ActivityMessageNotification{id type createdAt activityId $USER message{$MESSAGE}}" +
    listOf("Mention", "Reply", "ReplySubscribed", "Like", "ReplyLike").joinToString("") { "... on Activity${it}Notification{id type createdAt activityId $USER activity$ANY_ACTIVITY}" } +
    listOf("Mention", "Reply", "Subscribed", "Like").joinToString("") { "... on ThreadComment${it}Notification{id type createdAt commentId $USER thread{id}}" } +
    "... on ThreadLikeNotification{id type createdAt threadId $USER}" +
    listOf("Media", "Staff", "Character").joinToString("") { "... on ${it}SubmissionUpdateNotification{id type createdAt}" } + "}}}"

private val KINDS = mapOf(
    "AIRING" to BellKind.EPISODE,
    "RELATED_MEDIA_ADDITION" to BellKind.RELATED,
    "MEDIA_DATA_CHANGE" to BellKind.CHANGED,
    "MEDIA_MERGE" to BellKind.CHANGED,
    "MEDIA_DELETION" to BellKind.REMOVED,
    "FOLLOWING" to BellKind.FOLLOW,
    "FOLLOW_REQUEST" to BellKind.FOLLOW_REQUEST,
    "FOLLOW_REQUEST_ACCEPTED" to BellKind.FOLLOW_ACCEPTED,
    "ACTIVITY_MESSAGE" to BellKind.MESSAGE,
    "ACTIVITY_MENTION" to BellKind.MENTION,
    "ACTIVITY_REPLY" to BellKind.REPLY,
    "ACTIVITY_REPLY_SUBSCRIBED" to BellKind.REPLY_TOO,
    "ACTIVITY_LIKE" to BellKind.LIKE,
    "ACTIVITY_REPLY_LIKE" to BellKind.REPLY_LIKE,
    "THREAD_COMMENT_MENTION" to BellKind.MENTION,
    "THREAD_COMMENT_REPLY" to BellKind.FORUM_REPLY,
    "THREAD_SUBSCRIBED" to BellKind.FORUM_REPLY,
    "THREAD_COMMENT_LIKE" to BellKind.FORUM_LIKE,
    "THREAD_LIKE" to BellKind.FORUM_LIKE,
)

private val ABOUT_ANIME = setOf(BellKind.EPISODE, BellKind.RELATED, BellKind.CHANGED)
private val WITHOUT_MEMBER = ABOUT_ANIME + BellKind.REMOVED + BellKind.OTHER

internal fun parseUnread(data: JsonObject): Int? = data.read("Viewer", RawUnread.serializer())?.unreadNotificationCount

/** `me` : numéro de la personne. */
internal fun parseNotifications(data: JsonObject, me: Int?): BellPage? = data.read("Page", RawBell.serializer())?.let { page -> BellPage(page.notifications.mapNotNull { it?.toItem(me) }, page.pageInfo.hasNextPage) }

private fun unread(id: Int) = FeedItem(id, 0, null, FeedAction.STATUS, null, 0, "", null)

@Serializable private data class RawUnread(val unreadNotificationCount: Int = 0)
@Serializable private data class RawBell(val notifications: List<RawNotice?> = emptyList(), val pageInfo: RawNext = RawNext())
@Serializable private data class RawThread(val id: Int)
@Serializable private data class RawBellMedia(val id: Int, val type: String? = null, val isAdult: Boolean? = null, val siteUrl: String? = null, val title: RoleTitle = RoleTitle(), val coverImage: RoleImage = RoleImage())

@Serializable
private data class RawNotice(
    val id: Int = 0,
    val type: String? = null,
    val createdAt: Long = 0,
    val episode: Int? = null,
    val media: RawBellMedia? = null,
    val deletedMediaTitle: String? = null,
    val user: RawMember? = null,
    val activityId: Int? = null,
    val activity: RawActivity? = null,
    val message: RawActivity? = null,
    val commentId: Int? = null,
    val threadId: Int? = null,
    val thread: RawThread? = null,
) {
    /** `null` : retirée par AniList, ou pour adultes. Un type inconnu renvoie au site. */
    fun toItem(me: Int?): BellItem? {
        if (id == 0 || media?.isAdult == true) return null
        val kind = KINDS[type] ?: BellKind.OTHER
        if (if (kind in WITHOUT_MEMBER) kind in ABOUT_ANIME && media == null else user == null) return null
        val topic = thread?.id ?: threadId
        val page = when {
            topic != null -> "$SITE/forum/thread/$topic" + commentId?.let { "/comment/$it" }.orEmpty()
            activityId != null -> "$SITE/activity/$activityId"
            media != null -> media.siteUrl?.takeIf { it.startsWith("$SITE/") }
            kind == BellKind.FOLLOW || kind == BellKind.FOLLOW_ACCEPTED || kind == BellKind.REMOVED -> null
            else -> "$SITE/notifications"
        }
        return BellItem(
            id, kind, createdAt * 1000, user?.toLink(), media?.id?.takeIf { media.type == "ANIME" }, media?.title?.userPreferred ?: deletedMediaTitle,
            media?.coverImage?.medium.image(), episode, page,
            // Sans elle, son numéro suffit : elle sera lue à l'ouverture
            if (topic != null) unread(topic).copy(forum = true, comment = commentId) else activityId?.let { (activity ?: message)?.toTalk(me) ?: unread(it) },
        )
    }
}
