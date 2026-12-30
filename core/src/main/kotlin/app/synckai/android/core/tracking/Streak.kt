package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform

/** Au-delà, ce n'est plus la même séance. */
private const val PAUSE_MS = 2 * 3_600_000L

/** Rang de l'épisode en cours dans la séance : 3 au troisième épisode d'affilée d'une même série. La liste va du plus récent au plus ancien. */
fun List<Watched>.inARow(platform: Platform, series: String?, episode: Episode?, now: Long): Int {
    val number = episode?.number
    if (series == null || number == null) return 1
    var before = now
    val finished = takeWhile { watched ->
        (watched.platform == platform && watched.series == series && before - watched.at <= PAUSE_MS).also { before = watched.at }
    }
    // Terminé juste avant le générique, l'épisode en cours est peut-être déjà dans la liste
    return finished.mapNotNullTo(HashSet()) { it.episode.number }.minus(number).size + 1
}
