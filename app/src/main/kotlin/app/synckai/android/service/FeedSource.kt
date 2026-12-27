package app.synckai.android.service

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

/** Fil et commentaires d'AniList. `null` ou `false` : échec. */
interface FeedSource {
    suspend fun read(global: Boolean, before: Long?): FeedPage?

    /** Ajoute ou retire le « J'aime » ; rend l'état qu'AniList a gardé. */
    suspend fun like(id: Int, reply: Boolean): Like?
    suspend fun likers(id: Int, reply: Boolean, page: Int): LikerPage?
    suspend fun replies(activity: Int, page: Int): ReplyPage?

    /** Publie sous le nom de la personne. */
    suspend fun reply(activity: Int, text: String): Reply?
    suspend fun delete(reply: Int): Boolean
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

    private suspend fun me(): Int? {
        val since = session()?.since ?: return null
        me?.let { if (it.first == since) return it.second }
        return signed { api.viewer(it) }?.let(::parseViewer)?.id?.also { me = since to it }
    }

    private suspend fun signed(query: suspend (String) -> ApiReply): JsonObject? {
        val session = session() ?: return null
        val reply = query(account.open(session) ?: return null)
        if (reply == ApiReply.InvalidToken) account.reject(session)
        return (reply as? ApiReply.Data)?.data
    }
}
