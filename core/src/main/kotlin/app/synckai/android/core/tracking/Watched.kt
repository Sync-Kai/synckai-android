package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.model.Verdict
import app.synckai.android.core.sync.ListSync
import app.synckai.android.core.text.sameText
import kotlinx.serialization.Serializable

private const val SAME_VIEWING_MS = 12 * 3_600_000L
private const val MAX_ENTRIES = 200

/** Dans l'ordre croissant de certitude. */
enum class Confidence { UNKNOWN, TO_CONFIRM, SURE }

/** Épisode terminé. `at` : date en millisecondes ; `sync` et `mal` : son envoi vers AniList et vers MyAnimeList ; `confirmedAt` : date à laquelle la personne a demandé l'envoi ; `minutes` : durée ; `ignored` : ne plus rien demander ni envoyer ; `proof` et `percent` : ce qui l'a fait reconnaître et la part vue à cet instant, absents avant la 0.78. */
@Serializable
data class Watched(
    val platform: Platform,
    val series: String?,
    val episode: Episode,
    val confidence: Confidence,
    val at: Long,
    val sync: ListSync? = null,
    val confirmedAt: Long? = null,
    val minutes: Double? = null,
    val ignored: Boolean = false,
    val mal: ListSync? = null,
    val proof: Reason? = null,
    val percent: Int? = null,
)

fun Verdict.episodeOrNull(): Episode? = when (this) {
    is Verdict.Sure -> episode
    is Verdict.Proposed -> episode
    is Verdict.Unknown -> episode
}

fun Verdict.seriesOrNull(): String? = when (this) {
    is Verdict.Sure -> series
    is Verdict.Proposed -> series
    is Verdict.Unknown -> null
}

fun Verdict.confidence(): Confidence = when (this) {
    is Verdict.Sure -> Confidence.SURE
    is Verdict.Proposed -> Confidence.TO_CONFIRM
    is Verdict.Unknown -> Confidence.UNKNOWN
}

/** Même titre, ou même numéro quand la plateforme n'a pas donné de titre ; jamais deux saisons différentes (« Épisode 1 »), ni un film et un épisode. */
internal fun Episode.isSameViewing(other: Episode?): Boolean = when {
    other == null || film != other.film || (season != null && other.season != null && season != other.season) -> false
    title != null && other.title != null -> sameText(title, other.title) && (number == null || other.number == null || number == other.number)
    else -> number != null && number == other.number
}

/** Ajoute un épisode terminé, le plus récent en tête. Le même visionnage mieux connu remplace l'ancien, jamais l'inverse. */
fun List<Watched>.record(new: Watched): List<Watched> {
    val at = indexOfFirst { it.isSameAs(new) }
    if (at < 0) return (listOf(new) + this).take(MAX_ENTRIES)
    if (this[at].confidence >= new.confidence) return this
    return toMutableList().also { it[at] = new.copy(at = this[at].at, sync = this[at].sync, mal = this[at].mal, confirmedAt = this[at].confirmedAt, ignored = this[at].ignored, minutes = new.minutes ?: this[at].minutes, percent = this[at].percent ?: new.percent) }
}

/** Passe à « reconnu » un épisode déjà terminé, prouvé après coup. Ne l'ajoute pas s'il n'a pas été vu jusqu'au bout. */
fun List<Watched>.confirm(platform: Platform, proof: Verdict.Sure, now: Long): List<Watched> {
    val new = Watched(platform, proof.series, proof.episode, Confidence.SURE, now, proof = proof.reason)
    return if (any { it.isSameAs(new) }) record(new) else this
}

private fun Watched.isSameAs(other: Watched): Boolean =
    platform == other.platform && other.at - at in 0..SAME_VIEWING_MS && episode.isSameViewing(other.episode) &&
        (series == null || other.series == null || sameText(series, other.series))
