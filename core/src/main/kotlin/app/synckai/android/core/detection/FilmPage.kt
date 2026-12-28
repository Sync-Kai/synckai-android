package app.synckai.android.core.detection

import app.synckai.android.core.text.plainSpaces
import app.synckai.android.core.model.Episode
import app.synckai.android.core.text.sameText
import kotlin.math.abs

/** Page d'un film d'animation. `minutes` : la durée qu'elle annonce. */
internal data class FilmPage(val title: String, val minutes: Int, val year: Int?) {
    val episode get() = Episode(null, 1, null, film = true, year = year)

    /** Une bande-annonce ou un bonus porte souvent le titre du film : seule la durée prouve que c'est lui. Prime Video compte 5 % de plus que sa page, publicités comprises. */
    fun isPlaying(title: String?, durationMs: Long?): Boolean =
        durationMs != null && sameText(this.title, title) && abs(durationMs / 60_000.0 - minutes) <= maxOf(2.0, minutes * 0.1)
}

internal val YEAR = Regex("""^(?:19|20)\d{2}$""")

// « 26 min », « 3 h 8 min », « 1h 44m », « 2 Std. 5 Min. », « 2 g. 5 min », « 2時間5分 »
private val LENGTH = Regex("""^(?:(\d+)\s*(?:h|hr|hrs|Std\.?|godz\.?|g\.?|時間))?\s*(?:(\d+)\s*(?:m|min|mins|Min\.?|分)\.?)?$""")

/** Minutes d'un texte qui n'est qu'une durée, sinon `null`. */
internal fun filmMinutes(text: String): Int? {
    val (hours, minutes) = LENGTH.find(text.plainSpaces().trim())?.destructured ?: return null
    return ((hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)).takeIf { it > 0 }
}

// « Animation », « Animación », « Animazione », « Animação », « Animacja », « アニメ », mais pas « Animaux et nature »
private val ANIMATED = Regex("anima[tczç]|アニメ", RegexOption.IGNORE_CASE)

internal fun isAnimated(genres: String): Boolean = ANIMATED.containsMatchIn(genres)
