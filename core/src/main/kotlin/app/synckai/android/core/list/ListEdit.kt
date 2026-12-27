package app.synckai.android.core.list

import app.synckai.android.core.sync.ListEntry
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.sync.ListUpdate
import app.synckai.android.core.sync.progressTo

/** Changement demandé par la personne depuis « Mes séries ». */
sealed interface ListEdit {
    data class Step(val delta: Int) : ListEdit
    data class Status(val status: ListStatus) : ListEdit
}

/** L'écran montre autre chose que la liste relue : l'appui portait sur une valeur dépassée, rien ne doit être écrit. */
fun Series.isOutdated(entry: ListEntry): Boolean = progress != entry.progress || status != entry.status

/**
 * Ce qu'il faut écrire, décidé sur l'entrée relue juste avant ; `null` : rien à changer. Mêmes règles que l'extension
 * (`controls.ts`, `sync/rules.ts`) : −1 peut faire reculer, +1 ne dépasse jamais le dernier épisode.
 */
fun ListEdit.decide(entry: ListEntry, episodes: Int?): ListUpdate.Write? = when (this) {
    is ListEdit.Step -> (entry.progress + delta).takeIf { it >= 0 && (delta < 0 || episodes == null || it <= episodes) }?.let { entry.progressTo(it, episodes) }
    is ListEdit.Status -> {
        val completed = status == ListStatus.COMPLETED
        val progress = if (completed) maxOf(entry.progress, episodes ?: 0) else entry.progress
        val repeat = if (completed && entry.status == ListStatus.REPEATING) entry.repeat + 1 else null
        ListUpdate.Write(progress, status, repeat).takeUnless { entry.status == status && entry.progress == progress }
    }
}
