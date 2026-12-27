package app.synckai.android.core.list

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Diffusion d'un épisode au Japon, selon AniList. `at` en ms. */
data class Release(val id: Int, val seriesId: Int, val episode: Int, val at: Long)

enum class ReleaseState { SEEN, OUT, UPCOMING }

/** Heures locales du téléphone. `estimate` : sortie estimée sur la plateforme, `null` si aucune n'est connue. */
data class ScheduledEpisode(val id: Int, val series: Series, val episode: Int, val japan: LocalDateTime, val estimate: LocalDateTime?, val state: ReleaseState)

data class ScheduleDay(val date: LocalDate, val episodes: List<ScheduledEpisode>)

/** Délai par défaut de l'extension entre la diffusion japonaise et la plateforme (`shared/settings.ts` › `platformOffsets`). */
private const val PLATFORM_DELAY_MS = 60 * 60_000L

fun weekOf(date: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
    val start = date.with(TemporalAdjusters.previousOrSame(firstDay))
    return List(7) { start.plusDays(it.toLong()) }
}

/** Sorties des séries suivies, jour par jour : mêmes règles que l'extension (`shared/agenda.ts`), le jour est celui de la diffusion japonaise. */
fun List<Release>.byDay(week: List<LocalDate>, series: List<Series>, now: Long, zone: ZoneId): List<ScheduleDay> {
    val followed = series.associateBy { it.id }
    val episodes = distinctBy { it.id }.sortedWith(compareBy(Release::at, Release::seriesId, Release::episode)).mapNotNull { release ->
        followed[release.seriesId]?.let { release.scheduled(it, now, zone) }
    }.groupBy { it.japan.toLocalDate() }
    return week.map { ScheduleDay(it, episodes[it].orEmpty()) }
}

private fun Release.scheduled(series: Series, now: Long, zone: ZoneId): ScheduledEpisode {
    val estimate = if (series.links.isEmpty()) null else at + PLATFORM_DELAY_MS
    val state = when {
        series.progress >= episode -> ReleaseState.SEEN
        (estimate ?: at) <= now -> ReleaseState.OUT
        else -> ReleaseState.UPCOMING
    }
    return ScheduledEpisode(id, series, episode, at.local(zone), estimate?.local(zone), state)
}

private fun Long.local(zone: ZoneId) = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone)
