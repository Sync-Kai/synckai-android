package app.synckai.android.ui

import android.content.res.Resources
import app.synckai.android.R
import app.synckai.android.core.model.Episode

/** « Saison 1, épisode 3 · « Titre » », selon ce qui est connu. Vide si rien ne l'est. */
fun Resources.episodeText(episode: Episode?): String {
    val number = episode?.number
    val season = episode?.season
    val label = when {
        episode?.film == true -> getString(R.string.format_movie)
        number == null -> null
        season == null -> getString(R.string.episode_number, number)
        else -> getString(R.string.episode_season_number, season, number)
    }
    return listOfNotNull(label, episode?.title?.let { getString(R.string.episode_title, it) }).joinToString(" · ")
}
