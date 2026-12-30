package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Watched

/** En jours. */
const val RESUME_DAYS = 21
private const val WEEK_MS = 7 * 86_400_000L

/** `title` et `at` : connus des seuls épisodes que SyncKai a vus passer. */
data class SeenEpisode(val number: Int, val title: String? = null, val at: Long? = null)

/** « Où j'en étais ? » : les deux derniers épisodes vus et le suivant. `platform` : celle du dernier épisode. */
data class Resume(val weeks: Int, val seen: List<SeenEpisode>, val next: Int, val platform: Platform?)

/** `null` : vue il y a peu, plus rien à voir, ou un film. `history` : épisodes terminés, le plus récent en tête. */
fun Series.resume(now: Long, history: List<Watched>): Resume? {
    if (episodes != null && (episodes == 1 || progress >= episodes)) return null
    val mine = history.filter { it.sync?.mediaId == id && (it.sync.result == SyncResult.SAVED || it.sync.result == SyncResult.ALREADY_THERE) }
    val last = maxOf(updatedAt, mine.maxOfOrNull { it.at } ?: 0)
    if (!copy(updatedAt = last).isDormant(now, RESUME_DAYS)) return null
    val seen = (maxOf(1, progress - 1)..progress).map { number ->
        val watched = mine.firstOrNull { (it.sync?.progress ?: it.episode.number) == number }
        SeenEpisode(number, watched?.episode?.title, watched?.at)
    }
    return Resume(((now - last) / WEEK_MS).toInt(), seen, progress + 1, mine.firstOrNull()?.platform)
}
