package app.synckai.android.service

import app.synckai.android.core.list.Like
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.OriginEntry
import app.synckai.android.data.OriginRead
import app.synckai.android.data.parseLoved
import app.synckai.android.data.parseOriginEntry
import app.synckai.android.data.parseOriginPlanned
import app.synckai.android.data.parseRemoved
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Ce qu'une fiche permet de changer sur AniList. Rien ici n'écrit sans un appui de la personne ; `null` ou `false` : échec. */
interface PageSource {
    /** `page` : `character/12`. */
    suspend fun loved(page: String): Like?
    suspend fun toggleLoved(page: String): Boolean
    suspend fun origin(id: Int): OriginRead?
    suspend fun planOrigin(id: Int): OriginEntry?
    suspend fun removeOrigin(entry: Int): Boolean
}

class AniListPages(private val account: AniListAccount, private val api: AniListList) : PageSource {
    override suspend fun loved(page: String): Like? = account.readSigned { api.loved(it, page.substringBefore('/'), page.substringAfter('/').toInt()) }?.let(::parseLoved)
    override suspend fun toggleLoved(page: String): Boolean = account.readSigned { api.toggleLoved(it, page.substringBefore('/'), page.substringAfter('/').toInt()) } != null
    override suspend fun origin(id: Int): OriginRead? = account.readSigned { api.origin(it, id) }?.let(::parseOriginEntry)
    override suspend fun planOrigin(id: Int): OriginEntry? = account.readSigned { api.planOrigin(it, id) }?.let(::parseOriginPlanned)
    override suspend fun removeOrigin(entry: Int): Boolean = account.readSigned { api.remove(it, entry) }?.let(::parseRemoved) == true
}

/** Le cœur d'une fiche touchée. `busy` : AniList n'a pas encore répondu. */
data class Heart(val like: Like, val busy: Boolean = false, val failed: Boolean = false)

/** Les favoris, par fiche touchée depuis l'ouverture de l'application : une fiche jamais touchée garde ce qu'elle a lu. */
class HeartKeeper(private val scope: CoroutineScope, private val source: PageSource, private val onChange: () -> Unit = {}) {
    private val shown = MutableStateFlow(emptyMap<String, Heart>())
    val state = shown.asStateFlow()

    /** `now` : ce que la fiche montre. Le cœur change aussitôt, et revient si AniList refuse. */
    fun press(page: String, now: Like) {
        if (shown.value[page]?.busy == true) return
        val wanted = now.toggled()
        shown.update { it + (page to Heart(wanted, busy = true)) }
        scope.launch {
            // AniList ne sait qu'inverser : l'état du moment d'abord, sinon l'appui ferait le contraire
            val before = source.loved(page)
            val after = when {
                before == null -> null
                before.mine == wanted.mine -> before
                source.toggleLoved(page) -> before.toggled()
                else -> null
            }
            shown.update { if (page in it) it + (page to if (after == null) Heart(before ?: now, failed = true) else Heart(after)) else it }
            if (after != null) onChange()
        }
    }

    fun clear() = shown.update { emptyMap() }
}

/** L'œuvre d'origine touchée. `entry` : numéro de l'entrée que la personne vient d'ajouter ici, seule à pouvoir être retirée. */
data class OriginState(val listed: ListStatus? = null, val entry: Int? = null, val busy: Boolean = false, val failed: Boolean = false)

/** « + À lire », sur AniList seulement. */
class OriginKeeper(private val scope: CoroutineScope, private val source: PageSource) {
    private val shown = MutableStateFlow(emptyMap<Int, OriginState>())
    val state = shown.asStateFlow()

    /** Déjà dans la liste, elle n'est pas touchée : la fiche avait pu vieillir. */
    fun plan(id: Int) = change(id, OriginState()) {
        val read = source.origin(id) ?: return@change null
        read.entry?.let { OriginState(it.status) } ?: source.planOrigin(id)?.let { OriginState(it.status, it.id) }
    }

    /** Seulement ce qui vient d'être ajouté ici, et que la personne n'a pas commencé entre-temps. */
    fun drop(id: Int) {
        val now = shown.value[id] ?: return
        val added = now.entry ?: return
        change(id, now) {
            val read = source.origin(id) ?: return@change null
            val entry = read.entry ?: return@change OriginState()
            if (entry.id != added || entry.status != ListStatus.PLANNING || entry.progress > 0) OriginState(entry.status)
            else OriginState().takeIf { source.removeOrigin(added) }
        }
    }

    fun clear() = shown.update { emptyMap() }

    private fun change(id: Int, now: OriginState, work: suspend () -> OriginState?) {
        if (shown.value[id]?.busy == true) return
        shown.update { it + (id to now.copy(busy = true, failed = false)) }
        scope.launch {
            val after = work()
            shown.update { if (id in it) it + (id to (after ?: now.copy(busy = false, failed = true))) else it }
        }
    }
}
