package app.synckai.android.service

import app.synckai.android.data.restoredFrom
import android.os.SystemClock
import androidx.datastore.core.DataStore
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.anime.CatalogEntry
import app.synckai.android.core.anime.WatchedShow
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.anime.judgeAnime
import app.synckai.android.core.model.Platform
import app.synckai.android.core.text.sameText
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.data.AnimeAnswer
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.Journal
import app.synckai.android.data.verdictOf
import app.synckai.android.data.with
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Après un échec (pas de réseau, AniList saturé), délai avant de chercher de nouveau la même série. */
private const val RETRY_MS = 10 * 60_000L

/** Dit si la série en lecture est un anime : genre affiché par la plateforme, sinon AniList, une recherche par série. */
class AnimeRecognizer(
    private val scope: CoroutineScope,
    private val store: DataStore<AnimeAnswers>,
    private val journal: Journal,
    private val animeSeries: (Platform) -> String?,
    private val search: suspend (String) -> List<CatalogEntry>?,
) {
    /** `null` tant que les réponses ne sont pas lues. */
    val answers: StateFlow<AnimeAnswers?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    // Fil principal seulement. Gardé le temps du processus : la durée ou le numéro peuvent arriver après la recherche
    private val found = HashMap<String, List<CatalogEntry>>()
    private val notBefore = HashMap<String, Long>()

    fun start(nowPlaying: Flow<NowPlaying?>) {
        scope.launch {
            combine(nowPlaying.filterNotNull(), answers.filterNotNull(), ::Pair).collect { (now, known) -> recognize(now, known) }
        }
    }

    fun answer(platform: Platform, series: String, anime: Boolean) = save(AnimeAnswer(platform, series, anime, byUser = true))

    suspend fun restore(file: AnimeAnswers) {
        store.updateData { it.restoredFrom(file) }
    }

    private fun recognize(now: NowPlaying, known: AnimeAnswers) {
        val series = now.verdict.seriesOrNull() ?: return
        if (known.verdictOf(now.platform, series) != AnimeVerdict.UNKNOWN) return
        if (sameText(animeSeries(now.platform), series)) return save(AnimeAnswer(now.platform, series, anime = true, byUser = false))
        val key = animeKey(now.platform, series)
        val entries = found[key]
        if (entries == null) return lookUp(key, series, now)
        val verdict = judgeAnime(WatchedShow(now.platform, series, now.verdict.episodeOrNull()?.number, now.durationMs?.let { it / 60_000.0 }, now.verdict.episodeOrNull()?.film == true), entries)
        journal.log("anime", "${now.platform.label} · $series : ${entries.size} fiches AniList, $verdict")
        if (verdict != AnimeVerdict.UNKNOWN) save(AnimeAnswer(now.platform, series, verdict == AnimeVerdict.ANIME, byUser = false))
    }

    private fun lookUp(key: String, series: String, now: NowPlaying) {
        val time = SystemClock.elapsedRealtime()
        if (time < (notBefore[key] ?: 0)) return
        // Posé avant la réponse : une seule recherche à la fois par série
        notBefore[key] = time + RETRY_MS
        scope.launch {
            val entries = search(series)
            if (entries == null) return@launch journal.log("anime", "${now.platform.label} · $series : AniList ne répond pas")
            found[key] = entries
            recognize(now, answers.value ?: return@launch)
        }
    }

    private fun save(answer: AnimeAnswer) {
        scope.launch { store.updateData { it.with(answer) } }
    }
}
