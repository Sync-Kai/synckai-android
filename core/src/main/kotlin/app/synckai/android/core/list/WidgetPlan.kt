package app.synckai.android.core.list

import java.time.Instant
import java.time.ZoneId

private const val HOUR_MS = 3_600_000L
private const val DAY_MS = 24 * HOUR_MS

/** Jours montrés par le grand widget. */
private const val WEEK = 7L

/** Diffusions à lire autour de maintenant : de quoi trouver les sorties d'hier, et celles de la semaine quel que soit leur délai. */
const val WIDGET_BEFORE_MS = 2 * DAY_MS
const val WIDGET_AFTER_MS = (WEEK + 1) * DAY_MS

/** Une série du widget. `at` : heure de sortie, celle de l'Agenda ; `toSee` : épisodes à rattraper, 0 pour une sortie. */
data class WidgetCard(val series: Series, val episode: Int, val at: Long, val out: Boolean = false, val toSee: Int = 0) {
    /** Dans l'heure qui vient. */
    fun soon(now: Long) = toSee == 0 && at - now in 1..HOUR_MS
}

/**
 * Ce que montrent les widgets. `today` : ce qui vient de sortir, puis ce qui sort dans la journée ; `others` : les séries à
 * rattraper, puis les sorties suivantes ; `week` : toutes les sorties de la semaine. `changesAt` : quand l'affichage change tout seul.
 */
data class WidgetPlan(val today: List<WidgetCard>, val others: List<WidgetCard>, val week: List<WidgetCard>, val changesAt: Long) {
    val next: WidgetCard? get() = week.firstOrNull { !it.out }
}

fun List<Release>.widgetPlan(series: List<Series>, delays: Delays, now: Long, zone: ZoneId): WidgetPlan {
    val followed = series.associateBy { it.id }
    fun day(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today = day(now)
    val cards = distinctBy { it.id }.mapNotNull { release ->
        followed[release.seriesId]?.takeIf { release.episode > it.progress }?.let {
            val at = release.at + it.alertDelay(delays)
            WidgetCard(it, release.episode, at, out = at <= now)
        }
    }.sortedWith(compareBy(WidgetCard::at, { it.series.id }, WidgetCard::episode))
    val (out, coming) = cards.partition { it.out }
    // Deux épisodes sortis ensemble : le premier à voir
    val new = out.filter { now - it.at < DAY_MS }.map { it.series }.distinct().map { s -> out.last { it.series == s }.copy(episode = s.progress + 1) }.sortedByDescending { it.at }
    val (tonight, later) = coming.distinctBy { it.series.id }.partition { day(it.at) == today }
    val current = (new + tonight).distinctBy { it.series.id }
    // Diffusé au Japon mais pas encore sur la plateforme : pas encore à voir
    val pending = filter { it.at <= now }.map { it.seriesId to it.episode }.toSet() - out.map { it.series.id to it.episode }.toSet()
    val catchUp = series.mapNotNull { s ->
        val count = (s.toCatchUp(now) ?: 0) - pending.count { (id, episode) -> id == s.id && episode > s.progress }
        if (count > 0) WidgetCard(s, s.progress + 1, 0, out = true, toSee = count) else null
    }.sortedByDescending { it.series.updatedAt }
    val shown = current.mapTo(HashSet()) { it.series.id }
    val midnight = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    return WidgetPlan(
        today = current,
        others = (catchUp + later).distinctBy { it.series.id }.filter { it.series.id !in shown },
        week = cards.filter { day(it.at) in today..<today.plusDays(WEEK) },
        changesAt = (coming.flatMap { listOf(it.at - HOUR_MS, it.at) }.filter { it > now } + midnight).min(),
    )
}
