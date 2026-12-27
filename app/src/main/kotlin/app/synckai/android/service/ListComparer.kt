package app.synckai.android.service

import app.synckai.android.core.list.ListSide
import kotlinx.coroutines.ensureActive
import app.synckai.android.data.CopyResult
import app.synckai.android.core.list.Comparison
import app.synckai.android.core.list.ListDiff
import app.synckai.android.core.list.toCopy
import app.synckai.android.data.Account
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Entre deux écritures. AniList n'accepte que 30 demandes par minute, et chaque série en prend deux ou trois. */
private const val MAL_GAP_MS = 1_000L
private const val ANILIST_GAP_MS = 6_000L

/** Le service ne répond plus : inutile d'insister. */
private const val MAX_FAILURES = 3

/** Ce que la comparaison lit et écrit. `null` : échec. */
interface ListsToCompare {
    suspend fun compare(): Comparison?

    /** Écrit sur l'autre service que `source`, après avoir relu son entrée : `CHANGED` si elle n'est plus celle de la comparaison. */
    suspend fun copy(diff: ListDiff, source: ListSide): CopyResult
}

/** Alignement en cours. */
data class Aligning(val done: Int, val total: Int)

/** Bilan. `stopped` : arrêté avant la fin. */
data class Aligned(val updated: Int, val changed: Int, val failed: Int, val stopped: Boolean)

/** `comparison` : `null` avant la première analyse. `failed` : l'analyse n'a pas abouti. */
data class CompareState(val comparison: Comparison? = null, val reading: Boolean = false, val failed: Boolean = false, val aligning: Aligning? = null, val aligned: Aligned? = null) {
    val busy get() = reading || aligning != null
}

/** « Écarts AniList ↔ MAL » : en mémoire seulement, rien n'est écrit sans que la personne le demande. */
class ListComparer(private val scope: CoroutineScope, accounts: Flow<List<Account?>>, private val lists: ListsToCompare, private val onAligned: (Aligned, ListSide) -> Unit = { _, _ -> }, private val pause: suspend (ListSide) -> Unit = { source -> delay(if (source == ListSide.MAL) ANILIST_GAP_MS else MAL_GAP_MS) }) {
    private val shown = MutableStateFlow(CompareState())
    val state: StateFlow<CompareState> = shown.asStateFlow()
    private var job: Job? = null
    private var stopping = false

    init {
        // Un des comptes a changé : ces écarts ne sont plus les siens
        scope.launch {
            accounts.distinctUntilChanged { old, new -> old.map { it?.since to it?.connected } == new.map { it?.since to it?.connected } }.collect {
                job?.cancel()
                shown.value = CompareState()
            }
        }
    }

    fun analyze() {
        if (shown.value.busy) return
        shown.update { it.copy(reading = true, failed = false, aligned = null) }
        job = scope.launch {
            val read = lists.compare()
            shown.update { CompareState(read ?: it.comparison, failed = read == null) }
        }
    }

    /** Copie `source` sur l'autre service. Les listes sont relues d'abord : seules les séries inchangées depuis la comparaison montrée sont écrites. */
    fun align(asked: List<ListDiff>, source: ListSide) {
        val wanted = asked.filter { it.toCopy(source) != null }
        if (shown.value.busy || wanted.isEmpty()) return
        stopping = false
        shown.update { it.copy(aligning = Aligning(0, wanted.size), failed = false, aligned = null) }
        job = scope.launch {
            val fresh = lists.compare()
            if (fresh == null) {
                shown.update { it.copy(aligning = null, failed = true) }
                return@launch
            }
            shown.update { it.copy(comparison = fresh) }
            var result = Aligned(0, 0, 0, stopped = false)
            var inARow = 0
            for ((index, diff) in wanted.withIndex()) {
                // Le compte a pu changer pendant l'écriture précédente
                ensureActive()
                if (stopping || inARow == MAX_FAILURES) {
                    result = result.copy(stopped = true)
                    break
                }
                val copied = if (diff in fresh.items) lists.copy(diff, source) else CopyResult.CHANGED
                inARow = if (copied == CopyResult.FAILED) inARow + 1 else 0
                result = when (copied) {
                    CopyResult.DONE -> result.copy(updated = result.updated + 1)
                    CopyResult.CHANGED -> result.copy(changed = result.changed + 1)
                    CopyResult.FAILED -> result.copy(failed = result.failed + 1)
                }
                shown.update { now ->
                    val left = if (copied == CopyResult.DONE) now.comparison?.let { it.copy(items = it.items - diff) } else now.comparison
                    now.copy(comparison = left, aligning = Aligning(index + 1, wanted.size))
                }
                if (index < wanted.lastIndex) pause(source)
            }
            shown.update { it.copy(aligning = null, aligned = result) }
            onAligned(result, source)
        }
    }

    /** L'écriture en cours se termine. */
    fun stop() {
        stopping = true
    }
}

/** Connexions des deux services, pour `ListComparer`. */
fun bothAccounts(aniList: Flow<Account?>, mal: Flow<Account?>): Flow<List<Account?>> = combine(aniList, mal) { a, b -> listOf(a, b) }
