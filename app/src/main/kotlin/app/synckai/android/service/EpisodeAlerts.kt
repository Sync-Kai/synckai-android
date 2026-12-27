package app.synckai.android.service

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import app.synckai.android.data.Account
import androidx.datastore.core.DataStore
import app.synckai.android.core.list.NewEpisode
import app.synckai.android.core.list.alertWindow
import app.synckai.android.core.list.newEpisodes
import app.synckai.android.data.Journal
import app.synckai.android.data.Settings
import kotlinx.serialization.Serializable

private const val HOUR_MS = 3_600_000L

/** Au premier passage, puis après un téléphone éteint : mêmes rattrapages que l'extension. */
private const val FIRST_MS = 2 * HOUR_MS
private const val CATCH_UP_MS = 24 * HOUR_MS

/** Âge de la liste qui suffit pour savoir quelles séries chercher. */
private const val LIST_MS = 12 * HOUR_MS
private const val RECENT_MS = 5 * 60_000L
private const val MAX_KNOWN = 200

/** `since` : premier passage avec cette connexion. `known` : sorties déjà annoncées. */
@Serializable
data class AlertCache(val session: Long = 0, val since: Long = 0, val known: Set<Int> = emptySet())

/** Épisodes sortis des séries en cours, cherchés dans le calendrier public d'AniList. */
class EpisodeAlerts(
    private val store: DataStore<AlertCache>,
    /** Le plus ancien des comptes ouverts : en connecter un second n'annonce rien une deuxième fois. */
    private val account: Flow<Account?>,
    private val series: SeriesList,
    private val schedule: ReleaseSchedule,
    private val journal: Journal,
    private val onNew: (List<NewEpisode>) -> Unit,
) {
    /** Appelé par une tâche de fond, toutes les heures. */
    suspend fun check(settings: Settings, now: Long) {
        val session = account.first()?.takeIf { it.connected && settings.episodeNotification }
        if (session == null) {
            // Réactivées plus tard, les alertes ne reviennent pas sur les sorties d'entre-temps
            store.updateData { AlertCache() }
            return
        }
        val cache = store.updateData { if (it.session == session.since && it.since > 0) it else AlertCache(session.since, now) }
        val after = maxOf(now - CATCH_UP_MS, cache.since - FIRST_MS)
        // Le calendrier ne connaît que les fiches d'AniList
        val followed = series.current(LIST_MS)?.filter { it.id > 0 }?.ifEmpty { return } ?: return
        val window = followed.alertWindow(settings.allDelays, after, now)
        val releases = schedule.read(followed.mapTo(HashSet()) { it.id }, window.first, window.last)
        val found = releases?.newEpisodes(followed, settings.allDelays, after, now, cache.known).orEmpty()
        journal.log("liste", "Alertes : ${if (releases == null) "échec" else found.size}, ${followed.size} série(s)")
        if (found.isEmpty()) return
        // Un épisode vu sur un autre appareil n'est pas annoncé : la liste est relue avant de prévenir
        val recent = series.current(RECENT_MS) ?: return
        val new = releases.orEmpty().newEpisodes(recent, settings.allDelays, after, now, cache.known)
        if (new.isEmpty() || account.first()?.since != session.since) return
        store.updateData { it.copy(known = (it.known + new.map(NewEpisode::releaseId)).toList().takeLast(MAX_KNOWN).toSet()) }
        onNew(new)
    }
}
