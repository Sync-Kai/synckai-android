package app.synckai.android.service

import androidx.datastore.core.DataStore
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.sync.ListUpdate
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.sync.decideListUpdate
import app.synckai.android.core.sync.isSameSeason
import app.synckai.android.core.sync.nextToSend
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.data.AniListAccount
import app.synckai.android.data.AniListList
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.ApiReply
import app.synckai.android.data.Journal
import app.synckai.android.data.parseListMedia
import app.synckai.android.data.verdictOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/** Après un échec (pas de réseau, AniList saturé). */
private const val RETRY_MS = 5 * 60_000L

/**
 * Envoie les épisodes terminés vers la liste AniList, un par un. Ce qui reste à envoyer se déduit de l'historique :
 * rien n'est perdu si l'application s'arrête.
 */
class ListSyncer(
    private val scope: CoroutineScope,
    private val history: DataStore<List<Watched>>,
    private val entries: StateFlow<EntryAnswers?>,
    private val anime: StateFlow<AnimeAnswers?>,
    private val account: AniListAccount,
    private val list: AniListList,
    private val journal: Journal,
    private val onSaved: () -> Unit,
) {
    private val retries = MutableStateFlow(0)

    fun start() {
        // Une demande d'ajout ne vaut que pour le compte ouvert à ce moment-là
        scope.launch {
            account.account.collect { session ->
                if (session?.since == 0L) history.updateData { all -> all.map { if (it.confirmed && it.sync?.result != SyncResult.SAVED) it.copy(confirmed = false) else it } }
            }
        }
        scope.launch {
            // Interrompu par un changement, un envoi déjà parti sera relu comme « déjà dans la liste »
            combine(history.data, entries, anime, account.account, retries) { _, _, _, _, _ -> }.collectLatest {
                while (sendAll()) delay(RETRY_MS)
            }
        }
    }

    /** La personne demande l'envoi d'un épisode que SyncKai n'envoie pas seul. */
    fun confirm(watched: Watched) {
        scope.launch { history.updateData { all -> all.map { if (it.isSame(watched)) it.copy(confirmed = true, ignored = false) else it } } }
    }

    /** « Ignorer » : plus rien n'est demandé pour cet épisode ni pour les précédents de la saison. */
    fun ignore(watched: Watched) {
        scope.launch { history.updateData { all -> all.map { if (it.isSame(watched) || (it.isSameSeason(watched) && it.at <= watched.at && it.sync == null)) it.copy(ignored = true) else it } } }
    }

    /** « Abandonner » : cet épisode ne partira pas. */
    fun abandon(watched: Watched) {
        scope.launch { history.updateData { all -> all.map { if (it.isSame(watched)) it.copy(ignored = true) else it } } }
    }

    fun retry() = retries.update { it + 1 }

    /** `true` s'il faut réessayer plus tard. Un épisode en échec n'empêche pas l'envoi des autres. */
    private suspend fun sendAll(): Boolean {
        val failed = HashSet<Watched>()
        while (true) {
            val session = account.account.value?.takeIf { it.connected } ?: return false
            val known = entries.value ?: return false
            val animes = anime.value ?: return false
            val shown = history.data.first().filter { it !in failed && animes.verdictOf(it.platform, it.series) == AnimeVerdict.ANIME }
            val (watched, entry) = shown.nextToSend(known, session.since) ?: return failed.isNotEmpty()
            val token = account.open(session) ?: run {
                account.reject(session)
                return false
            }
            when (val result = list.writing.withLock { send(session, token, watched, entry) }) {
                null -> failed.add(watched)
                else -> {
                    journal.log("liste", "${watched.platform.label} · ${watched.series}, épisode ${watched.episode.number} : fiche ${entry.id}, épisode ${entry.progress}, $result")
                    history.updateData { all -> all.map { if (it.isSame(watched)) it.copy(sync = ListSync(entry.id, result, entry.progress, entry.title)) else it } }
                    if (result == SyncResult.SAVED) onSaved()
                }
            }
        }
    }

    /** `null` : à réessayer. */
    private suspend fun send(session: Account, token: String, watched: Watched, entry: EntryChoice): SyncResult? {
        val media = when (val reply = list.read(token, entry.id)) {
            is ApiReply.Data -> parseListMedia(reply.data) ?: return null
            ApiReply.InvalidToken -> return rejected(session)
            ApiReply.Failed -> return null
        }
        val update = when (val decision = decideListUpdate(media.mediaListEntry, entry.progress ?: return null, media.episodes, watched.confirmed)) {
            is ListUpdate.Write -> decision
            ListUpdate.AlreadyThere -> return SyncResult.ALREADY_THERE
            ListUpdate.Ask -> return SyncResult.ASK
        }
        // Déconnexion pendant la lecture : rien n'est écrit
        if (account.account.value != session) return null
        return when (list.save(token, entry.id, update)) {
            is ApiReply.Data -> SyncResult.SAVED
            ApiReply.InvalidToken -> rejected(session)
            ApiReply.Failed -> null
        }
    }

    private suspend fun rejected(session: Account): SyncResult? {
        journal.log("compte", "AniList ne reconnaît plus la connexion")
        account.reject(session)
        return null
    }

    private fun Watched.isSame(other: Watched) = platform == other.platform && at == other.at
}
