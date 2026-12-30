package app.synckai.android.service

import app.synckai.android.core.list.Likeable
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.Like
import app.synckai.android.core.list.Reply
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Le fil global change à chaque seconde : il n'est relu qu'à la demande, ou après ce délai. */
private const val FRESH_MS = 2 * 60_000L

/** `items` : `null` pendant la première lecture. `before` : la suite commence là, `null` à la fin. */
data class FeedState(val global: Boolean = false, val items: List<FeedItem>? = null, val before: Long? = null, val loading: Boolean = false, val failed: Boolean = false, val talk: Talk? = null, val likers: Likers? = null) {
    /** Sans les membres masqués par la personne. */
    fun without(hidden: Set<Int>) = if (hidden.isEmpty()) this else copy(
        items = items?.filter { it.mine || it.member?.id !in hidden },
        talk = talk?.copy(replies = talk.replies?.filter { it.mine || it.member.id !in hidden }),
        likers = likers?.copy(members = likers.members?.filterNot { it.id in hidden }),
    )
}

/** Commentaires ouverts. `replies` : `null` pendant la première lecture ; `next` : page suivante, `null` à la fin ; `draft` : gardé si l'envoi échoue. */
data class Talk(val item: FeedItem, val replies: List<Reply>? = null, val next: Int? = null, val loading: Boolean = false, val failed: Boolean = false, val draft: String = "", val sending: Boolean = false, val notSent: Boolean = false)

/** Qui aime une activité, un sujet ou un commentaire. `count` : le compte du cœur ; `members` : `null` pendant la première lecture ; `next` : page suivante, `null` à la fin. */
data class Likers(val id: Int, val kind: Likeable, val count: Int, val members: List<PersonLink>? = null, val next: Int? = null, val loading: Boolean = false, val failed: Boolean = false)

/** Fil d'activité d'AniList et ses commentaires, jamais gardés sur le téléphone. */
class FeedReader(private val scope: CoroutineScope, private val clock: () -> Long = System::currentTimeMillis, private val source: FeedSource) {
    private val shown = MutableStateFlow(FeedState())
    private var readAt = 0L
    private var reading: Job? = null
    private var talking: Job? = null
    private var counting: Job? = null

    /** « J'aime » en route : un second appui l'annulerait chez AniList. */
    private val liking = mutableSetOf<Pair<Int, Likeable>>()
    private val following = mutableSetOf<Int>()
    val state = shown.asStateFlow()

    fun open(global: Boolean, force: Boolean = false) {
        val now = shown.value
        val same = now.global == global
        if (same && !force && (now.loading || (now.items != null && clock() - readAt < FRESH_MS))) return
        load(FeedState(global, now.items.takeIf { same }, now.before.takeIf { same }, loading = true, talk = now.talk, likers = now.likers), null)
    }

    fun more() {
        val now = shown.value
        if (now.loading || now.before == null) return
        load(now.copy(loading = true, failed = false), now.before)
    }

    /** Compte changé : son fil n'est plus à montrer. */
    fun clear() {
        reading?.cancel()
        talking?.cancel()
        counting?.cancel()
        shown.value = FeedState()
    }

    fun like(item: FeedItem) = like(item.id, item.likeable, item.like) { like -> onItem(item) { it.copy(like = like) } }

    fun like(reply: Reply) = like(reply.id, replyLikeable(), reply.like) { like -> onTalk { talk -> talk.copy(replies = talk.replies?.map { if (it.id == reply.id) it.copy(like = like) else it }) } }

    /** Se voit tout de suite, puis suit ce qu'AniList a gardé ; un échec le défait. */
    private fun like(id: Int, kind: Likeable, before: Like, show: (Like) -> Unit) {
        if (!liking.add(id to kind)) return
        show(before.toggled())
        scope.launch {
            show(source.like(id, kind) ?: before)
            liking -= id to kind
        }
    }

    fun openLikers(item: FeedItem) = openLikers(Likers(item.id, item.likeable, item.like.count))

    fun openLikers(reply: Reply) = openLikers(Likers(reply.id, replyLikeable(), reply.like.count))

    private fun openLikers(likers: Likers) {
        shown.update { it.copy(likers = likers) }
        readLikers(1)
    }

    fun closeLikers() {
        counting?.cancel()
        shown.update { it.copy(likers = null) }
    }

    fun moreLikers() {
        val likers = shown.value.likers ?: return
        if (!likers.loading) readLikers(likers.next ?: 1)
    }

    private fun readLikers(page: Int) {
        val asked = shown.value.likers ?: return
        // Fermer la liste, ou en ouvrir une autre, arrête cette lecture
        counting?.cancel()
        shown.update { it.copy(likers = asked.copy(loading = true, failed = false)) }
        counting = scope.launch {
            val found = source.likers(asked.id, asked.kind, page)
            shown.update { now ->
                now.copy(likers = now.likers?.let {
                    if (found == null) it.copy(loading = false, failed = true)
                    else it.copy(members = (it.members.orEmpty() + found.items).distinctBy(PersonLink::id), next = (page + 1).takeIf { found.more }, loading = false)
                })
            }
        }
    }

    fun openTalk(item: FeedItem) {
        shown.update { it.copy(talk = Talk(item)) }
        readReplies(item.firstPage)
    }

    fun closeTalk() {
        talking?.cancel()
        shown.update { it.copy(talk = null) }
    }

    fun moreReplies() {
        val talk = shown.value.talk ?: return
        if (!talk.loading) readReplies(talk.next ?: talk.item.firstPage)
    }

    private fun readReplies(page: Int) {
        val item = shown.value.talk?.item ?: return
        talking?.cancel()
        onTalk { it.copy(loading = true, failed = false) }
        talking = scope.launch {
            // Une notification ne donne parfois que le numéro
            val whole = if (item.known) item else source.talk(item)?.also { read -> onTalk(item) { it.copy(item = read) } }
            val found = whole?.let { source.replies(it, page) }
            onTalk(item) {
                if (found == null) it.copy(loading = false, failed = true)
                else it.copy(replies = ((if (page == item.firstPage) emptyList() else it.replies.orEmpty()) + found.items).distinctBy(Reply::id), next = (page + 1).takeIf { found.more }, loading = false)
            }
        }
    }

    /** Suivre le sujet ouvert, ou plus. Se voit tout de suite ; un échec le défait. */
    fun follow() {
        val item = shown.value.talk?.item ?: return
        val before = item.followed ?: return
        if (!following.add(item.id)) return
        onItem(item) { it.copy(followed = !before) }
        scope.launch {
            val after = source.follow(item, !before) ?: before
            onItem(item) { it.copy(followed = after) }
            following -= item.id
        }
    }

    fun draft(text: String) = onTalk { it.copy(draft = text, notSent = false) }

    fun send() {
        val talk = shown.value.talk ?: return
        val text = talk.draft.trim()
        if (text.isEmpty() || talk.sending) return
        onTalk { it.copy(sending = true, notSent = false) }
        scope.launch {
            val sent = source.reply(talk.item, text)
            if (sent != null) onItem(talk.item) { it.copy(replies = it.replies + 1) }
            onTalk(talk.item) {
                if (sent == null) it.copy(sending = false, notSent = true)
                else it.copy(sending = false, draft = "", replies = (it.replies.orEmpty() + sent).distinctBy(Reply::id))
            }
            // Une réponse perdue en route peut avoir été publiée : la liste le dira
            if (sent == null && shown.value.talk?.item?.same(talk.item) == true) readReplies(talk.item.firstPage)
        }
    }

    fun delete(reply: Reply) {
        val item = shown.value.talk?.item ?: return
        scope.launch {
            if (!source.delete(item, reply.id)) return@launch onTalk(item) { it.copy(failed = true) }
            onItem(item) { it.copy(replies = (it.replies - 1).coerceAtLeast(0)) }
            onTalk(item) { talk -> talk.copy(replies = talk.replies?.filterNot { it.id == reply.id }) }
        }
    }

    /** Dans le fil et dans les commentaires ouverts. */
    private fun onItem(item: FeedItem, change: (FeedItem) -> FeedItem) = shown.update { now ->
        now.copy(items = now.items?.map { if (it.same(item)) change(it) else it }, talk = now.talk?.let { if (it.item.same(item)) it.copy(item = change(it.item)) else it })
    }

    /** `item` : seulement si ce sont encore les commentaires de cette activité. */
    private fun onTalk(item: FeedItem? = null, change: (Talk) -> Talk) = shown.update { now ->
        now.copy(talk = now.talk?.let { if (item == null || it.item.same(item)) change(it) else it })
    }

    private fun replyLikeable() = if (shown.value.talk?.item?.forum == true) Likeable.THREAD_COMMENT else Likeable.ACTIVITY_REPLY

    private fun load(start: FeedState, before: Long?) {
        reading?.cancel()
        shown.value = start
        reading = scope.launch {
            val page = source.read(start.global, before)
            if (page != null && before == null) readAt = clock()
            shown.update {
                when {
                    page == null -> it.copy(loading = false, failed = true)
                    before == null -> it.copy(items = page.items, before = page.before, loading = false)
                    // Rien de plus ancien : ne pas redemander sans fin
                    else -> it.copy(items = (it.items.orEmpty() + page.items).distinctBy(FeedItem::id), before = page.before?.takeIf { next -> next < before }, loading = false)
                }
            }
        }
    }
}

/** Le commentaire de la notification d'abord. */
private val FeedItem.firstPage get() = if (comment != null) 0 else 1
private val FeedItem.likeable get() = if (forum) Likeable.THREAD else Likeable.ACTIVITY

/** Un sujet et une activité peuvent porter le même numéro. */
private fun FeedItem.same(other: FeedItem) = id == other.id && forum == other.forum
