package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.ScheduledEpisode
import coil3.compose.AsyncImage
import java.time.LocalDate

private val ROW = 220.dp

/** Une seule sortie : elle prend la page. */
private val WHOLE_PAGE = 440.dp
private val GAP = 8.dp

/** De combien la diagonale penche. */
private val SLANT = 28.dp

/** Les visages sont en haut des affiches. */
private val FACES = BiasAlignment(0f, -0.5f)

/** Cinq cases ou moins par planche : une large entre deux paires, comme une page de manga. */
@Composable
fun MangaBoard(episodes: List<ScheduledEpisode>, today: LocalDate, onOpen: (ScheduledEpisode) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
    mangaRows(episodes).forEachIndexed { index, row ->
        val first = row.first()
        if (row.size == 1) Panel(first, today, Modifier.fillMaxWidth().height(if (episodes.size == 1) WHOLE_PAGE else ROW), RectangleShape, 0.dp, end = false) { onOpen(first) }
        else BoxWithConstraints(Modifier.fillMaxWidth().height(ROW)) {
            // Les deux cases se chevauchent de la largeur de la diagonale, moins la gouttière
            val width = (maxWidth + SLANT - GAP) / 2
            val falling = index % 2 == 0
            Panel(first, today, Modifier.width(width).height(ROW), slanted(falling, end = false), SLANT, end = false) { onOpen(first) }
            Panel(row.last(), today, Modifier.align(Alignment.TopEnd).width(width).height(ROW), slanted(falling, end = true), SLANT, end = true) { onOpen(row.last()) }
        }
    }
}

/** 1 ; 1, 1 ; 1, 2 ; 2, 2 ; 2, 1, 2. */
internal fun <T> mangaRows(items: List<T>): List<List<T>> = when (items.size) {
    0, 1, 2 -> items.map(::listOf)
    3 -> listOf(items.take(1), items.drop(1))
    4 -> items.chunked(2)
    else -> listOf(items.take(2), items.subList(2, 3), items.subList(3, 5))
}

/** `falling` : la diagonale part à droite en haut et revient à gauche en bas. `end` : la case de droite. */
@Composable
private fun slanted(falling: Boolean, end: Boolean): Shape {
    val slant = with(LocalDensity.current) { SLANT.toPx() }
    return remember(slant, falling, end) {
        GenericShape { size, _ ->
            val top = if (end == falling) slant else 0f
            val bottom = slant - top
            moveTo(if (end) top else 0f, 0f)
            lineTo(if (end) size.width else size.width - top, 0f)
            lineTo(if (end) size.width else size.width - bottom, size.height)
            lineTo(if (end) bottom else 0f, size.height)
            close()
        }
    }
}

@Composable
private fun Panel(item: ScheduledEpisode, today: LocalDate, modifier: Modifier, shape: Shape, slant: Dp, end: Boolean, onOpen: () -> Unit) = Box(
    modifier.perch(item.series.id, item.series.cover, color = item.series.color, title = item.series.title).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button, onClick = onOpen).border(3.dp, MaterialTheme.colorScheme.onSurface, shape),
    if (end) Alignment.BottomEnd else Alignment.BottomStart,
) {
    AsyncImage(item.series.cover, null, Modifier.fillMaxSize(), alignment = FACES, contentScale = ContentScale.Crop)
    // Du côté droit de la case, où la diagonale ne la coupe pas
    Column(
        Modifier.padding(start = if (end) slant + 12.dp else 12.dp, end = if (end) 12.dp else slant + 12.dp, bottom = 12.dp).widthIn(max = 280.dp)
            .background(MaterialTheme.colorScheme.onSurface, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(item.series.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.background, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val at = item.estimate ?: item.japan
        val day = if (at.toLocalDate() == today) stringResource(R.string.schedule_today) else at.format(formatter("EEE")).replaceFirstChar { it.titlecase() }
        Text("$day ${at.format(clock())} · " + stringResource(R.string.series_progress, item.episode), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.background)
    }
}
