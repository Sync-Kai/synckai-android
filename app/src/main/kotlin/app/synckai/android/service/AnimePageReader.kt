package app.synckai.android.service

import android.util.LruCache
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.KeptAnswers
import app.synckai.android.data.parseAnimePage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private const val MAX_RECENT = 10

/** Une fiche plus récente n'est pas relue en y revenant, sauf si la liste a changé depuis. */
private const val FRESH_MS = 5 * 60_000L

/** `page` : `null` pendant la première lecture. `adding`, `notAdded` : « + À regarder ». `kept` : gardée sur le téléphone, l'entrée a pu changer depuis : on ne la modifie pas avant relecture. */
data class AnimePageState(val id: Int, val page: AnimePage? = null, val failed: Boolean = false, val adding: Boolean = false, val notAdded: Boolean = false, val kept: Boolean = false)

/** Fiche d'un anime, avec l'entrée de MyAnimeList quand il est seul connecté. Celles des derniers jours s'affichent aussitôt, puis sont relues. `ask` : réponse d'AniList, `fill` : l'entrée de MyAnimeList, `null` quand AniList la donne, `wroteAt` : dernière modification de la liste. */
class AnimePageReader(
    private val scope: CoroutineScope,
    private val kept: KeptAnswers,
    private val journal: Journal,
    private val wroteAt: () -> Long,
    private val fill: () -> (suspend (AnimePage) -> AnimePage)?,
    private val ask: suspend (Int) -> JsonObject?,
) {
    private val shown = MutableStateFlow<AnimePageState?>(null)
    private var reading: Job? = null
    val state = shown.asStateFlow()

    /** Les dernières lues, pour que « retour » retrouve la fiche précédente là où on l'a quittée. */
    private val recent = LruCache<Int, Pair<AnimePage, Long>>(MAX_RECENT)

    fun recent(id: Int): AnimePage? = recent[id]?.first

    /** La fiche déjà affichée reste visible pendant sa relecture. */
    fun open(id: Int) {
        reading?.cancel()
        val known = recent[id]
        shown.update { if (it?.id == id) it.copy(failed = false) else AnimePageState(id, known?.first) }
        val now = System.currentTimeMillis()
        if (known != null && now - known.second in 0 until FRESH_MS && known.second > wroteAt()) return
        reading = scope.launch {
            if (known == null) readKept(id)?.let { page -> shown.update { if (it?.id == id && it.page == null) it.copy(page = page, kept = true) else it } }
            val page = read(id)
            if (page != null) recent.put(id, page to now)
            shown.update { if (it?.id == id) it.copy(page = page ?: it.page, failed = page == null && it.page == null, kept = page == null && it.kept) else it }
            journal.log("liste", "Fiche $id : ${if (page == null) "échec" else "lue"}")
        }
    }

    fun add(plan: suspend (Int) -> ListStatus?) {
        val open = shown.value ?: return
        if (open.adding) return
        shown.update { it?.copy(adding = true, notAdded = false) }
        scope.launch {
            val status = plan(open.id)
            shown.update { now ->
                if (now?.id != open.id) now else now.copy(page = if (status == null) now.page else now.page?.copy(listed = ListEntry(status)), adding = false, notAdded = status == null)
            }
        }
    }

    /** Autre compte : les fiches disent où en était le précédent. */
    fun clear() {
        reading?.cancel()
        recent.evictAll()
        shown.value = null
        scope.launch { kept.clear() }
    }

    private suspend fun read(id: Int): AnimePage? {
        val answer = ask(id) ?: return null
        val page = parseAnimePage(answer) ?: return null
        kept.write("page-$id", JsonObject.serializer(), answer)
        return fill()?.invoke(page) ?: page
    }

    /** Sans l'entrée de MyAnimeList, qui n'est pas gardée : on ne propose pas d'ajouter une série déjà là. */
    private suspend fun readKept(id: Int): AnimePage? = kept.read("page-$id", JsonObject.serializer())?.let(::parseAnimePage)?.let { if (fill() == null) it else it.copy(canList = false) }
}

/** Lecture publique, que la session complète par la liste de la personne. Refusée, la lecture reste publique. */
suspend fun AniListAccount.readPublic(query: suspend (String?) -> ApiReply): JsonObject? {
    val session = account.value?.takeIf { it.connected }
    val reply = query(session?.let { open(it) })
    if (session != null && reply == ApiReply.InvalidToken) reject(session)
    return ((if (reply == ApiReply.InvalidToken) query(null) else reply) as? ApiReply.Data)?.data
}
