package app.synckai.android.data

import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.FeedPart
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.Serializable

private const val FEED_SIZE = 30

/** Changements de liste seulement : les messages libres des membres ne sont pas demandés. */
private const val ACTIVITY = "{... on ListActivity{id createdAt status progress user{id name avatar{medium}}media{id isAdult title{userPreferred}coverImage{medium}}}}"
internal const val GLOBAL_FEED = "query(\$before:Int){Page(perPage:$FEED_SIZE){pageInfo{hasNextPage}activities(type:ANIME_LIST,sort:ID_DESC,createdAt_lesser:\$before)$ACTIVITY}}"

/** Les membres suivis, et la personne elle-même. */
internal const val OWN_FEED = "query(\$me:Int,\$before:Int){Page(perPage:$FEED_SIZE){pageInfo{hasNextPage}activities(type:ANIME_LIST,sort:ID_DESC,isFollowing:true,createdAt_lesser:\$before)$ACTIVITY}" +
    "mine:Page(perPage:$FEED_SIZE){pageInfo{hasNextPage}activities(type:ANIME_LIST,sort:ID_DESC,userId:\$me,createdAt_lesser:\$before)$ACTIVITY}}"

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
@Serializable private data class RawMember(val id: Int, val name: String, val avatar: RoleImage? = null)

@Serializable
private data class RawActivity(val id: Int = 0, val createdAt: Long? = null, val status: String? = null, val progress: String? = null, val user: RawMember? = null, val media: RoleMedia? = null) {
    fun toItem(me: Int?): FeedItem? {
        val action = ACTIONS[status?.trim()?.lowercase()] ?: return null
        val anime = media?.takeIf { it.isAdult != true } ?: return null
        if (user == null || createdAt == null) return null
        return FeedItem(id, createdAt * 1000, PersonLink(PersonKind.MEMBER, user.id, user.name, user.avatar?.medium.image()), action, progress?.trim()?.ifEmpty { null }, anime.id, anime.title.userPreferred ?: "#${anime.id}", anime.coverImage.medium.image(), user.id == me)
    }
}
