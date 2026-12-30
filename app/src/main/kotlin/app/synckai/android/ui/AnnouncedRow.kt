package app.synckai.android.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import android.content.res.Resources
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.Upcoming
import app.synckai.android.service.AnnouncedState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Suite annoncée (« + À regarder », masquer), ou série à venir de la liste avec son statut. */
@Composable
fun AnnouncedRow(item: Announced, state: AnnouncedState, onOpen: (String) -> Unit, onAdd: (Announced) -> Unit, onHide: (Announced) -> Unit) {
    val anime = item.anime
    val failed = anime.id in state.notAdded
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(if (isOpen(anime.id)) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium).clickable(role = Role.Button) { onOpen(aniListPage(anime.id)) }.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallCover(anime.cover, anime = anime.id, title = anime.title)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                anime.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val dated = anime.airing || anime.year != null || anime.seasonYear != null
                Box(Modifier.size(6.dp).background(if (dated) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                Text("${LocalResources.current.releaseText(anime)} · ${formatText(anime.format)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item.status?.let {
                Text(stringResource(R.string.announced_listed, stringResource(it.label)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            if (item.status == null && !state.canAdd(item)) Text(stringResource(R.string.announced_no_mal), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (failed) Text(stringResource(R.string.announced_not_added), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
        }
        if (item.status == null) RowActions {
            if (state.canAdd(item)) AddButton(item, state, onAdd = onAdd)
            RowButton(R.drawable.ic_close, stringResource(R.string.announced_hide, anime.title), true) { onHide(item) }
        }
    }
}

/** « + À regarder », ou « Réessayer » après un échec. */
@Composable
fun AddButton(item: Announced, state: AnnouncedState, modifier: Modifier = Modifier, onAdd: (Announced) -> Unit) {
    val label = stringResource(R.string.announced_add_label, item.anime.title)
    SecondaryButton(onClick = { onAdd(item) }, enabled = item.anime.id !in state.busy, modifier = modifier.height(32.dp).semantics { contentDescription = label }) {
        Text(stringResource(if (item.anime.id in state.notAdded) R.string.action_retry else R.string.announced_add), style = MaterialTheme.typography.labelMedium)
    }
}

/** Date de sortie à la précision connue. */
fun Resources.releaseText(anime: Upcoming): String {
    val (year, month) = anime.year to anime.month
    return when {
        anime.airing -> getString(R.string.announced_airing)
        year != null && month != null && month in 1..12 -> {
            dateText(PartialDate(year, month, anime.day))
        }
        anime.seasonYear != null -> this.periodText(anime.season, anime.seasonYear)
        else -> this.periodText(null, year)
    }
}

@Composable
fun periodText(season: AnimeSeason?, year: Int?): String = LocalResources.current.periodText(season, year)

/** « Hiver 2027 », « 2027 », « Date à venir ». */
private fun Resources.periodText(season: AnimeSeason?, year: Int?): String = when {
    year == null -> getString(R.string.announced_no_date)
    season == null -> year.toString()
    else -> getString(
        when (season) {
            AnimeSeason.WINTER -> R.string.season_winter
            AnimeSeason.SPRING -> R.string.season_spring
            AnimeSeason.SUMMER -> R.string.season_summer
            AnimeSeason.FALL -> R.string.season_fall
        },
        year,
    )
}

/** « 9 oct. 2026 », « octobre 2026 » ou « 2026 ». */
fun Resources.dateText(date: PartialDate): String {
    val month = date.month ?: return date.year.toString()
    val locale = configuration.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, if (date.day == null) "MMMMyyyy" else "dMMMyyyy")
    // Une date impossible ne ferme pas l'écran
    return LocalDate.of(date.year, month, 1).plusDays((date.day ?: 1) - 1L).format(DateTimeFormatter.ofPattern(pattern, locale))
}
