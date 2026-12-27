package app.synckai.android.service

import android.os.SystemClock
import androidx.datastore.core.DataStore
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.matching.CatalogRequest
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.MatchEngine
import app.synckai.android.core.matching.MatchQuery
import app.synckai.android.core.matching.MatchStatus
import app.synckai.android.core.matching.of
import app.synckai.android.core.matching.toAnswer
import app.synckai.android.core.matching.with
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.Journal
import app.synckai.android.data.verdictOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import java.time.LocalDate

/** Après un échec (pas de réseau, AniList saturé), délai avant de chercher de nouveau le même épisode. */
private const val RETRY_MS = 10 * 60_000L

/** Cherche la fiche AniList de l'épisode en lecture, une fois par saison, et retient les choix de la personne. */
class EntryFinder(
    private val scope: CoroutineScope,
    private val store: DataStore<EntryAnswers>,
    private val journal: Journal,
    private val catalog: suspend (CatalogRequest) -> List<JsonArray>?,
) {
    /** `null` tant que les réponses ne sont pas lues. */
    val answers: StateFlow<EntryAnswers?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    // Fil principal seulement
    private val notBefore = HashMap<MatchQuery, Long>()

    fun start(nowPlaying: Flow<NowPlaying?>, anime: Flow<AnimeAnswers?>) {
        scope.launch {
            combine(nowPlaying.filterNotNull(), anime.filterNotNull(), answers.filterNotNull(), ::Triple).collect { (now, animes, known) -> find(now, animes, known) }
        }
    }

    fun choose(question: EntryAnswer, choice: EntryChoice) {
        journal.log("fiche", "${question.platform.label} · ${question.series}, épisode ${question.number} : fiche ${choice.id}, épisode ${choice.progress}, choisie")
        save(question.copy(entry = choice, byUser = true))
    }

    private fun find(now: NowPlaying, animes: AnimeAnswers, known: EntryAnswers) {
        val series = now.verdict.seriesOrNull() ?: return
        val episode = now.verdict.episodeOrNull() ?: return
        val number = episode.number ?: return
        if (animes.verdictOf(now.platform, series) != AnimeVerdict.ANIME) return
        known.of(now.platform, series, episode)?.let { answer ->
            // L'épisode suivant devient le point de départ : sans saison, un choix n'avance que d'un épisode à la fois
            if (answer.byUser && answer !in known.values) save(answer)
            return
        }
        val minutes = now.durationMs?.let { it / 60_000.0 }
        val query = MatchQuery(now.platform, series, episode.season, number, episode.title, minutes, anime = true, LocalDate.now().toEpochDay())
        // La durée s'affine pendant la lecture : seule compte sa présence
        val key = query.copy(title = null, minutes = minutes?.let { 1.0 })
        val time = SystemClock.elapsedRealtime()
        if (time < (notBefore[key] ?: 0)) return
        notBefore[key] = time + RETRY_MS
        scope.launch {
            val match = MatchEngine.find(query, catalog)
            val name = "${now.platform.label} · $series, épisode $number"
            if (match == null) return@launch journal.log("fiche", "$name : AniList ne répond pas")
            journal.log("fiche", "$name : fiche ${match.mediaId ?: "?"}, épisode ${match.progress ?: "?"}, ${match.status}, ${match.reason}, ${match.choices.size} proposée(s)")
            // Durée pas encore lue : elle peut éviter la question, la recherche reprend dès qu'elle arrive
            if (minutes != null || match.status == MatchStatus.SURE) save(match.toAnswer(now.platform, series, episode.season, number))
        }
    }

    private fun save(answer: EntryAnswer) {
        scope.launch { store.updateData { it.with(answer) } }
    }
}
