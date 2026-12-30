package app.synckai.android.service

import app.synckai.android.data.parseSubscribed
import app.synckai.android.data.parseThreadComments
import app.synckai.android.data.parseThread
import app.synckai.android.data.parseSentComment
import app.synckai.android.data.parseBranch
import app.synckai.android.data.parseActivity
import app.synckai.android.core.list.Likeable
import app.synckai.android.core.list.FeedItem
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
    suspend fun like(id: Int, kind: Likeable): Like? = null
    suspend fun likers(id: Int, kind: Likeable, page: Int): LikerPage? = null

    /** Le reste d'une activité ou d'un sujet dont seul le numéro est connu. */
    suspend fun talk(item: FeedItem): FeedItem? = null

    /** `page` à zéro : la branche du commentaire à montrer d'abord. */
    suspend fun replies(item: FeedItem, page: Int): ReplyPage? = null

    /** Suit un sujet du forum, ou non ; rend ce qu'AniList a gardé. */
    suspend fun follow(item: FeedItem, on: Boolean): Boolean? = null

    /** Publie sous le nom de la personne. */
    suspend fun reply(item: FeedItem, text: String): Reply? = null
    suspend fun delete(item: FeedItem, reply: Int): Boolean = false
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

    override suspend fun like(id: Int, kind: Likeable): Like? = signed { api.like(it, id, kind) }?.let(::parseLike)
    override suspend fun likers(id: Int, kind: Likeable, page: Int): LikerPage? = account.readPublic { api.likers(it, id, kind, page) }?.let(::parseLikers)
    override suspend fun talk(item: FeedItem): FeedItem? = account.readPublic { api.talk(it, item.id, item.forum) }?.let { if (item.forum) parseThread(it, me())?.copy(comment = item.comment, ahead = item.ahead) else parseActivity(it, me()) }
    override suspend fun replies(item: FeedItem, page: Int): ReplyPage? {
        val comment = item.comment
        if (page == 0 && comment != null) return account.readPublic { api.branch(it, comment) }?.let { parseBranch(it, me()) }
        return account.readPublic { api.replies(it, item.id, item.forum, page) }?.let { if (item.forum) parseThreadComments(it, me()) else parseReplies(it, me()) }
    }
    override suspend fun follow(item: FeedItem, on: Boolean): Boolean? = signed { api.subscribe(it, item.id, on) }?.let(::parseSubscribed)
    override suspend fun reply(item: FeedItem, text: String): Reply? =
        if (item.forum) signed { api.sendComment(it, item.id, item.comment, text) }?.let { parseSentComment(it, me()) } else signed { api.sendReply(it, item.id, text) }?.let { parseReply(it, me()) }
    override suspend fun delete(item: FeedItem, reply: Int): Boolean = signed { api.deleteReply(it, reply, item.forum) }?.let { parseReplyDeleted(it, item.forum) } == true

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
