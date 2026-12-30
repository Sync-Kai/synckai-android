package app.synckai.android.service

import app.synckai.android.core.list.Bond
import app.synckai.android.core.list.Circle
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.LikerPage
import app.synckai.android.core.list.PersonLink
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.parseBond
import app.synckai.android.data.parseChat
import app.synckai.android.data.parseCircle
import app.synckai.android.data.parseFollowed
import app.synckai.android.data.parseMembers
import app.synckai.android.data.parseSentMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** `null` : échec, ou pas de compte AniList. Rien ici n'écrit sans un appui de la personne. */
interface MemberSource {
    suspend fun bond(member: Int): Bond?

    /** Inverse l'abonnement ; rend ce qu'AniList a gardé. */
    suspend fun toggle(member: Int): Bond?
    suspend fun chat(member: Int): List<FeedItem>?
    suspend fun send(member: Int, text: String, private: Boolean): FeedItem?
    suspend fun members(kind: Members, text: String, page: Int): LikerPage?
    suspend fun circle(): Circle?
}

class AniListMembers(private val account: AniListAccount, private val api: AniListList, private val me: suspend () -> Int?) : MemberSource {
    override suspend fun bond(member: Int): Bond? = account.readSigned { api.bond(it, member) }?.let(::parseBond)
    override suspend fun toggle(member: Int): Bond? = account.readSigned { api.toggleFollow(it, member) }?.let(::parseBond)
    override suspend fun chat(member: Int): List<FeedItem>? = me()?.let { me -> account.readSigned { api.chat(it, me, member) }?.let { parseChat(it, me, member) } }
    override suspend fun send(member: Int, text: String, private: Boolean): FeedItem? = me()?.let { me -> account.readSigned { api.sendMessage(it, member, text, private) }?.let { parseSentMessage(it, me) } }
    override suspend fun members(kind: Members, text: String, page: Int): LikerPage? {
        if (text.isNotEmpty()) return account.readPublic { api.members(it, text, page) }?.let(::parseMembers)
        val me = me() ?: return null
        return if (kind == Members.FOLLOWED) account.readSigned { api.followed(it, me, page) }?.let(::parseFollowed) else account.readSigned { api.followers(it, me, page) }?.let(::parseMembers)
    }
    override suspend fun circle(): Circle? = me()?.let { me -> account.readSigned { api.circle(it, me) }?.let(::parseCircle) }
}

/** `bond` : `null` tant qu'il n'est pas lu. `busy` : un appui est en route. `chat` : ouvert par la personne. `unsent` : un message n'est pas confirmé. */
data class MemberState(val id: Int, val bond: Bond? = null, val busy: Boolean = false, val failed: Boolean = false, val chat: Chat? = null, val unsent: Boolean = false)

/** `items` : `null` pendant la première lecture. `draft` : gardé si l'envoi échoue. `private` : lu par eux deux seulement, comme départ. */
data class Chat(val items: List<FeedItem>? = null, val loading: Boolean = false, val failed: Boolean = false, val draft: String = "", val private: Boolean = true, val sending: Boolean = false, val notSent: Boolean = false)

/** Suivre un membre et lui écrire. En mémoire seulement. `onFollow` : la liste des personnes suivies a changé. */
class MemberReader(private val scope: CoroutineScope, private val source: MemberSource, private val onFollow: () -> Unit = {}) {
    private val shown = MutableStateFlow<MemberState?>(null)
    private var reading: Job? = null

    /** Par membre, page fermée comprise : un brouillon ou un échec ne se perd pas avec Retour. */
    private val chats = mutableMapOf<Int, Chat>()
    val state = shown.asStateFlow()

    /** Relu à chaque ouverture : il a pu changer sur le site. */
    fun open(id: Int) {
        reading?.cancel()
        if (shown.value?.id != id) shown.value = MemberState(id, unsent = chats[id]?.notSent == true)
        if (shown.value?.busy == true) return
        reading = scope.launch {
            val bond = source.bond(id)
            on(id) { it.copy(bond = bond ?: it.bond, failed = bond == null) }
        }
    }

    fun clear() {
        reading?.cancel()
        chats.clear()
        shown.value = null
    }

    fun follow(following: Boolean) {
        val now = shown.value ?: return
        if (now.busy) return
        reading?.cancel()
        on(now.id) { it.copy(busy = true, failed = false) }
        scope.launch {
            // AniList ne sait qu'inverser : l'état du moment d'abord, sinon l'appui ferait le contraire
            val before = source.bond(now.id)
            val after = if (before == null || before.following == following || before.requested) before else source.toggle(now.id)
            on(now.id) { it.copy(bond = after ?: before ?: it.bond, busy = false, failed = after == null) }
            if (after != null && after.following == following) onFollow()
        }
    }

    fun openChat() {
        val now = shown.value ?: return
        val kept = chats[now.id] ?: Chat()
        // « Public » ne vaut que pour le message en cours : sans brouillon, on repart en privé
        val chat = if (kept.draft.isBlank()) kept.copy(private = true) else kept
        chats[now.id] = chat
        on(now.id) { it.copy(chat = chat) }
        readChat()
    }

    fun closeChat() = shown.update { it?.copy(chat = null) }

    fun readChat() {
        val id = shown.value?.id ?: return
        onChat(id) { it.copy(loading = true, failed = false) }
        scope.launch {
            val found = source.chat(id)
            onChat(id) { if (found == null) it.copy(loading = false, failed = true) else it.copy(items = found, loading = false) }
        }
    }

    fun draft(text: String) = shown.value?.let { onChat(it.id) { chat -> chat.copy(draft = text, notSent = false) } } ?: Unit

    fun keepPrivate(on: Boolean) = shown.value?.let { onChat(it.id) { chat -> chat.copy(private = on) } } ?: Unit

    fun send() {
        val now = shown.value ?: return
        val chat = now.chat ?: return
        val text = chat.draft.trim()
        if (text.isEmpty() || chat.sending) return
        onChat(now.id) { it.copy(sending = true, notSent = false) }
        scope.launch {
            val sent = source.send(now.id, text, chat.private)
            onChat(now.id) { if (sent == null) it.copy(sending = false, notSent = true) else it.copy(sending = false, draft = "", items = (listOf(sent) + it.items.orEmpty()).distinctBy(FeedItem::id)) }
            // Un message perdu en route peut être arrivé : la liste le dira
            if (sent == null) readChat()
        }
    }

    private fun on(id: Int, change: (MemberState) -> MemberState) = shown.update { if (it?.id == id) change(it) else it }

    private fun onChat(id: Int, change: (Chat) -> Chat) {
        val chat = change(chats[id] ?: return)
        chats[id] = chat
        on(id) { now -> now.copy(chat = now.chat?.let { chat }, unsent = chat.notSent) }
    }
}

enum class Members { FOLLOWED, FOLLOWERS }

/** `text` : cherché parmi tous les membres ; vide, la liste `kind`. `items` : `null` pendant la première lecture ; `next` : page suivante. */
data class MembersState(val kind: Members = Members.FOLLOWED, val text: String = "", val items: List<PersonLink>? = null, val next: Int? = null, val loading: Boolean = false, val failed: Boolean = false)

private const val HOUR = 3_600_000L

/** Personnes suivies, abonnés et recherche d'un membre. En mémoire seulement. */
class MembersReader(private val scope: CoroutineScope, private val source: MemberSource, private val clock: () -> Long = System::currentTimeMillis) {
    private val around = MutableStateFlow<Circle?>(null)
    private var counting: Job? = null
    private var countedAt = 0L

    /** Pour la carte du profil. `null` tant qu'il n'est pas lu. */
    val circle = around.asStateFlow()
    private val shown = MutableStateFlow(MembersState())
    private var reading: Job? = null
    val state = shown.asStateFlow()

    /** Relu au plus une fois par heure, comme le profil. `force` : la personne le demande, ou suit quelqu'un de plus. */
    fun count(force: Boolean = false) {
        if (!force && (counting?.isActive == true || around.value != null && clock() - countedAt < HOUR)) return
        counting?.cancel()
        counting = scope.launch {
            val found = source.circle() ?: return@launch
            countedAt = clock()
            around.value = found
        }
    }

    /** Depuis le profil : la bonne liste, sans la relire si elle est déjà là. */
    fun show(kind: Members) {
        if (shown.value.kind != kind) choose(kind)
    }

    fun open() {
        if (shown.value.items == null && !shown.value.loading) read(1)
    }

    fun choose(kind: Members) {
        shown.value = MembersState(kind)
        read(1)
    }

    fun type(text: String) {
        val same = text.trim() == shown.value.text.trim()
        shown.update { it.copy(text = text) }
        if (same) return
        shown.update { it.copy(items = null, next = null) }
        read(1, TYPING_MS)
    }

    fun more() {
        val now = shown.value
        if (!now.loading) read(now.next ?: 1)
    }

    fun clear() {
        reading?.cancel()
        counting?.cancel()
        around.value = null
        shown.value = MembersState()
    }

    /** La page se ferme : elle rouvrira sur les listes, pas sur l'ancienne recherche. */
    fun close() {
        if (shown.value.text.isEmpty()) return
        reading?.cancel()
        shown.update { MembersState(it.kind) }
    }

    /** Une personne de plus ou de moins : la liste sera relue. Une recherche en cours ne dépend pas d'elle. */
    fun forget() {
        count(force = true)
        if (shown.value.text.isNotBlank()) return
        reading?.cancel()
        shown.update { MembersState(it.kind) }
    }

    private fun read(page: Int, wait: Long = 0) {
        reading?.cancel()
        shown.update { it.copy(loading = true, failed = false) }
        reading = scope.launch {
            if (wait > 0) delay(wait)
            val now = shown.value
            val found = source.members(now.kind, now.text.trim(), page)
            shown.update {
                if (found == null) it.copy(loading = false, failed = true)
                else it.copy(items = ((if (page == 1) emptyList() else it.items.orEmpty()) + found.items).distinctBy(PersonLink::id), next = (page + 1).takeIf { found.more }, loading = false)
            }
        }
    }
}
