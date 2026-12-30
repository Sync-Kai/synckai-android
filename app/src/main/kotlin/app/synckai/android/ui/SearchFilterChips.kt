package app.synckai.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimeSeason
import app.synckai.android.core.list.FIRST_YEAR
import app.synckai.android.core.list.SEARCH_FORMATS
import app.synckai.android.core.list.GENRES
import app.synckai.android.core.list.SearchFilters
import app.synckai.android.core.list.SearchSort
import app.synckai.android.R

/** Un bouton par filtre, avec son choix ; `year` : l'année en cours ; `offered` : les autres tags de la fiche d'où l'on vient. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchFilterChips(filters: SearchFilters, query: String, year: Int, offered: List<String>, onFilter: (SearchFilters) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    filters.tags.forEach { tag ->
        val name = tagText(tag)
        ChipShape(name, true, R.drawable.ic_close, Role.Button, stringResource(R.string.tag_remove, name)) { onFilter(filters.copy(tags = filters.tags - tag)) }
    }
    if (offered.any { it !in filters.tags }) Chip(stringResource(R.string.tag_add), null, icon = R.drawable.ic_plus) { _ ->
        offered.forEach { tag ->
            val on = tag in filters.tags
            Choice(tagText(tag), on) { onFilter(filters.copy(tags = if (on) filters.tags - tag else filters.tags + tag)) }
        }
    }
    val genres = when (filters.genres.size) {
        0 -> null
        1 -> genreText(filters.genres.single())
        else -> "${stringResource(R.string.filter_genres)} · ${filters.genres.size}"
    }
    // Plusieurs genres se choisissent à la suite : le menu reste ouvert
    Chip(stringResource(R.string.filter_genres), genres) { _ ->
        GENRES.map { it to genreText(it) }.sortedBy { it.second }.forEach { (genre, name) ->
            val on = genre in filters.genres
            Choice(name, on) { onFilter(filters.copy(genres = if (on) filters.genres - genre else filters.genres + genre)) }
        }
    }
    Choices(stringResource(R.string.filter_year), (year + 1 downTo FIRST_YEAR).toList(), filters.year, { it.toString() }) { onFilter(filters.copy(year = it)) }
    Choices(stringResource(R.string.filter_season), AnimeSeason.entries, filters.season, { stringResource(it.label) }) { onFilter(filters.copy(season = it)) }
    Choices(stringResource(R.string.filter_format), SEARCH_FORMATS, filters.format, { formatText(it) }) { onFilter(filters.copy(format = it)) }
    Choices(stringResource(R.string.filter_status), AiringStatus.entries, filters.status, { stringResource(it.label) }) { onFilter(filters.copy(status = it)) }
    // La pertinence compare les titres aux mots cherchés
    val sorts = SearchSort.entries.filter { it != SearchSort.MATCH || query.isNotBlank() }
    val sort = filters.sortFor(query)
    Chip(stringResource(R.string.series_sort), stringResource(sort.label), active = filters.sort != SearchSort.MATCH) { close ->
        sorts.forEach {
            Choice(stringResource(it.label), it == sort) {
                close()
                onFilter(filters.copy(sort = it))
            }
        }
    }
    if (filters != SearchFilters()) PlainButton(onClick = { onFilter(SearchFilters()) }) { Text(stringResource(R.string.filter_clear)) }
}

/** Un seul choix, « Tout » en tête. */
@Composable
private fun <T : Any> Choices(name: String, all: List<T>, chosen: T?, text: @Composable (T) -> String, onChoose: (T?) -> Unit) = Chip(name, chosen?.let { text(it) }) { close ->
    (listOf(null) + all).forEach { choice ->
        Choice(choice?.let { text(it) } ?: stringResource(R.string.filter_any), choice == chosen) {
            close()
            onChoose(choice)
        }
    }
}

/** `value` : le choix fait, `null` sans filtre. `content` reçoit de quoi fermer le menu. */
@Composable
private fun Chip(name: String, value: String?, active: Boolean = value != null, @DrawableRes icon: Int = R.drawable.ic_chevron_down, content: @Composable (close: () -> Unit) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    ChipShape(value ?: name, active, icon, Role.DropdownList, name) { open = true }
    Menu(open, onDismiss = { open = false }) { content { open = false } }
}

/** `label` : ce que fait l'appui. */
@Composable
internal fun ChipShape(text: String, active: Boolean, @DrawableRes icon: Int?, role: Role, label: String, onClick: () -> Unit) {
    val color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.heightIn(min = 36.dp).clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .border(1.dp, if (active) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(role = role, onClickLabel = label, onClick = onClick).padding(horizontal = 12.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
        if (icon != null) SmallIcon(icon, null, 12.dp, color)
    }
}

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) = Box(Modifier.semantics { selected = on }) {
    MenuItem(text, trailing = if (on) ({ SmallIcon(R.drawable.ic_check, null, 16.dp, MaterialTheme.colorScheme.secondary) }) else null, onClick = onClick)
}

private val AnimeSeason.label
    get() = when (this) {
        AnimeSeason.WINTER -> R.string.filter_winter
        AnimeSeason.SPRING -> R.string.filter_spring
        AnimeSeason.SUMMER -> R.string.filter_summer
        AnimeSeason.FALL -> R.string.filter_fall
    }

private val AiringStatus.label
    get() = when (this) {
        AiringStatus.RELEASING -> R.string.airing_releasing
        AiringStatus.FINISHED -> R.string.filter_finished
        AiringStatus.NOT_YET_RELEASED -> R.string.airing_upcoming
        AiringStatus.HIATUS -> R.string.airing_hiatus
        AiringStatus.CANCELLED -> R.string.airing_cancelled
    }

private val SearchSort.label
    get() = when (this) {
        SearchSort.MATCH -> R.string.sort_match
        SearchSort.POPULAR -> R.string.sort_popular
        SearchSort.SCORE -> R.string.sort_score
        SearchSort.TRENDING -> R.string.sort_trending
        SearchSort.NEWEST -> R.string.sort_newest
        SearchSort.TITLE -> R.string.series_sort_title
    }
