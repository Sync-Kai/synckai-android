package app.synckai.android.service

import app.synckai.android.data.MalList
import app.synckai.android.data.parseLikers
import app.synckai.android.core.list.LikerPage
import app.synckai.android.core.list.FeedPage
import app.synckai.android.core.list.Like
import app.synckai.android.core.list.merged
import app.synckai.android.core.list.Reply
import app.synckai.android.core.list.ReplyPage
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.parseFeed
import app.synckai.android.data.parseLike
import app.synckai.android.data.parseReplies
import app.synckai.android.data.parseReply
import app.synckai.android.data.parseReplyDeleted
import app.synckai.android.data.parseViewer
import kotlinx.serialization.json.JsonObject

/** Fil et commentaires. `null` ou `false` : échec, ou un service qui n'en a pas. */
interface FeedSource {
    suspend fun read(global: Boolean, before: Long?): FeedPage?

    /** Ajoute ou retire le « J'aime » ; rend l'état qu'AniList a gardé. */
    suspend fun like(id: Int, reply: Boolean): Like? = null
    suspend fun likers(id: Int, reply: Boolean, page: Int): LikerPage? = null
    suspend fun replies(activity: Int, page: Int): ReplyPage? = null

    /** Publie sous le nom de la personne. */
    suspend fun reply(activity: Int, text: String): Reply? = null
    suspend fun delete(reply: Int): Boolean = false
}

/** MyAnimeList n'a ni membres suivis ni fil global : seulement les changements de la personne, en une page. */
class MalFeedSource(private val list: MalList) : FeedSource {
    override suspend fun read(global: Boolean, before: Long?): FeedPage? = list.session?.let { list.latest(it) }?.let { FeedPage(it, null) }
}

class AniListFeedSource(private val account: AniListAccount, private val api: AniListList) : FeedSource {
    /** Numéro de la personne, le même pendant toute une session. */
    private var me: Pair<Long, Int>? = null

    override suspend fun read(global: Boolean, before: Long?): FeedPage? {
        val me = me()
        if (global) return account.readPublic { api.globalFeed(it, before) }?.let { parseFeed(it, me) }?.merged()
        if (me == null) return null
        return signed { api.ownFeed(it, me, before) }?.let { parseFeed(it, me) }?.merged()
    }

    override suspend fun like(id: Int, reply: Boolean): Like? = signed { api.like(it, id, reply) }?.let(::parseLike)
    override suspend fun likers(id: Int, reply: Boolean, page: Int): LikerPage? = account.readPublic { api.likers(it, id, reply, page) }?.let(::parseLikers)
    override suspend fun replies(activity: Int, page: Int): ReplyPage? = account.readPublic { api.replies(it, activity, page) }?.let { parseReplies(it, me()) }
    override suspend fun reply(activity: Int, text: String): Reply? = signed { api.sendReply(it, activity, text) }?.let { parseReply(it, me()) }
    override suspend fun delete(reply: Int): Boolean = signed { api.deleteReply(it, reply) }?.let(::parseReplyDeleted) == true

    private fun session(): Account? = account.account.value?.takeIf { it.connected }

    suspend fun me(): Int? {
        val since = session()?.since ?: return null
        me?.let { if (it.first == since) return it.second }
        return signed { api.viewer(it) }?.let(::parseViewer)?.id?.also { me = since to it }
    }

    private suspend fun signed(query: suspend (String) -> ApiReply): JsonObject? = account.readSigned(query)
}

/** Lecture ou écriture avec le compte ; `null` sans lui, ou en cas d'échec. */
suspend fun AniListAccount.readSigned(query: suspend (String) -> ApiReply): JsonObject? {
    val session = account.value?.takeIf { it.connected } ?: return null
    val reply = query(open(session) ?: return null)
    if (reply == ApiReply.InvalidToken) reject(session)
    return (reply as? ApiReply.Data)?.data
}
