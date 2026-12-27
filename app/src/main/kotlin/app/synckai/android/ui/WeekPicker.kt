package app.synckai.android.ui

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.calendarOf
import app.synckai.android.core.list.monthOf
import app.synckai.android.core.list.weekOf
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** Date dans l'ordre de la langue : « décembre 2026 », mais « 2026年12月 ». */
@Composable
fun dateFormatter(skeleton: String): DateTimeFormatter = LocalConfiguration.current.locales[0].let { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(it, skeleton), it) }

@Composable
fun formatter(pattern: String): DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, LocalConfiguration.current.locales[0])

/** « 21–27 décembre » ; mois abrégés à cheval sur deux mois. */
@Composable
private fun weekText(week: List<LocalDate>): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(week, locale) {
        // Sans l'année, qu'Android ajoute en fin d'année et qui ne tient pas
        if (week.first().month != week.last().month) {
            val day = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
            return@remember "${week.first().format(day)} – ${week.last().format(day)}"
        }
        // À midi : aucun changement d'heure ne change le jour
        val (from, to) = listOf(week.first(), week.last()).map { it.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
        DateIntervalFormat.getInstance("dMMMM", locale).format(DateInterval(from, to))
    }
}

/** ‹ [dates] ›, et « Aujourd'hui » quand une autre semaine est affichée. Le bouton du milieu ouvre le calendrier du mois. */
@Composable
fun WeekPicker(week: List<LocalDate>, today: LocalDate, onSelect: (LocalDate) -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
    var open by remember { mutableStateOf(false) }
    Arrow(R.string.schedule_previous, 90f) { onSelect(week.first().minusDays(7)) }
    Box(Modifier.weight(1f)) {
        val label = weekText(week)
        val choose = stringResource(R.string.schedule_choose_week)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                .border(1.dp, if (open) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .clickable(onClickLabel = choose, role = Role.DropdownList) { open = true }
                .padding(horizontal = 12.dp),
            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            // Place prise par « Aujourd'hui »
            if (today in week) SmallIcon(R.drawable.ic_calendar, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).semantics { liveRegion = LiveRegionMode.Polite },
            )
            SmallIcon(R.drawable.ic_chevron_down, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Menu(open, onDismiss = { open = false }) {
            Calendar(week, today) {
                open = false
                onSelect(it)
            }
        }
    }
    Arrow(R.string.schedule_next, -90f) { onSelect(week.first().plusDays(7)) }
    if (today !in week) SecondaryButton(onClick = { onSelect(today) }, modifier = Modifier.height(32.dp)) { Text(stringResource(R.string.schedule_today), style = MaterialTheme.typography.labelMedium) }
}

/** Le chevron vers le bas, tourné. */
@Composable
private fun Arrow(label: Int, angle: Float, onClick: () -> Unit) = Box(
    Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).clickable(role = Role.Button, onClick = onClick),
    Alignment.Center,
) { Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = stringResource(label), modifier = Modifier.size(16.dp).rotate(angle)) }

/** Une ligne par semaine, toute la ligne se touche. Changer de mois ne choisit rien. */
@Composable
private fun Calendar(week: List<LocalDate>, today: LocalDate, onSelect: (LocalDate) -> Unit) = Column(Modifier.width(308.dp).padding(horizontal = 12.dp)) {
    var month by remember { mutableStateOf(monthOf(week)) }
    val firstDay = week.first().dayOfWeek
    val locale = LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Arrow(R.string.schedule_previous_month, 90f) { month = month.minusMonths(1) }
        Text(month.atDay(1).format(dateFormatter("MMMMyyyy")), style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Arrow(R.string.schedule_next_month, -90f) { month = month.plusMonths(1) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp).clearAndSetSemantics {}) {
        week.forEach {
            Text(it.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        }
    }
    calendarOf(month, firstDay).forEach { row ->
        val selected = row == week
        val label = weekText(row)
        Row(
            Modifier.fillMaxWidth().height(40.dp).padding(vertical = 2.dp).clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                .border(1.dp, if (selected) MaterialTheme.colorScheme.outline else Color.Transparent, CircleShape)
                .selectable(selected) { onSelect(row.first()) }
                .clearAndSetSemantics { contentDescription = label }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            row.forEach { day ->
                Box(Modifier.weight(1f), Alignment.Center) {
                    Box(Modifier.size(28.dp).border(1.dp, if (day == today) MaterialTheme.colorScheme.secondary else Color.Transparent, CircleShape), Alignment.Center) {
                        Text(
                            day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (day.month == month.month) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }
    }
    PlainButton(onClick = { onSelect(today) }, enabled = week != weekOf(today, firstDay), modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.schedule_this_week)) }
}
