package app.synckai.android.data

import app.synckai.android.core.list.Bond
import app.synckai.android.core.list.Circle
import app.synckai.android.core.list.Crowd
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.LikerPage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

private const val BOND_FIELDS = "{isFollowing isFollower isFollowRequested}"
internal const val BOND = "query(\$id:Int){User(id:\$id)$BOND_FIELDS}"

/** Bascule : AniList rend le nouvel état. */
internal const val FOLLOW = "mutation(\$id:Int){ToggleFollow(userId:\$id)$BOND_FIELDS}"

private const val MEMBERS = "{id name avatar{medium}}"

/** Membres qui suivent la personne. */
internal const val FOLLOWERS = "query(\$me:Int!,\$page:Int){Page(page:\$page,perPage:50){pageInfo{hasNextPage}members:followers(userId:\$me,sort:USERNAME)$MEMBERS}}"
internal const val FIND_MEMBERS = "query(\$text:String,\$page:Int){Page(page:\$page,perPage:50){pageInfo{hasNextPage}members:users(search:\$text,sort:SEARCH_MATCH)$MEMBERS}}"

/** Les deux nombres et quelques visages. Deux blocs seulement : AniList compte chacun dans sa limite. */
internal const val CIRCLE = "query(\$me:Int!){followers:Page(perPage:8){pageInfo{total}members:followers(userId:\$me,sort:USERNAME)$MEMBERS}" +
    "following:Page(perPage:8){pageInfo{total}members:following(userId:\$me,sort:USERNAME)$MEMBERS}}"

/** Les derniers messages, dans les deux sens. `recipientId` : vérifié à la lecture. */
private const val MESSAGES = "{... on MessageActivity{$MESSAGE recipientId}}"
internal const val CHAT = "query(\$me:Int,\$them:Int){sent:Page(perPage:25){activities(type:MESSAGE,userId:\$them,messengerId:\$me,sort:ID_DESC)$MESSAGES}" +
    "received:Page(perPage:25){activities(type:MESSAGE,userId:\$me,messengerId:\$them,sort:ID_DESC)$MESSAGES}}"
internal const val SEND_MESSAGE = "mutation(\$id:Int,\$text:String,\$private:Boolean){SaveMessageActivity(recipientId:\$id,message:\$text,private:\$private){$MESSAGE recipientId}}"

internal fun parseBond(data: JsonObject): Bond? = (data.read("User", RawBond.serializer()) ?: data.read("ToggleFollow", RawBond.serializer()))?.let { Bond(it.isFollowing == true, it.isFollower == true, it.isFollowRequested == true) }

internal fun parseMembers(data: JsonObject): LikerPage? = data.read("Page", RawMembers.serializer())?.let { page -> LikerPage(page.members.mapNotNull { it?.toLink() }, page.pageInfo.hasNextPage) }

internal fun parseCircle(data: JsonObject): Circle? {
    val followers = data.read("followers", RawCrowd.serializer()) ?: return null
    val following = data.read("following", RawCrowd.serializer()) ?: return null
    return Circle(followers.toCrowd(), following.toCrowd())
}

/** Du plus récent au plus ancien. Rien d'autre que ce que ces deux personnes se sont écrit. */
internal fun parseChat(data: JsonObject, me: Int, them: Int): List<FeedItem>? {
    val sent = data.read("sent", RawChat.serializer()) ?: return null
    val received = data.read("received", RawChat.serializer()) ?: return null
    val both = setOf(me, them)
    return (sent.activities + received.activities).filter { it.user != null && it.user.id != it.recipientId && setOf(it.user.id, it.recipientId) == both }.mapNotNull { it.toItem(me) }.distinctBy { it.id }.sortedByDescending { it.at }
}

internal fun parseSentMessage(data: JsonObject, me: Int): FeedItem? = data.read("SaveMessageActivity", RawActivity.serializer())?.toItem(me)

@Serializable private data class RawBond(val isFollowing: Boolean? = null, val isFollower: Boolean? = null, val isFollowRequested: Boolean? = null)
@Serializable private data class RawMembers(val members: List<RawMember?>, val pageInfo: RawNext = RawNext())
@Serializable private data class RawTotal(val total: Int)
@Serializable private data class RawCrowd(val members: List<RawMember?>, val pageInfo: RawTotal) {
    fun toCrowd() = Crowd(pageInfo.total, members.mapNotNull { it?.toLink() })
}
@Serializable private data class RawChat(val activities: List<RawActivity>)
