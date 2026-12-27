package app.synckai.android.service

import app.synckai.android.data.parseMalSources
import app.synckai.android.data.Reading
import app.synckai.android.core.list.ListedAnime
import androidx.datastore.core.DataStore
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.Upcoming
import app.synckai.android.core.list.announced
import app.synckai.android.core.list.sequelSources
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.MalList
import app.synckai.android.data.SEQUELS_PER_PAGE
import app.synckai.android.data.parseListMedia
import app.synckai.android.data.parseSaved
import app.synckai.android.data.parseSequels
import app.synckai.android.data.parseViewer
import app.synckai.android.data.parseWholeList
import app.synckai.android.data.toMalForm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Comme l'extension : la liste entière n'est relue qu'une fois par jour. */
private const val FRESH_MS = 24 * 3_600_000L

/** `hidden` : suites masquées par la personne. `seen` : suites déjà rencontrées, jamais annoncées deux fois. `session` : la connexion à laquelle tout cela appartient. */
@Serializable
data class AnnouncedCache(val session: Long = 0, val at: Long = 0, val items: List<Announced> = emptyList(), val hidden: Set<Int> = emptySet(), val seen: Set<Int> = emptySet()) {
    /** Le cache après une lecture, et les suites nouvelles. À la première lecture d'une connexion, rien n'est nouveau. */
    fun readAgain(session: Long, now: Long, items: List<Announced>): Pair<AnnouncedCache, List<Upcoming>> {
        val known = seen + this.items.map { it.anime.id }
        val sequels = items.filter { it.status == null }.map { it.anime }
        val new = if (at == 0L || session != this.session) emptyList() else sequels.filter { it.id !in known }
        return AnnouncedCache(session, now, items, hidden, known + sequels.map { it.id }) to new
    }
}

/** `items` : `null` tant que rien n'a été lu. `busy` : ajouts en route ; `notAdded` : ajouts en échec ; `mal` : la liste vient de MyAnimeList. */
data class AnnouncedState(val items: List<Announced>? = null, val loading: Boolean = false, val failed: Boolean = false, val busy: Set<Int> = emptySet(), val notAdded: Set<Int> = emptySet(), val mal: Boolean = false) {
    val sequels get() = items.orEmpty().filter { it.status == null }

    /** Sans numéro MyAnimeList, la suite n'a pas de place dans cette liste. */
    fun canAdd(item: Announced) = !mal || item.anime.malId != null
}

/** La liste à lire. `key` : la connexion, négative pour MyAnimeList, dont l'échéance change à chaque renouvellement. */
private data class ListSource(val session: Account, val mal: Boolean) {
    val key get() = if (mal) -session.since else session.expiresAt
}

/** AniList d'abord. `null` : rien de connecté, ou comptes pas encore lus. */
private fun listSource(aniList: Account?, mal: Account?): ListSource? = when {
    aniList == null || mal == null -> null
    aniList.connected -> ListSource(aniList, false)
    mal.connected -> ListSource(mal, true)
    else -> null
}

/** « Annoncées » : séries à venir de la liste et suites qui n'y sont pas encore. Avec MyAnimeList seul, sa liste ; les suites viennent toujours de la base publique d'AniList. */
class AnnouncedReader(
    private val scope: CoroutineScope,
    private val store: DataStore<AnnouncedCache>,
    private val account: AniListAccount,
    private val list: AniListList,
    private val mal: MalList,
    private val journal: Journal,
    private val onNew: (List<Upcoming>) -> Unit,
) {
    private val shown = MutableStateFlow(AnnouncedState())

    val state = combine(store.data, account.account, mal.account.account, shown) { cache, aniList, malAccount, now ->
        val source = listSource(aniList, malAccount)
        now.copy(mal = source?.mal == true, items = cache.items.filterNot { it.status == null && it.anime.id in cache.hidden }.takeIf { cache.at > 0 && cache.session == source?.key })
    }.stateIn(scope, SharingStarted.Eagerly, AnnouncedState())

    init {
        // Déconnexion : rien de la liste ne reste sur le téléphone
        scope.launch { account.account.collect { if (it != null && !it.connected && !it.expired) forget { it.session > 0 } } }
        scope.launch { mal.account.account.collect { if (it != null && !it.connected && !it.expired) forget { it.session < 0 } } }
    }

    private suspend fun forget(owned: (AnnouncedCache) -> Boolean) {
        store.updateData { if (owned(it)) AnnouncedCache() else it }
    }

    private fun source() = listSource(account.account.value, mal.account.account.value)

    /** `null` : rien à lire. */
    fun refresh(force: Boolean = false): Job? {
        val source = source() ?: return null
        if (shown.value.loading) return null
        shown.update { it.copy(loading = true) }
        return scope.launch {
            val cache = store.data.first()
            val fresh = !force && cache.session == source.key && System.currentTimeMillis() - cache.at in 0 until FRESH_MS
            if (!fresh) {
                shown.update { it.copy(failed = false) }
                val items = if (source.mal) readMal(source.session) else read(source.session)
                var new = emptyList<Upcoming>()
                if (items != null && source()?.key == source.key) store.updateData { old ->
                    old.readAgain(source.key, System.currentTimeMillis(), items).also { new = it.second }.first
                }
                if (new.isNotEmpty()) onNew(new)
                shown.update { it.copy(failed = items == null) }
                journal.log("liste", "Annoncées : ${items?.size ?: "échec"}, nouvelles : ${new.size}")
            }
            shown.update { it.copy(loading = false) }
        }
    }

    fun hide(item: Announced) {
        scope.launch { store.updateData { it.copy(hidden = it.hidden + item.anime.id) } }
    }

    /** « + À regarder ». Une série déjà dans la liste n'est jamais modifiée. */
    fun add(item: Announced) {
        val id = item.anime.id
        if (source() == null || id in shown.value.busy) return
        shown.update { it.copy(busy = it.busy + id, notAdded = it.notAdded - id) }
        scope.launch {
            val status = plan(id)
            if (status != null) store.updateData { cache -> cache.copy(items = cache.items.map { if (it.anime.id == id) it.copy(status = status) else it }) }
            shown.update { it.copy(busy = it.busy - id, notAdded = if (status == null) it.notAdded + id else it.notAdded) }
        }
    }

    /** « + À regarder », d'ici ou de « Pour toi » : statut de l'entrée une fois l'ajout fait, `null` en cas d'échec. */
    suspend fun plan(id: Int): ListStatus? {
        val source = source() ?: return null
        if (source.mal) return planOnMal(source.session, id).also { journal.log("liste", "À regarder · fiche $id, MyAnimeList : ${it ?: "échec"}") }
        val session = source.session
        val token = account.open(session)
        val status = if (token == null) null.also { reject(session) } else list.writing.withLock { plan(session, token, id) }
        journal.log("liste", "À regarder · fiche $id : ${status ?: "échec"}")
        // Ajoutée aussi sur MyAnimeList, si elle n'y est pas
        if (status == ListStatus.PLANNING && !mal.edit(id) { if (it.mediaListEntry == null) ListUpdate.Write(0, ListStatus.PLANNING).toMalForm() else null }) {
            journal.log("liste", "À regarder · fiche $id : MyAnimeList n'est pas à jour")
        }
        return status
    }

    private suspend fun planOnMal(session: Account, id: Int): ListStatus? = mal.writing.withLock {
        val media = (mal.read(session, id) as? Reading.Found)?.media ?: return null
        media.mediaListEntry?.status ?: ListStatus.PLANNING.takeIf { mal.save(session, id, ListUpdate.Write(0, it).toMalForm()) }
    }

    private suspend fun plan(session: Account, token: String, id: Int): ListStatus? {
        val media = list.read(token, id).dataOr(session)?.let(::parseListMedia) ?: return null
        media.mediaListEntry?.let { return it.status }
        return list.save(token, id, ListUpdate.Write(0, ListStatus.PLANNING)).dataOr(session)?.let(::parseSaved)?.status
    }

    /** Une lecture incomplète est un échec : une suite manquante passerait pour une suite retirée. */
    private suspend fun read(session: Account): List<Announced>? {
        val token = account.open(session) ?: return null.also { reject(session) }
        val viewer = list.viewer(token).dataOr(session)?.let(::parseViewer) ?: return null
        val listed = list.whole(token, viewer.id).dataOr(session)?.let(::parseWholeList) ?: return null
        val sequels = mutableListOf<Upcoming>()
        for (ids in listed.sequelSources().chunked(SEQUELS_PER_PAGE)) sequels += list.sequels(ids).dataOr(session)?.let(::parseSequels) ?: return null
        return announced(listed, sequels)
    }

    /** Comme `read` : MyAnimeList ne dit que ce qu'il y a dans la liste, AniList donne les fiches sans le compte. */
    private suspend fun readMal(session: Account): List<Announced>? {
        val statuses = mal.all(session)?.mapNotNull { entry -> entry.malId?.let { it to entry.entry.status } }?.toMap() ?: return null
        val sources = statuses.map { (id, status) -> ListedAnime(id, status, null) }.sequelSources()
        val planned = statuses.filterValues { it == ListStatus.PLANNING }.keys
        val listed = mutableListOf<ListedAnime>()
        val sequels = mutableListOf<Upcoming>()
        for (ids in sources.chunked(SEQUELS_PER_PAGE) + planned.chunked(SEQUELS_PER_PAGE)) {
            val data = (list.sequelsByMal(ids) as? ApiReply.Data)?.data ?: return null
            listed += parseMalSources(data, statuses) ?: return null
            if (ids.first() !in planned) sequels += parseSequels(data) ?: return null
        }
        // Une suite en pause ou abandonnée est dans la liste sans avoir été demandée
        return announced(listed, sequels.filter { it.malId == null || it.malId !in statuses })
    }

    private suspend fun ApiReply.dataOr(session: Account): JsonObject? {
        if (this == ApiReply.InvalidToken) reject(session)
        return (this as? ApiReply.Data)?.data
    }

    private suspend fun reject(session: Account) {
        journal.log("compte", "AniList ne reconnaît plus la connexion")
        account.reject(session)
    }
}
