package app.synckai.android.service

import android.util.LruCache
import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.data.AniListList
import app.synckai.android.data.ApiReply
import app.synckai.android.data.parsePerson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val MAX_RECENT = 10

/** `page` : son adresse dans SyncKai (`character/12`). `person` : `null` pendant la première lecture. */
data class PersonState(val page: String, val person: Person? = null, val failed: Boolean = false)

/** Fiches publiques d'AniList. Les dernières restent en mémoire, jamais sur le téléphone. */
class PersonReader(private val scope: CoroutineScope, private val list: AniListList) {
    private val shown = MutableStateFlow<PersonState?>(null)
    private val recent = LruCache<String, Person>(MAX_RECENT)
    private var reading: Job? = null
    val state = shown.asStateFlow()

    fun recent(page: String): Person? = recent[page]

    /** Une fiche déjà lue n'est pas relue : elle ne dépend pas de la liste de la personne. */
    fun open(kind: PersonKind, id: Int, page: String) {
        reading?.cancel()
        val known = recent[page]
        shown.value = PersonState(page, known)
        if (known != null) return
        reading = scope.launch {
            val person = (list.person(kind, id) as? ApiReply.Data)?.data?.let { parsePerson(kind, it) }
            if (person != null) recent.put(page, person)
            shown.value = PersonState(page, person, failed = person == null)
        }
    }
}
