package app.synckai.android.service

import app.synckai.android.core.matching.pick
import app.synckai.android.core.matching.from
import app.synckai.android.data.withChoicesOf
import app.synckai.android.core.matching.without
import android.os.SystemClock
import androidx.datastore.core.DataStore
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.matching.CatalogRequest
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.Match
import app.synckai.android.core.matching.MatchEngine
import app.synckai.android.core.matching.MatchQuery
import app.synckai.android.core.matching.MatchStatus
import app.synckai.android.core.matching.of
import app.synckai.android.core.matching.toAnswer
import app.synckai.android.core.matching.with
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Watched
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.data.Account
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.Journal
import app.synckai.android.data.verdictOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import java.time.LocalDate

/** Après un échec (pas de réseau, AniList saturé), délai avant de chercher de nouveau le même épisode. */
private const val RETRY_MS = 10 * 60_000L

/** Les épisodes terminés plus anciens ne sont plus cherchés. */
private const val FINISHED_MS = 7 * 24 * 3_600_000L

/** Cherche la fiche AniList de l'épisode en lecture, une fois par saison, et retient les choix de la personne. */
class EntryFinder(
    private val scope: CoroutineScope,
    private val store: DataStore<EntryAnswers>,
    private val journal: Journal,
    private val catalog: suspend (CatalogRequest) -> List<JsonArray>?,
    private val match: suspend (MatchQuery) -> Match? = { MatchEngine.find(it, catalog) },
) {
    /** `null` tant que les réponses ne sont pas lues. */
    val answers: StateFlow<EntryAnswers?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    // Fil principal seulement
    private val notBefore = HashMap<MatchQuery, Long>()
    private val retries = MutableStateFlow(0)

    fun start(nowPlaying: Flow<NowPlaying?>, anime: Flow<AnimeAnswers?>, finished: Flow<List<Watched>>, account: Flow<Account?>) {
        scope.launch {
            combine(nowPlaying.filterNotNull(), anime.filterNotNull(), answers.filterNotNull(), ::Triple).collect { (now, animes, known) ->
                find(now.platform, now.verdict.seriesOrNull(), now.verdict.episodeOrNull(), now.durationMs?.let { it / 60_000.0 }, animes, known)
            }
        }
        // Terminé avant d'avoir sa fiche : réseau coupé, ou « anime » répondu trop tard
        scope.launch {
            combine(finished, anime.filterNotNull(), answers.filterNotNull(), account.filterNotNull(), retries) { all, animes, known, session, _ ->
                val from = maxOf(session.since, System.currentTimeMillis() - FINISHED_MS)
                if (session.connected) all.filter { it.at >= from && it.sync == null }.forEach { find(it.platform, it.series, it.episode, it.minutes, animes, known, over = true) }
            }.collect()
        }
    }

    /** « Réessayer » : sans attendre le délai après un échec. */
    fun retry() {
        notBefore.values.removeAll { it != Long.MAX_VALUE }
        retries.update { it + 1 }
    }

    suspend fun restore(file: EntryAnswers) {
        store.updateData { it.withChoicesOf(file) }
    }

    /** Rend la main quand le choix est visible de tous : un envoi demandé juste après part vers la bonne fiche. */
    suspend fun choose(question: EntryAnswer, choice: EntryChoice) {
        val answer = question.pick(choice)
        journal.log("fiche", "${question.platform.label} · ${question.series}, épisode ${question.number} : fiche ${choice.id}, épisode ${choice.progress}, choisie" + answer.from?.let { ", pour toute la suite depuis l'épisode $it" }.orEmpty())
        save(answer)
        answers.first { it?.of(question.platform, question.series, Episode(question.season, question.number, null))?.entry == choice }
    }

    fun forget(answer: EntryAnswer) {
        journal.log("fiche", "${answer.platform.label} · ${answer.series} : fiche ${answer.entry?.id} oubliée")
        // Sinon la recherche faite avant le choix ne serait pas refaite
        notBefore.clear()
        scope.launch { store.updateData { it.without(answer) } }
    }

    /** Fiches trouvées avec un autre titre, tapé par la personne ; `null` si AniList ne répond pas. Sans `progress` : trop courte pour ce numéro, elle peut être une suite. */
    suspend fun search(question: EntryAnswer, title: String): List<EntryChoice>? {
        val query = MatchQuery(question.platform, title.trim(), question.season, question.number, title = null, minutes = null, anime = true, LocalDate.now().toEpochDay())
        val fitting = match(query)?.toAnswer(question.platform, question.series, question.season, question.number)?.choices
        // Le moteur tait les fiches trop courtes ; AniList a déjà répondu à cette recherche
        val found = if (fitting == null || question.number == 1) fitting else fitting + match(query.copy(number = 1))?.choices.orEmpty()
            .filter { short -> fitting.none { it.id == short.id } }.map { it.copy(progress = if (it.episodes == 1) 1 else null) }
        journal.log("fiche", "${question.platform.label} · ${question.series}, épisode ${question.number} : « ${query.series} » cherché, ${found?.size ?: "?"} proposée(s)")
        return found
    }

    /** `over` : l'épisode est terminé, sa durée n'arrivera plus. */
    private fun find(platform: Platform, series: String?, episode: Episode?, minutes: Double?, animes: AnimeAnswers, known: EntryAnswers, over: Boolean = false) {
        val number = episode?.number ?: return
        if (series == null || animes.verdictOf(platform, series) != AnimeVerdict.ANIME) return
        val answer = known.of(platform, series, episode)
        if (answer?.entry != null) {
            // L'épisode suivant devient le point de départ : sans saison, un choix n'avance que d'un épisode à la fois
            if (answer.byUser && answer.fixed == null && answer !in known.values) save(answer)
            return
        }
        // Une question restée sans réponse est cherchée de nouveau à chaque démarrage : AniList ou l'application ont pu changer
        val query = MatchQuery(platform, series, episode.season, number, episode.title, minutes, anime = true, LocalDate.now().toEpochDay(), episode.film, episode.year)
        // La durée s'affine pendant la lecture : seule compte sa présence
        val key = query.copy(title = null, minutes = minutes?.let { 1.0 })
        val time = SystemClock.elapsedRealtime()
        if (time < (notBefore[key] ?: 0)) return
        notBefore[key] = time + RETRY_MS
        scope.launch {
            val match = match(query)
            val name = "${platform.label} · $series, épisode $number"
            if (match == null) {
                journal.log("fiche", "$name : AniList ne répond pas")
                // Terminé, plus rien d'autre ne relancerait la recherche
                if (over) {
                    delay(RETRY_MS)
                    retries.update { it + 1 }
                }
                return@launch
            }
            journal.log("fiche", "$name : fiche ${match.mediaId ?: "?"}, épisode ${match.progress ?: "?"}, ${match.status}, ${match.reason}, ${match.choices.size} proposée(s)")
            // Durée pas encore lue : elle peut éviter la question, la recherche reprend dès qu'elle arrive
            if (minutes == null && !over && match.status != MatchStatus.SURE) return@launch
            notBefore[key] = Long.MAX_VALUE
            save(match.toAnswer(platform, series, episode.season, number))
        }
    }

    private fun save(answer: EntryAnswer) {
        scope.launch { store.updateData { it.with(answer) } }
    }
}
