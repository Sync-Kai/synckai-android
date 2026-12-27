package app.synckai.android.core.sync

import kotlinx.serialization.Serializable

/** Statuts d'une entrée de liste, aux noms d'AniList. */
@Serializable
enum class ListStatus { CURRENT, PLANNING, COMPLETED, DROPPED, PAUSED, REPEATING }

@Serializable
data class ListEntry(val status: ListStatus, val progress: Int = 0, val repeat: Int = 0)

sealed interface ListUpdate {
    /** `repeat` : nouveau nombre de revisionnages, seulement à la fin de l'un d'eux. */
    data class Write(val progress: Int, val status: ListStatus, val repeat: Int? = null) : ListUpdate
    data object AlreadyThere : ListUpdate
    data object Ask : ListUpdate
}

/** Écart au-delà duquel un passage direct au dernier épisode est mis en doute. */
private const val FINALE_JUMP_LIMIT = 12

/** Mêmes règles que l'extension (`sync/rules.ts`) : jamais de recul, une série terminée n'est jamais touchée. */
fun decideListUpdate(entry: ListEntry?, progress: Int, episodes: Int?, confirmed: Boolean): ListUpdate {
    if (entry != null && (entry.status == ListStatus.COMPLETED || progress <= entry.progress)) return ListUpdate.AlreadyThere
    val isLast = episodes != null && progress >= episodes
    if (isLast && !confirmed && progress - (entry?.progress ?: 0) > FINALE_JUMP_LIMIT) return ListUpdate.Ask
    val repeating = entry?.status == ListStatus.REPEATING
    return when {
        isLast -> ListUpdate.Write(progress, ListStatus.COMPLETED, if (repeating) entry.repeat + 1 else null)
        else -> ListUpdate.Write(progress, if (repeating) ListStatus.REPEATING else ListStatus.CURRENT)
    }
}
