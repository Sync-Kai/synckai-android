package app.synckai.android.core.profile

import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlin.random.Random

private const val CHOICES = 4

/** Indices donnés avant de n'avoir plus que la réponse. */
const val MAX_HINTS = 2

@Serializable
data class GuessChoice(val id: Int, val title: String)

/** « Devine l'anime » d'un jour (`day` : jours depuis 1970). `hints` : flou retiré ; `tried` : réponses données. */
@Serializable
data class Guess(val day: Long, val anime: Int, val choices: List<GuessChoice>, val hints: Int = 0, val tried: Set<Int> = emptySet()) {
    val won get() = anime in tried
}

/** `streak` : jours trouvés de suite, jusqu'à `lastWon`. */
@Serializable
data class GuessGame(val guess: Guess? = null, val streak: Int = 0, val lastWon: Long = 0) {
    /** Un jour manqué remet la série à zéro ; aujourd'hui peut encore être joué. */
    fun streakOn(day: Long) = if (lastWon >= day - 1) streak else 0

    fun hint() = copy(guess = guess?.copy(hints = (guess.hints + 1).coerceAtMost(MAX_HINTS)))

    fun answer(id: Int): GuessGame {
        val now = guess?.takeUnless { it.won || id in it.tried } ?: return this
        val next = now.copy(tried = now.tried + id)
        return if (next.won) GuessGame(next, streakOn(now.day) + 1, now.day) else copy(guess = next)
    }

    /** Le jeu du jour : celui en cours, ou un nouveau. Sans assez d'animes terminés, aucun. */
    fun on(day: Long, list: List<YearEntry>): GuessGame =
        if (guess?.day == day && list.any { it.id == guess.anime }) this else copy(guess = list.guess(day))
}

/** Le début du titre : deux saisons de la même série ne se proposent pas ensemble. */
private val YearEntry.opening get() = title.lowercase().split(' ', ':', '-', '!').first { it.isNotEmpty() || title.isBlank() }

/** Terminés, à montrer sans surprise : ni titre ni affiche pour adultes, le ciel se partage. */
internal fun List<YearEntry>.finished() = filter { (it.status == ListStatus.COMPLETED || it.status == ListStatus.REPEATING) && !it.adult }

/** Le même toute la journée, tiré des animes terminés. */
fun List<YearEntry>.guess(day: Long): Guess? {
    val random = Random(day)
    val done = finished().sortedBy { it.id }
    val anime = done.filter { it.cover != null }.randomOrNull(random) ?: return null
    val others = done.shuffled(random).distinctBy { it.opening }.filter { it.opening != anime.opening }.take(CHOICES - 1)
    if (others.size < CHOICES - 1) return null
    return Guess(day, anime.id, (others + anime).shuffled(random).map { GuessChoice(it.id, it.title) })
}
