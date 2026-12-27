package app.synckai.android.service

import app.synckai.android.data.MalList
import android.util.LruCache
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.parseAnimePage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private const val MAX_RECENT = 10

/** `page` : `null` pendant la première lecture. `adding`, `notAdded` : « + À regarder ». */
data class AnimePageState(val id: Int, val page: AnimePage? = null, val failed: Boolean = false, val adding: Boolean = false, val notAdded: Boolean = false)

/** Fiche d'un anime, lue sur AniList à chaque ouverture, avec l'entrée de MyAnimeList quand il est seul connecté : rien n'est gardé sur le téléphone, sauf les dernières en mémoire. */
class AnimePageReader(private val scope: CoroutineScope, private val account: AniListAccount, private val list: AniListList, private val mal: MalList, private val journal: Journal) {
    private val shown = MutableStateFlow<AnimePageState?>(null)
    private var reading: Job? = null
    val state = shown.asStateFlow()

    /** Les dernières lues, pour que « retour » retrouve la fiche précédente là où on l'a quittée. */
    private val recent = LruCache<Int, AnimePage>(MAX_RECENT)

    fun recent(id: Int): AnimePage? = recent[id]

    /** La fiche déjà affichée reste visible pendant sa relecture. */
    fun open(id: Int) {
        reading?.cancel()
        shown.update { if (it?.id == id) it.copy(failed = false) else AnimePageState(id, recent[id]) }
        reading = scope.launch {
            val page = read(id)
            if (page != null) recent.put(id, page)
            shown.update { if (it?.id == id) it.copy(page = page ?: it.page, failed = page == null && it.page == null) else it }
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

    private suspend fun read(id: Int): AnimePage? {
        val page = account.readPublic { list.page(it, id) }?.let(::parseAnimePage) ?: return null
        val session = mal.session?.takeIf { account.account.value?.connected != true } ?: return page
        return mal.fill(session, page)
    }
}

/** Lecture publique, que la session complète par la liste de la personne. Refusée, la lecture reste publique. */
suspend fun AniListAccount.readPublic(query: suspend (String?) -> ApiReply): JsonObject? {
    val session = account.value?.takeIf { it.connected }
    val reply = query(session?.let { open(it) })
    if (session != null && reply == ApiReply.InvalidToken) reject(session)
    return ((if (reply == ApiReply.InvalidToken) query(null) else reply) as? ApiReply.Data)?.data
}
