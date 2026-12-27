package app.synckai.android.core.matching

import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import kotlinx.serialization.Serializable

/**
 * Fiche AniList d'une saison : l'épisode `number` de la plateforme est l'épisode `progress` de la fiche.
 * `entry` vaut `null` tant que la personne n'a pas choisi parmi `choices` ; `choices` vide : rien trouvé.
 */
@Serializable
data class EntryAnswer(
    val platform: Platform,
    val series: String,
    val season: Int?,
    val number: Int,
    val entry: EntryChoice?,
    val choices: List<EntryChoice>,
    val byUser: Boolean = false,
)

/** Réponses rangées par `keyOf`. */
typealias EntryAnswers = Map<String, EntryAnswer>

/** `number` : pour une réponse qui ne vaut que pour cet épisode, une question ou, sans saison (Crunchyroll), toute réponse. */
private fun keyOf(platform: Platform, series: String, season: Int?, number: Int? = null) =
    "${animeKey(platform, series)}:${season ?: ""}" + (number?.let { ":$it" } ?: "")

private fun EntryAnswer.key() = keyOf(platform, series, season, number.takeIf { entry == null || season == null })

/** Même fiche, `offset` épisodes plus loin ; `null` hors de la fiche. */
private fun EntryChoice.movedBy(offset: Int): EntryChoice? =
    progress?.plus(offset)?.takeIf { it >= 1 && it <= (episodes ?: Int.MAX_VALUE) }?.let { copy(progress = it) }

private fun EntryAnswer.at(wanted: Int): EntryAnswer? = when {
    number == wanted -> this
    else -> entry?.movedBy(wanted - number)?.let { moved ->
        copy(number = wanted, entry = moved, choices = choices.mapNotNull { it.movedBy(wanted - number) })
    }
}

/** Réponse valable pour cet épisode : sa fiche et son numéro dedans, ou la question posée à son sujet. */
fun EntryAnswers.of(platform: Platform, series: String?, episode: Episode?): EntryAnswer? {
    val number = episode?.number ?: return null
    if (series == null) return null
    val asked = this[keyOf(platform, series, episode.season, number)]
    if (episode.season == null) {
        asked?.let { return it }
        // Le choix de la personne ne vaut que pour la suite immédiate : un autre numéro peut être d'une autre saison
        return this[keyOf(platform, series, null, number - 1)]?.takeIf { it.byUser }?.at(number)
    }
    return this[keyOf(platform, series, episode.season)]?.at(number)?.takeIf { it.entry != null } ?: asked
}

/**
 * Titres de plateforme (`animeKey`) déjà rapprochés de ces fiches : exclure une fiche exclut la série, toutes saisons
 * confondues, comme l'extension.
 */
fun EntryAnswers.titlesOf(ids: Set<Int>): Map<String, EntryAnswer> =
    if (ids.isEmpty()) emptyMap() else values.filter { it.entry != null && it.entry.id in ids }.associateBy { animeKey(it.platform, it.series) }

/** Un choix de la personne n'est remplacé par une recherche que pour un épisode qu'il ne couvre pas. */
fun EntryAnswers.with(answer: EntryAnswer): EntryAnswers {
    val covered = of(answer.platform, answer.series, Episode(answer.season, answer.number, null))
    return if (covered?.byUser == true && !answer.byUser) this else this + (answer.key() to answer)
}

/** Choix de la personne, un par saison ; sans saison, le dernier épisode couvert. */
fun EntryAnswers.chosen(): List<EntryAnswer> = values.filter { it.byUser && it.entry != null }
    .groupBy { keyOf(it.platform, it.series, it.season) }.map { (_, answers) -> answers.maxBy { it.number } }.sortedWith(compareBy({ it.platform }, { it.series.lowercase() }, { it.season ?: 0 }))

/** Oublie le choix de la saison : la fiche sera cherchée de nouveau au prochain épisode. */
fun EntryAnswers.without(forgotten: EntryAnswer): EntryAnswers {
    val season = keyOf(forgotten.platform, forgotten.series, forgotten.season)
    return filterValues { !it.byUser || keyOf(it.platform, it.series, it.season) != season }
}

/** Sans épisode dans aucune fiche proposée, il n'y a rien à choisir. */
fun Match.toAnswer(platform: Platform, series: String, season: Int?, number: Int): EntryAnswer {
    val usable = choices.filter { it.progress != null }
    return EntryAnswer(platform, series, season, number, usable.find { it.id == mediaId }.takeIf { status == MatchStatus.SURE }, usable)
}
