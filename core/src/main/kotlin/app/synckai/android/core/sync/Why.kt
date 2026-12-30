package app.synckai.android.core.sync

import app.synckai.android.core.model.Reason
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.core.tracking.Watched

/** Ce que vaut un détail de « Pourquoi ? ». `UNKNOWN` : pas gardé, l'épisode date d'une version plus ancienne. */
enum class Proof { CHECKED, DOUBTFUL, MISSING, UNKNOWN }

/** `CONFIRMED` : la personne l'a demandé elle-même. */
enum class Conclusion { SURE, DOUBT, CONFIRMED, UNFINISHED }

/** `doubt` : celui de sa carte « À vérifier ». */
fun Watched.conclusion(doubt: Doubt?, finished: Boolean): Conclusion = when {
    !finished -> Conclusion.UNFINISHED
    doubt == null && confirmedAt != null -> Conclusion.CONFIRMED
    // Vu avant la connexion ou pendant une pause : il attend un accord, mais rien n'est incertain
    confidence != Confidence.SURE || (doubt != null && doubt != Doubt.OLD && doubt != Doubt.MANUAL) -> Conclusion.DOUBT
    else -> Conclusion.SURE
}

fun Watched.seriesProof(): Proof = when {
    series == null -> Proof.MISSING
    proof == null -> Proof.UNKNOWN
    confidence == Confidence.SURE || proof == Reason.RESUME_BUTTON || proof == Reason.FINISHED_BUTTON -> Proof.CHECKED
    else -> Proof.DOUBTFUL
}

fun Watched.numberProof(): Proof = when {
    episode.number == null -> Proof.MISSING
    proof == null -> Proof.UNKNOWN
    // Netflix annonce le numéro dans tous les cas : seule la série lui manque
    confidence == Confidence.SURE || proof == Reason.NO_SERIES || proof == Reason.NEXT_NUMBER || proof == Reason.SERIES_PAGE -> Proof.CHECKED
    else -> Proof.DOUBTFUL
}

/** Dernier épisode écrit dans la liste depuis la connexion (`since`) à ce compte. */
fun List<Watched>.lastSent(since: Long): Long? = mapNotNull { watched ->
    watched.sync?.takeIf { it.result == SyncResult.SAVED }?.let { it.at ?: maxOf(watched.at, watched.confirmedAt ?: 0) }
}.filter { it >= since }.maxOrNull()
