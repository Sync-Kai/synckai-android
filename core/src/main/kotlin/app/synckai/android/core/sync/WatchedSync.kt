package app.synckai.android.core.sync

import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.of
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched
import kotlinx.serialization.Serializable

/** `NOT_LISTED` : ce service n'a pas de fiche pour cette série. */
enum class SyncResult { SAVED, ALREADY_THERE, ASK, NOT_LISTED }

/** Ce qu'a donné l'envoi d'un épisode terminé vers la fiche AniList `mediaId`, ou vers son équivalent sur MyAnimeList. `progress` et `title` : absents avant la 0.9.0 ; `at` : date de l'envoi, absente avant la 0.78. */
@Serializable
data class ListSync(val mediaId: Int, val result: SyncResult, val progress: Int? = null, val title: String? = null, val at: Long? = null)

enum class SendState { NO_ENTRY, TO_CONFIRM, READY, DONE }

/** Une demande faite avant la connexion à un service ne vaut pas pour lui. */
fun Watched.confirmedSince(since: Long): Boolean = confirmedAt != null && confirmedAt >= since

/** Le même épisode, vu de l'envoi vers MyAnimeList. */
fun Watched.onMal(): Watched = copy(sync = mal, mal = null)

/**
 * Seul un épisode sûr, vu depuis la connexion (`since`), part sans demander ; `confirmedAt` : la personne l'a demandé.
 * `askBefore` : synchro automatique en pause jusqu'à cette date, les épisodes vus avant attendent un accord.
 * Un épisode déjà envoyé ne repart que si la personne choisit une autre fiche ou un autre numéro.
 */
fun Watched.sendState(entries: EntryAnswers, since: Long, askBefore: Long = 0): SendState {
    if (ignored) return SendState.DONE
    val answer = entries.of(platform, series, episode)
    val entry = answer?.entry?.takeIf { it.progress != null }
    if (answer == null || entry == null) return if (sync == null || sync.result == SyncResult.ASK) SendState.NO_ENTRY else SendState.DONE
    // Une règle ne corrige que l'épisode où elle a été posée : les précédents, déjà partis, restent où ils sont
    val changed = sync != null && answer.byUser && (answer.fixed == null || answer.fixed == answer.number) && (sync.mediaId != entry.id || (sync.progress ?: entry.progress) != entry.progress)
    return when {
        sync != null && sync.result != SyncResult.ASK && !changed -> SendState.DONE
        confirmedSince(since) -> SendState.READY
        sync?.result == SyncResult.ASK -> SendState.TO_CONFIRM
        confidence == Confidence.SURE && at >= maxOf(since, askBefore) -> SendState.READY
        else -> SendState.TO_CONFIRM
    }
}

/** Prochain épisode à envoyer, du plus ancien au plus récent. */
fun List<Watched>.nextToSend(entries: EntryAnswers, since: Long, askBefore: Long = 0): Pair<Watched, EntryChoice>? =
    lastOrNull { it.sendState(entries, since, askBefore) == SendState.READY }?.let { it to entries.of(it.platform, it.series, it.episode)!!.entry!! }
