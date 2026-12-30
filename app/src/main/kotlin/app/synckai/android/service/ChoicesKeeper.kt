package app.synckai.android.service

import app.synckai.android.core.profile.AccountChoices
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.parseChoices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface ChoicesSource {
    suspend fun read(): AccountChoices?
    suspend fun write(before: AccountChoices, after: AccountChoices): AccountChoices?
}

class AniListChoices(private val account: AniListAccount, private val api: AniListList) : ChoicesSource {
    override suspend fun read(): AccountChoices? = account.readSigned(api::choices)?.let(::parseChoices)
    override suspend fun write(before: AccountChoices, after: AccountChoices): AccountChoices? = account.readSigned { api.choose(it, before, after) }?.let(::parseChoices)
}

/** `choices` : ce qu'on montre, avant même la réponse d'AniList. `undo` : ce qu'il y avait avant le dernier choix enregistré. `refused` : le dernier choix n'est pas parti. */
data class ChoicesState(val choices: AccountChoices? = null, val failed: Boolean = false, val busy: Boolean = false, val refused: Boolean = false, val undo: AccountChoices? = null)

/** Réglages du compte AniList, lus à l'ouverture de leur page et écrits sur un appui seulement. */
class ChoicesKeeper(private val scope: CoroutineScope, private val source: ChoicesSource) {
    private val shown = MutableStateFlow(ChoicesState())
    val state = shown.asStateFlow()

    fun open() {
        if (shown.value.busy) return
        shown.value = ChoicesState(shown.value.choices, busy = true)
        scope.launch {
            val read = source.read()
            shown.update { ChoicesState(read ?: it.choices, failed = read == null && it.choices == null) }
        }
    }

    fun change(change: (AccountChoices) -> AccountChoices) = save(change, undoable = true)

    fun undo() {
        val before = shown.value.undo ?: return
        save({ before }, undoable = false)
    }

    fun clear() {
        shown.value = ChoicesState()
    }

    private fun save(change: (AccountChoices) -> AccountChoices, undoable: Boolean) {
        val known = shown.value.choices?.takeUnless { shown.value.busy } ?: return
        shown.value = ChoicesState(change(known), busy = true)
        scope.launch {
            // Relu juste avant : un réglage changé entre-temps sur le site reste
            val fresh = source.read()
            val saved = fresh?.let { source.write(it, change(it)) }
            shown.value = if (saved != null) ChoicesState(saved, undo = fresh.takeIf { undoable }) else ChoicesState(fresh ?: known, refused = true)
        }
    }
}
