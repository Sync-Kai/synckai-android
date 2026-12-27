package app.synckai.android.data

import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.anime.alwaysAnime
import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.titlesOf
import app.synckai.android.core.model.Platform
import kotlinx.serialization.Serializable

/** Ce qui est retenu d'une série. `byUser` : la personne a répondu, plus rien ne change sa réponse. */
@Serializable
data class AnimeAnswer(val platform: Platform, val series: String, val anime: Boolean, val byUser: Boolean)

/** Réponses rangées par `animeKey`. */
typealias AnimeAnswers = Map<String, AnimeAnswer>

/** Une série exclue par la personne l'est partout, même sur une plateforme qui n'a que des animes. */
fun AnimeAnswers.verdictOf(platform: Platform, series: String?): AnimeVerdict {
    val answer = series?.let { this[animeKey(platform, it)] }
    return when {
        answer?.anime == false && (answer.byUser || !alwaysAnime(platform)) -> AnimeVerdict.NOT_ANIME
        answer?.anime == true || alwaysAnime(platform) -> AnimeVerdict.ANIME
        else -> AnimeVerdict.UNKNOWN
    }
}

/** Avec les séries exclues par leur fiche (`excluded`, depuis « Mes séries »). */
fun AnimeAnswers.without(excluded: Set<Int>, entries: EntryAnswers): AnimeAnswers =
    this + entries.titlesOf(excluded).mapValues { (_, answer) -> AnimeAnswer(answer.platform, answer.series, anime = false, byUser = true) }

fun AnimeAnswers.with(answer: AnimeAnswer): AnimeAnswers {
    val key = animeKey(answer.platform, answer.series)
    return if (this[key]?.byUser == true && !answer.byUser) this else this + (key to answer)
}
