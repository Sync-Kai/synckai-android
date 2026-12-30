package app.synckai.android.service

import app.synckai.android.core.list.reachesLower
import app.synckai.android.core.list.loved
import app.synckai.android.data.parseFriendScores
import app.synckai.android.core.list.Friend
import app.synckai.android.data.parsePlanned
import androidx.datastore.core.DataStore
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.Candidate
import app.synckai.android.core.list.RecoFilter
import app.synckai.android.core.list.RecoItem
import app.synckai.android.core.list.bestOfSeason
import app.synckai.android.core.list.draw
import app.synckai.android.core.list.genres
import app.synckai.android.core.list.liked
import app.synckai.android.core.list.recommend
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.parseRatedList
import app.synckai.android.data.parseRecaps
import app.synckai.android.data.parseRecommendations
import app.synckai.android.data.parseSeason
import app.synckai.android.data.parseViewer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import java.time.LocalDate
import kotlin.random.Random

private const val FRESH_MS = 24 * 3_600_000L

/** « Ma liste » change plus souvent. */
private const val OWN_FRESH_MS = 15 * 60_000L
private const val UNDO_MS = 5_000L
private const val MAX_DISMISSED = 500
private const val MAX_PREVIOUS = 8

/** Une page d'AniList. */
private const val MAX_PARENTS = 50

private const val MAX_SCORES = 4

/** `cold` : tirées de la saison, faute de séries notées. `dismissed` : « Pas intéressé ». `session` : la connexion à laquelle tout cela appartient. */
@Serializable
data class RecoCache(val session: Long = 0, val at: Long = 0, val items: List<RecoItem> = emptyList(), val cold: Boolean = false, val dismissed: Set<Int> = emptySet())

/** `current` : `null` quand il n'y a plus rien à tirer ; `more` : il reste des fiches hors du filtre. `added` : statut dans la liste après « + À regarder ». `dismissed` : « Annuler » est encore possible. */
data class RecoState(
    val source: RecoSource = RecoSource.NEW,
    val loading: Boolean = true,
    val failed: Boolean = false,
    val current: RecoItem? = null,
    val cold: Boolean = false,
    val filter: RecoFilter = RecoFilter(),
    val genres: List<String> = emptyList(),
    val more: Boolean = false,
    val previous: List<RecoItem> = emptyList(),
    val busy: Boolean = false,
    val added: ListStatus? = null,
    val notAdded: Boolean = false,
    val dismissed: Boolean = false,
    /** « Mes amis » : qui a aimé `current`, la meilleure note d'abord. */
    val friends: List<Friend> = emptyList(),
) {
    /** Tirée de « À regarder » plutôt que des suggestions. */
    val own get() = source != RecoSource.NEW
}

/** « Nouveautés », « Ma liste », ou ce que des membres suivis ont aimé dans « Ma liste ». */
enum class RecoSource { NEW, OWN, FRIENDS }

/** « Pour toi » : un lot calculé une fois par jour, puis tiré sur le téléphone. `plan` : ajoute une fiche à « À regarder ». */
class RecoReader(
    private val scope: CoroutineScope,
    private val store: DataStore<RecoCache>,
    private val account: AniListAccount,
    private val list: AniListList,
    private val journal: Journal,
    /** Membres masqués. */
    private val hidden: () -> Set<Int>,
    private val plan: suspend (Int) -> ListStatus?,
) {
    private val shown = MutableStateFlow(RecoState())
    private var batch = RecoCache()

    /** « À regarder », gardé en mémoire seulement. */
    private var planned = RecoCache()

    /** Ce que des amis ont aimé, tiré de `planned`, et leurs notes par anime. */
    private var liked = RecoCache()
    private var fans = emptyMap<Int, List<Friend>>()
    private val drawn = mutableSetOf<Int>()
    private var reading: Job? = null
    private var undo: Job? = null

    val state = shown.asStateFlow()
    /** « Pas intéressé ». */
    val dismissed = store.data.map { it.dismissed }

    init {
        scope.launch {
            account.account.collect { session ->
                if (session == null || session.connected) return@collect
                reading?.cancel()
                undo?.cancel()
                batch = RecoCache()
                planned = RecoCache()
                liked = RecoCache()
                fans = emptyMap()
                shown.value = RecoState()
                // Déconnexion : rien de la liste ne reste sur le téléphone
                if (!session.expired) store.updateData { RecoCache() }
            }
        }
    }

    private fun RecoCache.fresh(session: Account, during: Long = FRESH_MS) = this.session == session.expiresAt && System.currentTimeMillis() - at in 0 until during

    fun choose(source: RecoSource) {
        if (shown.value.source == source) return
        reading?.cancel()
        undo?.cancel()
        shown.value = RecoState(source)
        val session = account.account.value ?: return
        if (batchOf(source).fresh(session, if (source == RecoSource.NEW) FRESH_MS else OWN_FRESH_MS)) start(batchOf(source)) else open()
    }

    private fun batchOf(source: RecoSource) = when (source) {
        RecoSource.NEW -> batch
        RecoSource.OWN -> planned
        RecoSource.FRIENDS -> liked
    }

    /** À l'ouverture de l'écran, ou « Réessayer » : la fiche affichée reste tant que le lot est du jour. */
    fun open() {
        val session = account.account.value?.takeIf { it.connected } ?: return
        if (reading?.isActive == true) return
        if (shown.value.own) return openOwn(session)
        if (batch.fresh(session)) return
        undo?.cancel()
        shown.value = RecoState(filter = shown.value.filter)
        reading = scope.launch {
            val stored = store.data.first()
            val read = if (stored.fresh(session)) stored else read(session, stored.dismissed)
            if (account.account.value != session) return@launch
            if (read == null) {
                shown.update { it.copy(loading = false, failed = true) }
                return@launch
            }
            if (read !== stored) store.updateData { read.copy(dismissed = it.dismissed) }
            batch = read
            drawn.clear()
            start(read)
        }
    }

    private fun openOwn(session: Account) {
        val source = shown.value.source
        if (batchOf(source).fresh(session, OWN_FRESH_MS)) return
        shown.value = RecoState(source, filter = shown.value.filter)
        reading = scope.launch {
            val token = account.open(session)
            if (token == null) reject(session)
            val items = if (planned.fresh(session, OWN_FRESH_MS)) planned.items else token?.let { list.viewer(it).dataOr(session) }?.let(::parseViewer)?.let { list.planned(token, it.id).dataOr(session) }?.let(::parsePlanned)
            if (account.account.value != session) return@launch
            if (items == null) return@launch shown.update { it.copy(loading = false, failed = true) }
            if (!planned.fresh(session, OWN_FRESH_MS)) planned = RecoCache(session.expiresAt, System.currentTimeMillis(), items)
            if (source == RecoSource.FRIENDS) {
                val scores = token?.let { scores(session, it, items.map { item -> item.card.id }) }
                if (account.account.value != session) return@launch
                if (scores == null) return@launch shown.update { it.copy(loading = false, failed = true) }
                fans = scores
                liked = planned.copy(items = items.filter { it.card.id in scores })
            }
            start(batchOf(source))
        }
    }

    /** Les notes de 8 ou plus. shortcut: 200 notes au plus, à relever si quelqu'un suit des centaines de membres. */
    private suspend fun scores(session: Account, token: String, animes: List<Int>): Map<Int, List<Friend>>? {
        val found = mutableListOf<Pair<Int, Friend>>()
        if (animes.isNotEmpty()) for (page in 1..MAX_SCORES) {
            val read = list.friendScores(token, animes, page).dataOr(session)?.let(::parseFriendScores) ?: return null
            found += read.scores
            if (!read.more || read.scores.reachesLower()) break
        }
        return found.loved(hidden())
    }

    private fun start(from: RecoCache) {
        val genres = from.items.genres()
        shown.update { now -> RecoState(now.source, cold = from.cold, genres = genres, filter = now.filter.let { if (it.genre in genres) it else it.copy(genre = null) }) }
        draw()
    }

    private fun draw() {
        undo?.cancel()
        val own = shown.value.own
        val items = batchOf(shown.value.source).items
        // Sa liste : une fois tout tiré, on recommence, sans remontrer la même fiche
        if (own && items.none { it.card.id !in drawn && shown.value.filter.accepts(it.card) }) {
            drawn -= items.mapTo(HashSet()) { it.card.id }
            if (items.count { shown.value.filter.accepts(it.card) } > 1) shown.value.current?.let { drawn += it.card.id }
        }
        val left = items.filter { it.card.id !in drawn }
        val next = left.filter { shown.value.filter.accepts(it.card) }.draw(Random.nextDouble())
        next?.let { drawn += it.card.id }
        shown.update {
            val replaced = it.current.takeUnless { _ -> it.dismissed }
            it.copy(loading = false, current = next, previous = (listOfNotNull(replaced) + it.previous).take(MAX_PREVIOUS), more = left.isNotEmpty(), added = null, notAdded = false, dismissed = false, friends = if (it.source == RecoSource.FRIENDS) fans[next?.card?.id].orEmpty() else emptyList())
        }
    }

    fun another() {
        if (shown.value.current != null && !shown.value.busy) draw()
    }

    fun filter(filter: RecoFilter) {
        shown.update { it.copy(filter = filter) }
        val now = shown.value
        if (!now.loading && !now.busy && (now.current == null || !filter.accepts(now.current.card))) draw()
    }

    fun add() {
        val id = shown.value.current?.card?.id ?: return
        if (shown.value.busy || shown.value.added != null || shown.value.dismissed) return
        shown.update { it.copy(busy = true, notAdded = false) }
        scope.launch {
            val status = plan(id)
            if (status != null) {
                planned = RecoCache()
                liked = RecoCache()
            }
            if (status != null) store.updateData { cache -> cache.copy(items = cache.items.filterNot { it.card.id == id }) }
            shown.update { if (it.current?.card?.id == id) it.copy(busy = false, added = status, notAdded = status == null) else it.copy(busy = false) }
        }
    }

    /** « Pas intéressé » : une autre fiche est tirée après quelques secondes, le temps d'annuler. */
    fun dismiss() {
        val id = shown.value.current?.card?.id ?: return
        if (shown.value.busy) return
        shown.update { it.copy(dismissed = true) }
        undo?.cancel()
        undo = scope.launch {
            store.updateData { it.copy(dismissed = (it.dismissed + id).toList().takeLast(MAX_DISMISSED).toSet()) }
            delay(UNDO_MS)
            // Hors de cette tâche, que le tirage annule
            scope.launch { if (shown.value.dismissed && shown.value.current?.card?.id == id) draw() }
        }
    }

    fun undo() {
        val id = shown.value.current?.card?.id ?: return
        undo?.cancel()
        shown.update { it.copy(dismissed = false) }
        scope.launch { store.updateData { it.copy(dismissed = it.dismissed - id) } }
    }

    /** « Revoir les ignorées ». Le lot est recalculé : il ne les contenait plus. */
    fun restore(reopen: Boolean) {
        batch = RecoCache()
        scope.launch {
            store.updateData { RecoCache() }
            if (reopen) open()
        }
    }

    private suspend fun read(session: Account, dismissed: Set<Int>): RecoCache? {
        val token = account.open(session)
        if (token == null) {
            reject(session)
            return null
        }
        val viewer = list.viewer(token).dataOr(session)?.let(::parseViewer) ?: return null
        val entries = list.rated(token, viewer.id).dataOr(session)?.let { parseRatedList(it, viewer.mediaListOptions.scoreFormat) } ?: return null
        val liked = entries.liked()
        val page = if (liked.isEmpty()) null else list.recommendations(liked.map { it.id }).dataOr(session)?.let { parseRecommendations(it, liked) } ?: return null
        // Aucune série aimée, ou seulement des séries pour adultes : la saison, plutôt qu'un lot vide
        val cold = page == null || page.seeds.isEmpty()
        val candidates: List<Candidate>
        val found = if (cold) {
            val today = LocalDate.now()
            candidates = list.bestOfSeason(AnimeSeason.entries[(today.monthValue - 1) / 3], today.year).dataOr(session)?.let(::parseSeason) ?: return null
            candidates.bestOfSeason(entries, dismissed)
        } else {
            candidates = page.found.values.flatten()
            recommend(page.seeds, page.found, entries, dismissed)
        }
        val recaps = recaps(found, candidates)
        val items = found.filterNot { it.card.id in recaps }
        journal.log("liste", "Pour toi : ${items.size} fiche(s), ${page?.seeds?.size ?: 0} série(s) aimée(s)")
        return RecoCache(session.expiresAt, System.currentTimeMillis(), items, cold, dismissed)
    }

    /** Remontages parmi les fiches retenues, comme un arc de ONE PIECE : la série est déjà connue. En cas d'échec, ils restent proposés. */
    private suspend fun recaps(found: List<RecoItem>, candidates: List<Candidate>): Set<Int> {
        val kept = found.mapTo(HashSet()) { it.card.id }
        val parents = candidates.filter { it.card.id in kept }.flatMap { it.parents }.distinct().take(MAX_PARENTS)
        if (parents.isEmpty()) return emptySet()
        return (list.relations(parents) as? ApiReply.Data)?.data?.let(::parseRecaps).orEmpty()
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
