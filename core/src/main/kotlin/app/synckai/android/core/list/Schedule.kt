package app.synckai.android.core.list

import app.synckai.android.core.model.Platform
import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Diffusion d'un épisode au Japon, selon AniList. `at` en ms. */
@Serializable
data class Release(val id: Int, val seriesId: Int, val episode: Int, val at: Long)

/** Heures locales du téléphone. `estimate` : sortie estimée sur la plateforme, `null` si aucune n'est connue ; `delay` : réglé par la personne pour cette série, en minutes ; `usual` : celui de sa plateforme. */
data class ScheduledEpisode(val id: Int, val series: Series, val episode: Int, val japan: LocalDateTime, val estimate: LocalDateTime?, val delay: Int?, val usual: Int = DEFAULT_DELAY) {
    val seen get() = series.progress >= episode
}

data class ScheduleDay(val date: LocalDate, val episodes: List<ScheduledEpisode>)

/** Pas des boutons −/+ du délai d'une plateforme. */
const val DELAY_STEP = 15

/** Délais réglés par la personne, en minutes : `series` par fiche AniList, prioritaire sur `platforms`. */
data class Delays(val series: Map<Int, Int> = emptyMap(), val platforms: Map<Platform, Int> = emptyMap())

/** Délai par défaut de l'extension entre la diffusion japonaise et la plateforme, en minutes (`shared/settings.ts` › `platformOffsets`). */
const val DEFAULT_DELAY = 60

/** D'un jour avant à une semaine après la diffusion japonaise, comme l'extension. */
val DELAYS = -1440..10_080

/** Lignes du calendrier : toujours six, sa hauteur ne change pas d'un mois à l'autre. */
private const val CALENDAR_WEEKS = 6

/** Les sept jours de la semaine de `date`. */
fun weekOf(date: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
    val first = date.with(TemporalAdjusters.previousOrSame(firstDay))
    return List(7) { first.plusDays(it.toLong()) }
}

/** Mois montré pour une semaine : celui de son milieu. */
fun monthOf(week: List<LocalDate>): YearMonth = YearMonth.from(week[3])

fun calendarOf(month: YearMonth, firstDay: DayOfWeek): List<List<LocalDate>> = List(CALENDAR_WEEKS) { weekOf(month.atDay(1).plusWeeks(it.toLong()), firstDay) }

/** Sorties des séries suivies, jour par jour : mêmes règles que l'extension (`shared/agenda.ts`), le jour est celui de la diffusion japonaise. */
fun List<Release>.byDay(week: List<LocalDate>, series: List<Series>, delays: Delays, zone: ZoneId): List<ScheduleDay> {
    val followed = series.associateBy { it.id }
    val episodes = distinctBy { it.id }.sortedWith(compareBy(Release::at, Release::seriesId, Release::episode)).mapNotNull { release ->
        followed[release.seriesId]?.let { release.scheduled(it, delays, zone) }
    }.groupBy { it.japan.toLocalDate() }
    return week.map { ScheduleDay(it, episodes[it].orEmpty()) }
}

/** Cases d'une planche de manga : au-delà, elles deviennent illisibles. */
const val PANELS = 5

/** Sorties de la planche : les premières à voir, ou les premières tout court d'une semaine toute vue. */
fun List<ScheduleDay>.panels(): List<ScheduledEpisode> {
    val all = flatMap { it.episodes }
    return all.filterNot { it.seen }.ifEmpty { all }.take(PANELS)
}

private fun Release.scheduled(series: Series, delays: Delays, zone: ZoneId): ScheduledEpisode {
    val minutes = series.delay(delays)
    return ScheduledEpisode(id, series, episode, at.local(zone), minutes?.let { (at + it * 60_000L).local(zone) }, delays.series[series.id], series.usualDelay(delays) ?: DEFAULT_DELAY)
}

/** Minutes entre la diffusion japonaise et la plateforme, `null` si aucune n'est connue. */
private fun Series.delay(delays: Delays): Int? = delays.series[id] ?: usualDelay(delays)

private fun Series.usualDelay(delays: Delays): Int? = links.firstOrNull()?.let { delays.platforms[it.platform] ?: DEFAULT_DELAY }

/** Heure de l'alerte : celle de l'Agenda, ou la diffusion japonaise sans estimation. */
internal fun Series.alertDelay(delays: Delays) = (delay(delays) ?: 0) * 60_000L

/** Diffusions japonaises à lire pour trouver les alertes tombées entre `after` et `now`. */
fun List<Series>.alertWindow(delays: Delays, after: Long, now: Long): LongRange {
    val shifts = map { it.alertDelay(delays) }.ifEmpty { listOf(0L) }
    return after - shifts.max()..now - shifts.min() + 1000
}

/** Épisode sorti que la personne n'a pas encore vu. */
data class NewEpisode(val releaseId: Int, val series: Series, val episode: Int)

/** `known` : sorties déjà annoncées. */
fun List<Release>.newEpisodes(series: List<Series>, delays: Delays, after: Long, now: Long, known: Set<Int>): List<NewEpisode> {
    val followed = series.associateBy { it.id }
    return distinctBy { it.id }.sortedBy { it.at }.mapNotNull { release ->
        followed[release.seriesId]
            ?.takeIf { release.id !in known && release.episode > it.progress && release.at + it.alertDelay(delays) in after + 1..now }
            ?.let { NewEpisode(release.id, it, release.episode) }
    }
}

private fun Long.local(zone: ZoneId) = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), zone)

/** Plateformes suivies sans lien connu, faites d'animes : la recherche s'y ouvre par une adresse, comme dans l'extension. */
fun Series.searchable(followed: Set<Platform>): List<Platform> = listOf(Platform.CRUNCHYROLL, Platform.ADN).filter { platform -> platform in followed && links.none { it.platform == platform } }

private val SEASON_SUFFIX = Regex(
    """\s+(?:\(\d{4}\)|(?:the\s+)?final\s+season|\d+(?:st|nd|rd|th)\s+(?:season|cour|part)|(?:season|part|cour|saison|staffel)\s*\d+|s\d+|ii|iii|iv|v|vi)\s*$""",
    RegexOption.IGNORE_CASE,
)
private val SUBTITLE = Regex("""\s*(?::|\s[-–]\s)""")

/** Nom de l'anime sans sous-titre ni saison : la recherche des plateformes ne les trouve pas (extension : `platforms/links.ts`). */
fun searchTitle(title: String): String {
    val whole = title.trim()
    var base = SUBTITLE.find(whole)?.range?.first?.takeIf { it >= 3 }?.let(whole::take) ?: whole
    while (true) {
        val shorter = base.replace(SEASON_SUFFIX, "").trim()
        if (shorter == base || shorter.length < 2) return base
        base = shorter
    }
}
