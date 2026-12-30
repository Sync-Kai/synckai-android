package app.synckai.android.service

import app.synckai.android.core.list.Friend
import app.synckai.android.core.list.Topic
import app.synckai.android.core.list.inOrder
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.TopicPage
import app.synckai.android.data.parseFriends
import app.synckai.android.data.parseTopics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val FRESH_MS = 10 * 60_000L
private const val MAX_RECENT = 10

/** shortcut: 150 sujets par anime, à relever si une très longue série cache la discussion de l'épisode vu. */
private const val MAX_PAGES = 3

/** Autour d'un anime : `friends` et `topics`, `null` tant qu'ils ne sont pas lus. `next` : page de sujets suivante, `null` à la fin. */
data class Around(val friends: List<Friend>? = null, val topics: List<Topic>? = null, val next: Int? = null, val readAt: Long = 0) {
    fun without(hidden: Set<Int>) = copy(friends = friends?.filter { it.member.id !in hidden })
}

/** `null` : échec, ou pas de compte pour les amis. */
interface AroundSource {
    suspend fun friends(anime: Int): List<Friend>?
    suspend fun topics(anime: Int, page: Int): TopicPage?
}

class AniListAround(private val account: AniListAccount, private val api: AniListList, private val me: suspend () -> Int?) : AroundSource {
    override suspend fun friends(anime: Int): List<Friend>? = account.readSigned { api.friends(it, anime) }?.let { parseFriends(it, me()) }
    override suspend fun topics(anime: Int, page: Int): TopicPage? = account.readPublic { api.topics(it, anime, page) }?.let(::parseTopics)
}

/** Les amis et les discussions des dernières fiches ouvertes, jamais gardés sur le téléphone. Un échec laisse la fiche sans eux, jusqu'à sa prochaine ouverture. */
class AroundReader(private val scope: CoroutineScope, private val source: AroundSource, private val clock: () -> Long = System::currentTimeMillis) {
    private val shown = MutableStateFlow(emptyMap<Int, Around>())
    private var reading: Job? = null
    private var seeking: Job? = null
    val state = shown.asStateFlow()

    fun open(anime: Int) {
        val known = shown.value[anime]
        if (known != null && known.friends != null && known.topics != null && clock() - known.readAt in 0 until FRESH_MS) return
        reading?.cancel()
        seeking?.cancel()
        reading = scope.launch {
            // Ensemble : l'un n'attend pas l'autre
            launch { source.friends(anime)?.let { friends -> change(anime) { it.copy(friends = friends.inOrder()) } } }
            launch { source.topics(anime, 1)?.let { page -> change(anime) { it.copy(topics = page.items, next = 2.takeIf { page.more }) } } }
        }
    }

    /** Cherche plus loin la discussion du dernier épisode vu, absente des premiers sujets. */
    fun seek(anime: Int, seen: Int) {
        if (seen < 1 || seeking?.isActive == true) return
        seeking = scope.launch {
            while (true) {
                val known = shown.value[anime] ?: break
                val next = known.next?.takeIf { it <= MAX_PAGES } ?: break
                if (known.topics.orEmpty().any { topic -> topic.episodes?.let { it.first <= seen } == true }) break
                val page = source.topics(anime, next) ?: break
                change(anime) { it.copy(topics = (it.topics.orEmpty() + page.items).distinctBy(Topic::id), next = (next + 1).takeIf { page.more }) }
            }
        }
    }

    /** Autre compte : ce sont les amis du précédent. */
    fun clear() {
        reading?.cancel()
        seeking?.cancel()
        shown.value = emptyMap()
    }

    private fun change(anime: Int, change: (Around) -> Around) = shown.update { all ->
        (all - anime + (anime to change(all[anime] ?: Around()).copy(readAt = clock()))).entries.toList().takeLast(MAX_RECENT).associate { it.toPair() }
    }
}
