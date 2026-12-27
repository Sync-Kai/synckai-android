package app.synckai.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.ReleaseState
import app.synckai.android.core.list.ScheduleDay
import app.synckai.android.core.list.ScheduledEpisode
import app.synckai.android.data.Account
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** `days` : les 7 jours de la semaine, vide sans série en cours, `null` tant que rien n'est lu. */
@Composable
fun ScheduleScreen(days: List<ScheduleDay>?, today: LocalDate, failed: Boolean, account: Account, onRetry: () -> Unit, onOpen: (String) -> Unit, onSignIn: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.nav_schedule)) }
        if (!account.connected) {
            item { AccountPanel(account, onSignIn) }
            return@LazyColumn
        }
        if (failed) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint(stringResource(R.string.schedule_failed))
                    SecondaryButton(onClick = onRetry) { Text(stringResource(R.string.schedule_retry)) }
                }
            }
        }
        if (days == null) {
            if (!failed) item { Hint(stringResource(R.string.schedule_loading)) }
            return@LazyColumn
        }
        if (days.all { it.episodes.isEmpty() }) {
            item { Panel { Hint(stringResource(R.string.schedule_empty)) } }
            return@LazyColumn
        }
        // Un jour choisi la semaine passée n'est plus proposé
        val day = days.find { it.date == chosen } ?: days.find { it.date == today } ?: days.first()
        item { WeekRow(days, day.date, today) { chosen = it } }
        item { DayHeading(day.date, today) }
        item {
            if (day.episodes.isEmpty()) Panel { Hint(stringResource(R.string.schedule_day_none)) }
            else RowCard(day.episodes, ScheduledEpisode::id) { EpisodeRow(it, onOpen) }
        }
        item { Hint(stringResource(R.string.schedule_note)) }
    }
}

@Composable
private fun formatter(pattern: String) = DateTimeFormatter.ofPattern(pattern, LocalConfiguration.current.locales[0])

/** Les 7 jours, avec leur nombre d'épisodes. La sélection est neutre et aujourd'hui cerclé de lavande, comme dans l'extension. */
@Composable
private fun WeekRow(days: List<ScheduleDay>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) =
    Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.spacedBy(4.dp)) {
        days.forEach { DayCell(it, it.date == selected, it.date == today) { onSelect(it.date) } }
    }

@Composable
private fun RowScope.DayCell(day: ScheduleDay, selected: Boolean, today: Boolean, onClick: () -> Unit) {
    val count = day.episodes.size
    val episodes = if (count == 0) stringResource(R.string.schedule_day_none) else pluralStringResource(R.plurals.entry_episodes, count, count)
    val spoken = "${day.date.format(formatter("EEEE d MMMM"))}, $episodes"
    val color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .weight(1f)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .border(BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.outline else Color.Transparent), shape)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = spoken },
        Alignment.Center,
    ) {
        Column(Modifier.padding(vertical = 6.dp).clearAndSetSemantics {}, Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
            Text(day.date.format(formatter("EEE")), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
            Box(Modifier.size(30.dp).border(1.dp, if (today) MaterialTheme.colorScheme.secondary else Color.Transparent, CircleShape), Alignment.Center) {
                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
            }
            Box(Modifier.heightIn(min = 18.dp), Alignment.Center) {
                if (count > 0) {
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.background(MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(horizontal = 7.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

/** « Samedi 26 », et « Aujourd'hui » dans une pastille. */
@Composable
private fun DayHeading(date: LocalDate, today: LocalDate) = Row(Modifier.semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Text(date.format(formatter("EEEE d")).replaceFirstChar { it.titlecase() }, style = MaterialTheme.typography.titleMedium)
    if (date == today) {
        Text(
            stringResource(R.string.schedule_today),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun EpisodeRow(item: ScheduledEpisode, onOpen: (String) -> Unit) = Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    val seen = item.state == ReleaseState.SEEN
    // Décorative : le titre est écrit à côté
    AsyncImage(
        model = item.series.cover,
        contentDescription = null,
        modifier = Modifier.size(32.dp, 44.dp).alpha(if (seen) 0.5f else 1f).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Crop,
    )
    Column(Modifier.weight(1f).padding(start = 12.dp), Arrangement.spacedBy(2.dp)) {
        val color = if (seen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        Row {
            // Le numéro reste entier : c'est le titre qui se tronque
            Text(item.series.title, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Text(" · " + stringResource(R.string.series_progress, item.episode), style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
        }
        TimeLine(item)
    }
    item.series.links.firstOrNull()?.let { PlatformButton(item.series, it) { onOpen(it.url) } }
}

/** « ● À venir · 18:00 Crunchyroll · Japon 17:00 » : l'heure japonaise, la moins utile, se tronque en premier. */
@Composable
private fun TimeLine(item: ScheduledEpisode) = Row(Modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    val (label, color) = when (item.state) {
        ReleaseState.SEEN -> R.string.schedule_seen to Palette.Mint
        ReleaseState.OUT -> R.string.schedule_out to Palette.Mint
        ReleaseState.UPCOMING -> R.string.airing_upcoming to Palette.Lavender
    }
    val state = stringResource(label)
    val clock = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0])
    val weekday = formatter("EEE")
    val japan = stringResource(R.string.schedule_japan, item.japan.format(clock))
    val strong = SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.ExtraBold)
    Box(Modifier.size(6.dp).background(color, CircleShape))
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.ExtraBold)) { append(state) }
            append(" · ")
            val estimate = item.estimate
            if (estimate == null) {
                withStyle(strong) { append(japan) }
            } else {
                withStyle(strong) {
                    // Sortie un autre jour que la diffusion : « dim. 00:30 »
                    if (estimate.toLocalDate() != item.japan.toLocalDate()) append(estimate.format(weekday) + " ")
                    append(estimate.format(clock))
                }
                item.series.links.firstOrNull()?.let { append(" " + it.platform.label) }
                append(" · $japan")
            }
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
