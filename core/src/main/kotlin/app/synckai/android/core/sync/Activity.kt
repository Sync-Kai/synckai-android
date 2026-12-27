package app.synckai.android.core.sync

import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.of
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched

/** Ce qui empêche un épisode terminé de partir seul. */
enum class Doubt { SERIES, ANIME, NOT_FOUND, ENTRY, EPISODE, JUMP, OLD, MANUAL }

/** Carte « À vérifier ». `answer` : fiche ou fiches proposées. */
data class Review(val watched: Watched, val doubt: Doubt, val answer: EntryAnswer?)

/** Écran « Activité », du plus récent au plus ancien. `waiting` : à envoyer ; `recent` : dernier épisode envoyé de chaque saison. */
data class Activity(val waiting: List<Watched> = emptyList(), val reviews: List<Review> = emptyList(), val recent: List<Watched> = emptyList())

/** Au-delà, la fiche n'est plus cherchée. */
private const val SEARCHED_MS = 7 * 24 * 3_600_000L

/** « Dernières synchros », comme l'extension. */
private const val RECENT = 5

/** Même saison d'une même série ; une série inconnue ne se rapproche d'aucune autre. */
private fun Watched.seasonKey(): Any = series?.let { Triple(animeKey(platform, it), episode.season, null) } ?: Triple(platform, null, at)

fun Watched.isSameSeason(other: Watched): Boolean = seasonKey() == other.seasonKey()

/** Mêmes sections que l'extension : une seule carte par saison, sur son dernier épisode. `since` et `malSince` : dates de connexion à AniList et à MyAnimeList, `null` sans compte ; `askBefore` : comme pour `sendState`. */
fun List<Watched>.activity(entries: EntryAnswers, since: Long?, now: Long, malSince: Long? = null, askBefore: Long = 0, verdict: (Watched) -> AnimeVerdict): Activity {
    // Sans AniList, c'est l'envoi vers MyAnimeList qui est montré
    if (since == null) return if (malSince == null) Activity() else map { it.onMal() }.activity(entries, malSince, now, askBefore = askBefore, verdict = verdict)
    val waiting = mutableListOf<Watched>()
    val reviews = mutableListOf<Review>()
    val recent = mutableListOf<Watched>()
    for (watched in sortedByDescending { it.at }) {
        val state = watched.sendState(entries, since, askBefore)
        if (state == SendState.DONE && watched.sync != null && watched.sync.result != SyncResult.ASK) recent += watched
        val anime = verdict(watched)
        if (watched.ignored || anime == AnimeVerdict.NOT_ANIME) continue
        if (state == SendState.DONE) {
            // Déjà réglé avec AniList : il peut rester MyAnimeList
            val mal = malSince?.let { watched.onMal().sendState(entries, it, askBefore) }
            if (mal == SendState.READY) waiting += watched
            if (mal == SendState.TO_CONFIRM && watched.mal?.result == SyncResult.ASK) reviews += Review(watched, Doubt.JUMP, entries.of(watched.platform, watched.series, watched.episode))
            // Envoyé à AniList, puis mis en pause avant MyAnimeList
            else if (mal == SendState.TO_CONFIRM && watched.confidence == Confidence.SURE && watched.at in malSince..<askBefore) reviews += Review(watched, Doubt.MANUAL, entries.of(watched.platform, watched.series, watched.episode))
            continue
        }
        // Un épisode plus loin dans la même saison est déjà dans la liste : celui-ci y est donc aussi
        if (recent.any { it.isSameSeason(watched) && (it.episode.number ?: 0) >= (watched.episode.number ?: Int.MAX_VALUE) }) continue
        val answer = entries.of(watched.platform, watched.series, watched.episode)
        val doubt = when {
            watched.series == null || watched.episode.number == null -> Doubt.SERIES
            anime == AnimeVerdict.UNKNOWN -> Doubt.ANIME
            state == SendState.READY -> null
            answer == null -> if (watched.at >= maxOf(since, now - SEARCHED_MS)) null else continue
            answer.entry == null -> if (answer.choices.isEmpty()) Doubt.NOT_FOUND else Doubt.ENTRY
            watched.sync?.result == SyncResult.ASK -> Doubt.JUMP
            watched.confidence != Confidence.SURE -> Doubt.EPISODE
            watched.at >= since -> Doubt.MANUAL
            else -> Doubt.OLD
        }
        if (doubt == null) waiting += watched else reviews += Review(watched, doubt, answer)
    }
    return Activity(waiting, reviews.distinctBy { it.watched.seasonKey() }, recent.distinctBy { it.seasonKey() }.take(RECENT))
}
