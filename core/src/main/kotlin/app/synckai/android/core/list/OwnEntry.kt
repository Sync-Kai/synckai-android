package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate

/** Ce que la personne peut changer depuis la fiche. `score` : sur 10, `null` sans note ; `lists` : listes personnalisées d'AniList. */
data class OwnEntry(val status: ListStatus, val progress: Int = 0, val repeat: Int = 0, val score: Double? = null, val started: PartialDate? = null, val finished: PartialDate? = null, val lists: Set<String> = emptySet())

/** `null` : l'anime n'est pas dans la liste. */
fun AnimePage.ownEntry(): OwnEntry? = listed?.let { OwnEntry(it.status, it.progress, it.repeat, myScore, startedOn, finishedOn, customLists.filterValues { on -> on }.keys) }

/**
 * Statut choisi dans le formulaire, avec ce qu'il entraîne à l'écran : « Terminé » compte tous les épisodes, et un revisionnage
 * de plus s'il en finit un ; « Revisionnage » repart de zéro. `before` : l'entrée telle qu'elle est dans la liste.
 */
fun OwnEntry.with(status: ListStatus, before: OwnEntry, episodes: Int?): OwnEntry = copy(
    status = status,
    progress = when {
        status == ListStatus.COMPLETED -> maxOf(progress, episodes ?: 0)
        status == ListStatus.REPEATING && this.status == ListStatus.COMPLETED -> 0
        else -> progress
    },
    repeat = if (status == ListStatus.COMPLETED && before.status == ListStatus.REPEATING) maxOf(repeat, before.repeat + 1) else repeat,
)

/** Épisode choisi dans le formulaire : le dernier termine la série, en revenir la rouvre comme elle était. */
fun OwnEntry.at(progress: Int, before: OwnEntry, episodes: Int?): OwnEntry {
    val last = episodes != null && progress >= episodes
    val reopened = !last && status == ListStatus.COMPLETED && before.status != ListStatus.COMPLETED
    val from = (if (reopened) copy(status = before.status, repeat = if (before.status == ListStatus.REPEATING) before.repeat else repeat) else this).copy(progress = progress)
    return when {
        last -> from.with(ListStatus.COMPLETED, before, episodes)
        progress > 0 && from.status == ListStatus.PLANNING -> from.copy(status = ListStatus.CURRENT)
        else -> from
    }
}

/** La liste a changé depuis l'ouverture du formulaire. */
fun OwnEntry.isOutdated(entry: ListEntry): Boolean = status != entry.status || progress != entry.progress || repeat != entry.repeat

/** Ce qu'il faut écrire sur l'entrée `there`, qui garde ce que la personne n'a pas changé ; `null` : ni statut, ni épisode, ni revisionnages. */
fun OwnEntry.update(before: OwnEntry, there: ListEntry, episodes: Int?): ListUpdate.Write? {
    if (status == before.status && progress == before.progress && repeat == before.repeat) return null
    val finishes = status == ListStatus.COMPLETED && status != before.status
    val seen = if (progress != before.progress || finishes) progress else there.progress
    return ListUpdate.Write(seen.coerceAtMost(episodes ?: seen), if (status != before.status) status else there.status, repeat.takeIf { it != before.repeat })
}

/** « 2026-12-27 », comme l'écrit MyAnimeList. */
fun PartialDate.toIso(): String = listOfNotNull(year.toString().padStart(4, '0'), month?.twoDigits(), day?.twoDigits()).joinToString("-")

private fun Int.twoDigits() = toString().padStart(2, '0')
