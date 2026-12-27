package app.synckai.android.core.profile

import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.Watched
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class HistoryPeriod { WEEK, MONTH, YEAR, ALL }

/** Épisodes synchronisés un jour, ou un mois (`start` : son premier jour). */
data class HistoryBar(val start: LocalDate, val episodes: Int, val minutes: Double)

/** `byDay` : une barre par jour, sinon par mois. `since` : l'historique commence après le début de la période. */
data class SyncHistory(val bars: List<HistoryBar>, val byDay: Boolean, val since: LocalDate?) {
    val episodes get() = bars.sumOf { it.episodes }
    val minutes get() = bars.sumOf { it.minutes }
}

/** « Activité de SyncKai » de l'extension : ce que SyncKai a écrit dans la liste, d'après l'historique du téléphone. */
// shortcut: l'historique garde 200 épisodes (`since` le montre), à agrandir si quelqu'un en voit plus en un an
fun List<Watched>.syncHistory(period: HistoryPeriod, today: LocalDate, zone: ZoneId): SyncHistory {
    val days = filter { it.sync?.result == SyncResult.SAVED }.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
    val first = days.keys.minOrNull()
    val byDay = period == HistoryPeriod.WEEK || period == HistoryPeriod.MONTH
    fun months(count: Int) = List(count) { today.withDayOfMonth(1).minusMonths(count - 1L - it) }
    val starts = when (period) {
        HistoryPeriod.WEEK -> List(7) { today.minusDays(6L - it) }
        HistoryPeriod.MONTH -> List(30) { today.minusDays(29L - it) }
        HistoryPeriod.YEAR -> months(12)
        HistoryPeriod.ALL -> first?.let { months(ChronoUnit.MONTHS.between(YearMonth.from(it), YearMonth.from(today)).toInt() + 1) }.orEmpty()
    }
    val groups = if (byDay) days else days.entries.groupBy({ it.key.withDayOfMonth(1) }, { it.value }).mapValues { it.value.flatten() }
    val bars = starts.map { start -> groups[start].orEmpty().let { seen -> HistoryBar(start, seen.size, seen.sumOf { it.minutes ?: 0.0 }) } }
    val since = when {
        first == null -> today
        period == HistoryPeriod.ALL -> null
        else -> first.takeIf { it > starts.first() }
    }
    return SyncHistory(bars, byDay, since)
}
