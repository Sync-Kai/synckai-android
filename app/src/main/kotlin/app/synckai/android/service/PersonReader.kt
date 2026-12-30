package app.synckai.android.service

import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.flow.update
import app.synckai.android.core.list.Voice
import android.util.LruCache
import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.data.parsePerson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val MAX_RECENT = 10

/** `page` : son adresse dans SyncKai (`character/12`). `person` : `null` pendant la première lecture. `voice` : ce que la personne a déjà entendu de ce doubleur, ou de celui du personnage. */
data class PersonState(val page: String, val person: Person? = null, val failed: Boolean = false, val voice: Voice? = null)

/** Fiches publiques d'AniList. Les dernières restent en mémoire, jamais sur le téléphone. `heard` : un doubleur dans la liste de la personne, `null` sans compte AniList. */
class PersonReader(private val scope: CoroutineScope, private val ask: suspend (PersonKind, Int) -> JsonObject?, private val heard: suspend (Int) -> Voice?) {
    private val shown = MutableStateFlow<PersonState?>(null)
    private val recent = LruCache<String, Person>(MAX_RECENT)
    private var reading: Job? = null
    val state = shown.asStateFlow()

    fun recent(page: String): Person? = recent[page]

    /** Autre compte : les fiches disent ce que le précédent aimait. */
    fun clear() = recent.evictAll()

    /** Une fiche déjà lue n'est pas relue. */
    fun open(kind: PersonKind, id: Int, page: String) {
        reading?.cancel()
        val known = recent[page]
        shown.value = PersonState(page, known)
        reading = scope.launch {
            val person = known ?: ask(kind, id)?.let { parsePerson(kind, it) }
            if (person != null) recent.put(page, person)
            shown.value = PersonState(page, person, failed = person == null)
            val actor = when (kind) {
                PersonKind.STAFF -> id.takeIf { person?.roles?.isNotEmpty() == true }
                PersonKind.CHARACTER -> person?.roles?.firstNotNullOfOrNull { it.link }?.id
                else -> null
            } ?: return@launch
            // Relu à chaque ouverture : cela dépend de la liste
            val voice = heard(actor) ?: return@launch
            // Sur la page d'un personnage, ses autres rôles
            val others = voice.roles.filterNot { kind == PersonKind.CHARACTER && it.role.link?.id == id }
            if (others.isNotEmpty()) shown.update { if (it?.page == page) it.copy(voice = voice.copy(roles = others)) else it }
        }
    }
}
