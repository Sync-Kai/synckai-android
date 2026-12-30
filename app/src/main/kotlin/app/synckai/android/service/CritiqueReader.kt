package app.synckai.android.service

import android.util.LruCache
import app.synckai.android.core.list.Critique
import app.synckai.android.data.parseCritique
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

private const val MAX_RECENT = 10

/** `critique` : `null` pendant la lecture. */
data class CritiqueState(val id: Int, val critique: Critique? = null, val failed: Boolean = false)

/** Une critique en entier, jamais gardée sur le téléphone. */
class CritiqueReader(private val scope: CoroutineScope, private val ask: suspend (Int) -> JsonObject?) {
    private val shown = MutableStateFlow<CritiqueState?>(null)
    private val recent = LruCache<Int, Critique>(MAX_RECENT)
    private var reading: Job? = null
    val state = shown.asStateFlow()

    fun open(id: Int) {
        reading?.cancel()
        val known = recent[id]
        shown.value = CritiqueState(id, known)
        if (known == null) reading = scope.launch {
            val read = ask(id)?.let(::parseCritique)
            if (read != null) recent.put(id, read)
            shown.update { if (it?.id == id) it.copy(critique = read, failed = read == null) else it }
        }
    }
}
