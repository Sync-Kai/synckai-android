package app.synckai.android.core.matching

import app.synckai.android.core.anime.animeKey
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import kotlinx.serialization.Serializable

/**
 * Fiche AniList d'une saison : l'épisode `number` de la plateforme est l'épisode `progress` de la fiche.
 * `entry` vaut `null` tant que la personne n'a pas choisi parmi `choices` ; `choices` vide : rien trouvé.
 * `fixed` : règle pour toute la suite, posée par la personne en corrigeant cet épisode. Elle vaut depuis `from`, le
 * premier épisode de la fiche, jusqu'à la fin de celle-ci.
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
    val fixed: Int? = null,
)

/** Numéro de la plateforme où commence la fiche. */
private val EntryAnswer.start: Int? get() = entry?.progress?.let { number - it + 1 }

/** Numéro où commence une règle, `null` pour toute autre réponse. */
val EntryAnswer.from: Int? get() = start.takeIf { fixed != null }

/** Réponses rangées par `keyOf`. */
typealias EntryAnswers = Map<String, EntryAnswer>

/** `number` : pour une réponse qui ne vaut que pour cet épisode, une question ou, sans saison (Crunchyroll), toute réponse. */
private fun keyOf(platform: Platform, series: String, season: Int?, number: Int? = null) =
    "${animeKey(platform, series)}:${season ?: ""}" + (number?.let { ":$it" } ?: "")

private fun EntryAnswer.key() = from?.let { "${rulesOf(platform, series, season)}$it" } ?: keyOf(platform, series, season, number.takeIf { entry == null || season == null })

private fun rulesOf(platform: Platform, series: String, season: Int?) = keyOf(platform, series, season) + ":from"

/** La dernière règle commencée à ce numéro ; il peut être au-delà de sa fiche. */
private fun EntryAnswers.ruleAt(platform: Platform, series: String, season: Int?, number: Int): EntryAnswer? {
    val rules = rulesOf(platform, series, season)
    return filter { (key, answer) -> key.startsWith(rules) && (answer.from ?: Int.MAX_VALUE) <= number }.values.maxByOrNull { it.from ?: 0 }
}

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
    val rule = ruleAt(platform, series, episode.season, number)
    rule?.at(number)?.let { return it }
    val asked = this[keyOf(platform, series, episode.season, number)]
    if (episode.season == null) {
        asked?.let { return it }
        // Le choix de la personne ne vaut que pour la suite immédiate : un autre numéro peut être d'une autre saison
        return this[keyOf(platform, series, null, number - 1)]?.takeIf { it.byUser }?.at(number)
    }
    // Au-delà de la fiche d'une règle, celles d'avant ne reviennent pas
    val known = this[keyOf(platform, series, episode.season)]?.takeIf { rule == null || it.number >= (rule.from ?: 0) }
    return known?.at(number)?.takeIf { it.entry != null } ?: asked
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
    if (!answer.byUser) return if (covered?.byUser == true) this else this + (answer.key() to answer)
    // Une règle remplace celle de la même fiche et ce qui était retenu pour les épisodes qu'elle couvre ; un choix seul remplace la règle qui couvrait le sien
    val rules = rulesOf(answer.platform, answer.series, answer.season)
    val replaced = if (answer.fixed == null) listOfNotNull(covered?.from?.let { "$rules$it" })
    else filter { (key, old) ->
        if (key.startsWith(rules)) old.entry?.id == answer.entry?.id
        else key == keyOf(answer.platform, answer.series, answer.season, old.number) && answer.at(old.number) != null
    }.keys
    return this - replaced.toSet() + (answer.key() to answer)
}

/** Choix de la personne. La plateforme compte plus loin que la fiche : c'est une suite, et la règle vaut pour tous ses épisodes. */
fun EntryAnswer.pick(choice: EntryChoice): EntryAnswer = copy(entry = choice, byUser = true, fixed = number.takeIf { (choice.progress ?: it) < it })

/** Numéros de la plateforme où cette fiche peut commencer si elle contient l'épisode `number`. */
fun EntryChoice.startsFor(number: Int): IntRange = maxOf(1, number - (episodes ?: number) + 1)..number

/** « Où commence la suite ? » : numéro proposé si la personne prend `choice`, `null` si la question ne se pose pas. */
fun EntryAnswers.startOf(question: EntryAnswer, choice: EntryChoice): Int? = start(question, choice)?.first

/** Le même, `null` si rien ne le dit : la personne doit alors toucher un numéro, sinon une fiche courte paraîtrait finie. */
fun EntryAnswers.knownStart(question: EntryAnswer, choice: EntryChoice): Int? = start(question, choice)?.takeIf { it.second }?.first

/** Le numéro, et si quelque chose le dit. */
private fun EntryAnswers.start(question: EntryAnswer, choice: EntryChoice): Pair<Int, Boolean>? {
    val number = question.number
    val counted = choice.progress?.let { number - it + 1 }
    if (number == 1 || choice.format == "MOVIE" || choice.episodes == 1 || (counted != null && counted < 1)) return null
    if (counted != null && counted > 1) return counted to true
    val season = keyOf(question.platform, question.series, question.season)
    val before = filter { (key, answer) -> (key == season || key.startsWith("$season:")) && answer.entry != null && answer.entry.id != choice.id && (answer.start ?: number) < number }
        .values.maxWithOrNull(compareBy({ it.start }, { it.number }))
    val after = before?.entry?.episodes?.let { (before.start ?: 1) + it }
    val starts = choice.startsFor(number)
    // Proposée avec deux numéros, la fiche garde celui que la personne a touché
    val twice = question.choices.any { it.id == choice.id && it.progress != choice.progress }
    return (after?.takeIf { it in starts && !twice }?.let { it to true }) ?: (starts.first to (counted != null)).takeIf { before != null || counted == null }
}

/** Choix de la personne, un par saison et un par règle ; sans saison, le dernier épisode couvert. */
fun EntryAnswers.chosen(): List<EntryAnswer> = values.filter { it.byUser && it.entry != null }
    .groupBy { keyOf(it.platform, it.series, it.season) to it.from }.map { (_, answers) -> answers.maxBy { it.number } }.sortedWith(compareBy({ it.platform }, { it.series.lowercase() }, { it.season ?: 0 }, { it.from ?: 0 }))

/** Oublie cette règle, ou le choix de la saison : la fiche sera cherchée de nouveau au prochain épisode. */
fun EntryAnswers.without(forgotten: EntryAnswer): EntryAnswers {
    if (forgotten.fixed != null) return this - forgotten.key()
    val season = keyOf(forgotten.platform, forgotten.series, forgotten.season)
    return filterValues { !it.byUser || it.fixed != null || keyOf(it.platform, it.series, it.season) != season }
}

/** Sans épisode dans aucune fiche proposée, il n'y a rien à choisir. */
fun Match.toAnswer(platform: Platform, series: String, season: Int?, number: Int): EntryAnswer {
    val usable = choices.filter { it.progress != null }
    return EntryAnswer(platform, series, season, number, usable.find { it.id == mediaId }.takeIf { status == MatchStatus.SURE }, usable)
}
