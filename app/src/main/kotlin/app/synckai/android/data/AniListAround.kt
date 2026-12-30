package app.synckai.android.data

import app.synckai.android.core.list.Friend
import app.synckai.android.core.list.Topic
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Les membres suivis qui ont cet anime. Leurs entrées privées n'y sont pas. */
internal const val FRIENDS = "query(\$id:Int){Page(perPage:50){mediaList(mediaId:\$id,isFollowing:true,sort:UPDATED_TIME_DESC){status progress score(format:POINT_10_DECIMAL)user{id name avatar{medium}}}}}"

/** Les sujets du forum sur cet anime, les derniers créés d'abord : ceux des derniers épisodes. */
internal const val TOPICS = "query(\$id:Int,\$page:Int){Page(page:\$page,perPage:50){pageInfo{hasNextPage}threads(mediaCategoryId:\$id,sort:ID_DESC){id title replyCount repliedAt}}}"
internal const val SUBSCRIBE = "mutation(\$id:Int,\$on:Boolean){ToggleThreadSubscription(threadId:\$id,subscribe:\$on){id isSubscribed}}"

data class TopicPage(val items: List<Topic>, val more: Boolean)

/** `me` : la personne n'est pas son amie. */
internal fun parseFriends(data: JsonObject, me: Int?): List<Friend>? = data.read("Page", RawFriends.serializer())?.let { page ->
    page.mediaList.mapNotNull { entry -> if (entry?.user == null || entry.status == null || entry.user.id == me) null else Friend(entry.user.toLink(), entry.status, entry.progress ?: 0, entry.score?.takeIf { it > 0 }) }.distinctBy { it.member.id }
}

internal fun parseTopics(data: JsonObject): TopicPage? = data.read("Page", RawTopics.serializer())?.let { page ->
    TopicPage(page.threads.mapNotNull { topic -> topic?.title?.let { Topic(topic.id, it.trim(), topic.replyCount ?: 0, (topic.repliedAt ?: 0) * 1000) } }, page.pageInfo.hasNextPage)
}

internal fun parseSubscribed(data: JsonObject): Boolean? = data.read("ToggleThreadSubscription", RawSubscribed.serializer())?.isSubscribed

@Serializable private data class RawFriends(val mediaList: List<RawFriend?>)
@Serializable private data class RawFriend(val status: ListStatus? = null, val progress: Int? = null, val score: Double? = null, val user: RawMember? = null)
@Serializable private data class RawTopics(val threads: List<RawTopicLine?>, val pageInfo: RawNext = RawNext())
@Serializable private data class RawTopicLine(val id: Int, val title: String? = null, val replyCount: Int? = null, val repliedAt: Long? = null)
@Serializable private data class RawSubscribed(val isSubscribed: Boolean? = null)
