package app.synckai.android.core.tracking

import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

const val PULSE_DAYS = 14

/** Une ou deux fois, ce peut être un film ou une lecture sans anime. */
private const val LOST_AFTER = 3
private const val MISS_MS = 5 * 60_000L

/** Au-delà, sans doute un film : seule sa page le fait reconnaître. */
private const val FILM_MS = 60 * 60_000L

/** Ce que Kai a vu d'une plateforme en deux semaines, sans aucun titre. `seen` : dernier épisode reconnu de chaque jour ; `missed` : lectures sans épisode reconnu, depuis. */
@Serializable
data class Pulse(val seen: List<Long> = emptyList(), val missed: List<Long> = emptyList()) {
    val seenAt: Long? get() = seen.maxOrNull()
    val lost: Boolean get() = missed.size >= LOST_AFTER

    fun seen(at: Long, zone: ZoneId) = Pulse(seen.filter { day(it, zone) != day(at, zone) } + at).recent(at, zone)

    fun missed(at: Long, zone: ZoneId) = copy(missed = missed + at).recent(at, zone)

    fun recent(now: Long, zone: ZoneId): Pulse {
        val first = day(now, zone).minusDays(PULSE_DAYS - 1L)
        return Pulse(seen.filter { day(it, zone) >= first }, missed.filter { day(it, zone) >= first })
    }

    /** Complété par les épisodes terminés : ils datent d'avant ce suivi. */
    fun with(history: List<Watched>, platform: Platform, now: Long, zone: ZoneId) =
        copy(seen = seen + history.filter { it.platform == platform && it.series != null }.map { it.at }).recent(now, zone)

    /** Jours où un épisode a été reconnu, aujourd'hui à la fin. */
    fun beats(now: Long, zone: ZoneId): List<Boolean> {
        val days = seen.mapTo(HashSet()) { day(it, zone) }
        return (PULSE_DAYS - 1L downTo 0).map { day(now, zone).minusDays(it) in days }
    }
}

private fun day(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

/** Repère une lecture qui dure sans qu'aucune série soit reconnue. Une par plateforme, sur une horloge monotone. */
class MissMeter {
    private var episode: Episode? = null
    private var playedMs = 0L
    private var since: Long? = null
    private var counted = false

    /** `true` une seule fois par lecture. Rien ne prévient au bout des cinq minutes : c'est l'évènement suivant qui les constate. */
    fun update(now: NowPlaying?, at: Long): Boolean {
        since?.let { playedMs += at - it }
        val missed = !counted && playedMs >= MISS_MS
        if (missed) counted = true
        val blind = now != null && now.verdict.seriesOrNull() == null
        val shown = now?.verdict?.episodeOrNull()
        if (!blind || shown != episode) {
            playedMs = 0
            counted = false
        }
        episode = shown
        since = at.takeIf { blind && now.playing && (now.durationMs ?: 0) < FILM_MS }
        return missed
    }
}
