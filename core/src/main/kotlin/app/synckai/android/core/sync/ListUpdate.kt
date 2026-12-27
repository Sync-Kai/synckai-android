package app.synckai.android.core.sync

import kotlinx.serialization.Serializable

/** Statuts d'une entrée de liste, aux noms d'AniList. */
@Serializable
enum class ListStatus { CURRENT, PLANNING, COMPLETED, DROPPED, PAUSED, REPEATING }

@Serializable
data class ListEntry(val status: ListStatus, val progress: Int = 0, val repeat: Int = 0, val score: Double = 0.0)

/** Cette écriture termine une série que la personne n'a pas encore notée. */
fun ListUpdate.Write.asksForScore(before: ListEntry?): Boolean = status == ListStatus.COMPLETED && (before?.score ?: 0.0) == 0.0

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
    // Un épisode de plus que la fiche n'en compte : sans doute la saison suivante
    if (episodes != null && progress > episodes && !confirmed) return ListUpdate.Ask
    val isLast = episodes != null && progress >= episodes
    if (isLast && !confirmed && progress - (entry?.progress ?: 0) > FINALE_JUMP_LIMIT) return ListUpdate.Ask
    return entry.progressTo(progress, episodes)
}

/** Statut qui accompagne une progression : le dernier épisode termine la série, et compte un revisionnage de plus s'il y en avait un. */
fun ListEntry?.progressTo(progress: Int, episodes: Int?): ListUpdate.Write {
    val repeating = this?.status == ListStatus.REPEATING
    return when {
        episodes != null && progress >= episodes -> ListUpdate.Write(progress, ListStatus.COMPLETED, if (this?.status == ListStatus.REPEATING) this.repeat + 1 else null)
        else -> ListUpdate.Write(progress, if (repeating) ListStatus.REPEATING else ListStatus.CURRENT)
    }
}
