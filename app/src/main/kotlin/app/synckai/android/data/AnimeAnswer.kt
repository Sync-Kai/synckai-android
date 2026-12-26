package app.synckai.android.data

import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.anime.alwaysAnime
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.model.Platform
import kotlinx.serialization.Serializable

/** Ce qui est retenu d'une série. `byUser` : la personne a répondu, plus rien ne change sa réponse. */
@Serializable
data class AnimeAnswer(val platform: Platform, val series: String, val anime: Boolean, val byUser: Boolean)

/** Réponses rangées par `animeKey`. */
typealias AnimeAnswers = Map<String, AnimeAnswer>

fun AnimeAnswers.verdictOf(platform: Platform, series: String?): AnimeVerdict = when {
    alwaysAnime(platform) -> AnimeVerdict.ANIME
    series == null -> AnimeVerdict.UNKNOWN
    else -> when (this[animeKey(platform, series)]?.anime) {
        true -> AnimeVerdict.ANIME
        false -> AnimeVerdict.NOT_ANIME
        null -> AnimeVerdict.UNKNOWN
    }
}

fun AnimeAnswers.with(answer: AnimeAnswer): AnimeAnswers {
    val key = animeKey(answer.platform, answer.series)
    return if (this[key]?.byUser == true && !answer.byUser) this else this + (key to answer)
}
