package app.synckai.android.core.model

import kotlinx.serialization.Serializable

/** Plateformes suivies, reconnues par leur paquet Android. */
@Serializable
enum class Platform(val packageName: String, val label: String) {
    CRUNCHYROLL("com.crunchyroll.crunchyroid", "Crunchyroll"),
    ADN("fr.anidn", "ADN"),
    NETFLIX("com.netflix.mediaclient", "Netflix"),
    DISNEY("com.disney.disneyplus", "Disney+"),
    PRIME("com.amazon.avod.thirdpartyclient", "Prime Video");

    companion object {
        fun of(packageName: CharSequence?): Platform? = entries.find { it.packageName == packageName?.toString() }
    }
}

/** Épisode tel qu'une plateforme l'écrit. `season` est absent sur Crunchyroll. `film` : un film entier, numéro 1 de sa fiche ; `year` : son année, lue sur sa page. */
@Serializable
data class Episode(val season: Int?, val number: Int?, val title: String?, val film: Boolean = false, val year: Int? = null)

/** Élément d'écran porteur de texte : `id` sans le préfixe du paquet. */
data class ScreenNode(val text: String?, val description: String? = null, val id: String? = null)

/**
 * État de la session de lecture. `nextTitle` : épisode suivant de la file, si la plateforme la publie (Crunchyroll).
 * `positionMs` vaut à l'instant `positionAt`, sur la même horloge que le `now` passé au moteur.
 */
data class Playback(
    val title: String?,
    val subtitle: String?,
    val playing: Boolean,
    val nextTitle: String? = null,
    val positionMs: Long? = null,
    val positionAt: Long = 0,
    val speed: Float = 1f,
    val durationMs: Long? = null,
) {
    fun positionAt(now: Long): Long? = positionMs?.let { if (playing) it + ((now - positionAt) * speed).toLong() else it }
}

/** Ce qui prouve une série, ou ce qui manque pour la connaître. */
enum class Reason {
    SESSION, PLAYER_SCREEN, SERIES_PAGE, TAPPED_CARD, TAPPED_EPISODE, NEXT_NUMBER, CHECKED_CHAIN,
    QUEUE_CHAIN, RESUME_BUTTON, FINISHED_BUTTON, ANNOUNCED_NEXT,
    EMPTY_SESSION, NO_SERIES, EPISODE_NEVER_SHOWN, EPISODE_ENDED, OUTSIDE_PLAYER,
}

/** Décision du détecteur. Seul `Sure` peut être écrit sans demander. */
sealed interface Verdict {
    val reason: Reason

    data class Sure(val series: String, val episode: Episode, override val reason: Reason) : Verdict
    data class Proposed(val series: String, val episode: Episode, override val reason: Reason) : Verdict
    data class Unknown(val episode: Episode?, override val reason: Reason) : Verdict
}
