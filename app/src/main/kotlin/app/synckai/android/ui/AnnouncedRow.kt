package app.synckai.android.ui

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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.Upcoming
import app.synckai.android.service.AnnouncedState
import java.time.LocalDate

/** Suite annoncée (« + À regarder », masquer), ou série à venir de la liste avec son statut. */
@Composable
fun AnnouncedRow(item: Announced, state: AnnouncedState, onOpen: (String) -> Unit, onAdd: (Announced) -> Unit, onHide: (Announced) -> Unit) {
    val anime = item.anime
    val failed = anime.id in state.notAdded
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium).padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallCover(anime.cover)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                anime.title,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onOpen("https://anilist.co/anime/${anime.id}") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val dated = anime.airing || anime.year != null || anime.seasonYear != null
                Box(Modifier.size(6.dp).background(if (dated) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
                Text("${dateText(anime)} · ${formatText(anime.format)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item.status?.let {
                Text(stringResource(R.string.announced_listed, stringResource(it.label)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            if (failed) Text(stringResource(R.string.announced_not_added), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
        }
        if (item.status == null) {
            val label = stringResource(R.string.announced_add_label, anime.title)
            SecondaryButton(onClick = { onAdd(item) }, enabled = anime.id !in state.busy, modifier = Modifier.height(32.dp).semantics { contentDescription = label }) {
                Text(stringResource(if (failed) R.string.action_retry else R.string.announced_add), style = MaterialTheme.typography.labelMedium)
            }
            RowButton(R.drawable.ic_close, stringResource(R.string.announced_hide, anime.title), true) { onHide(item) }
        }
    }
}

/** Date de sortie à la précision connue. */
@Composable
private fun dateText(anime: Upcoming): String {
    val locale = LocalConfiguration.current.locales[0]
    val (year, month) = anime.year to anime.month
    return when {
        anime.airing -> stringResource(R.string.announced_airing)
        year != null && month != null && month in 1..12 -> {
            val pattern = DateFormat.getBestDateTimePattern(locale, if (anime.day == null) "MMMMyyyy" else "dMMMyyyy")
            // Une date impossible ne ferme pas l'écran
            LocalDate.of(year, month, 1).plusDays((anime.day ?: 1) - 1L).format(formatter(pattern))
        }
        anime.seasonYear != null -> periodText(anime.season, anime.seasonYear)
        else -> periodText(null, year)
    }
}

/** « Hiver 2027 », « 2027 », « Date à venir ». */
@Composable
fun periodText(season: AnimeSeason?, year: Int?): String = when {
    year == null -> stringResource(R.string.announced_no_date)
    season == null -> year.toString()
    else -> stringResource(
        when (season) {
            AnimeSeason.WINTER -> R.string.season_winter
            AnimeSeason.SPRING -> R.string.season_spring
            AnimeSeason.SUMMER -> R.string.season_summer
            AnimeSeason.FALL -> R.string.season_fall
        },
        year,
    )
}
