package app.synckai.android.ui

import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.profile.Constellation
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.core.profile.sky
import app.synckai.android.ui.theme.NIGHT
import app.synckai.android.ui.theme.colors
import kotlin.random.Random
import kotlinx.coroutines.launch

private val DUSK = listOf(Color(0xFF120F2B), Color(0xFF241A4D), Color(0xFF16131F))
private val CYAN = Color(0xFF7FE9FF)
private val PEACH = Color(0xFFFFB59A)
private val STARS = listOf(NIGHT.butter, CYAN, NIGHT.sakura, NIGHT.mint, NIGHT.lavender, PEACH)
private val TOUCH = 48.dp
private const val DUST = 140

/** Entrée du ciel dans le profil. La liste n'est lue qu'à l'ouverture. */
@Composable
fun SkyCard(actions: YearActions, modifier: Modifier = Modifier, onAnime: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    MemoryTile(stringResource(R.string.sky_title), stringResource(R.string.sky_open), Brush.verticalGradient(DUSK.take(2)), NIGHT.ink, modifier) { open = true }
    if (open) ListDialog(R.string.sky_title, actions.load, { open = false }) { list ->
        SkyPage(remember(list) { list.sky() }, actions.onShare, {
            open = false
            onAnime(it)
        }) { open = false }
    }
}

/** Une constellation par genre ; toucher une étoile montre son anime. Toujours la nuit, même avec le thème clair. */
@Composable
internal fun SkyPage(sky: List<Constellation>, onShare: (ImageBitmap) -> Unit, onAnime: (Int) -> Unit, onClose: () -> Unit) = MaterialTheme(colorScheme = colors) {
    PageBars(light = false)
    Surface(Modifier.fillMaxSize(), color = DUSK.last()) { Night(sky, onShare, onAnime, onClose) }
}

@Composable
private fun Night(sky: List<Constellation>, onShare: (ImageBitmap) -> Unit, onAnime: (Int) -> Unit, onClose: () -> Unit) = Column(Modifier.fillMaxSize().safeDrawingPadding()) {
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { BackLine(stringResource(R.string.nav_profile), stringResource(R.string.sky_title), onClose) }
    if (sky.isEmpty()) {
        Box(Modifier.padding(16.dp)) { Panel { Hint(stringResource(R.string.sky_empty)) } }
        return@Column
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val across = if (maxWidth >= 600.dp) 3 else 2
        // Le ciel entier est aussi l'image à partager
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }.background(Brush.verticalGradient(DUSK)).drawBehind {
            val random = Random(DUST)
            repeat(DUST) { drawCircle(Color.White, (0.6f + random.nextFloat()) * density, Offset(random.nextFloat() * size.width, random.nextFloat() * size.height), alpha = 0.2f + 0.4f * random.nextFloat()) }
        }.padding(16.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            sky.withIndex().chunked(across).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { (index, constellation) -> Drawn(constellation, STARS[index % STARS.size], chosen, Modifier.weight(1f)) { chosen = it } }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kai(KaiFace.HAPPY, Modifier.size(24.dp), night = true)
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelMedium, color = NIGHT.muted)
            }
        }
    }
    Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
        val anime = sky.firstNotNullOfOrNull { group -> group.stars.find { it.anime.id == chosen }?.anime }
        if (anime == null) Hint(stringResource(R.string.sky_hint)) else Chosen(anime) { onAnime(anime.id) }
        SecondaryButton(onClick = {
            scope.launch {
                // Sans l'anneau de l'étoile choisie, le temps de l'image
                val kept = chosen
                chosen = null
                repeat(2) { withFrameNanos {} }
                onShare(layer.toImageBitmap())
                chosen = kept
            }
        }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.year_share)) }
    }
}

@Composable
private fun Drawn(constellation: Constellation, color: Color, chosen: Int?, modifier: Modifier, onChoose: (Int) -> Unit) = Column(modifier) {
    Text(genreText(constellation.genre), style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    BoxWithConstraints(Modifier.fillMaxWidth().height(184.dp)) {
        val stars = constellation.stars
        Canvas(Modifier.fillMaxSize().padding(TOUCH / 4)) {
            fun at(index: Int) = Offset(stars[index].x * size.width, stars[index].y * size.height)
            constellation.links.forEach { (from, to) -> drawLine(color, at(from), at(to), 1.5.dp.toPx(), alpha = 0.5f) }
            stars.forEachIndexed { index, star ->
                val radius = (2 + 6 * star.size).dp.toPx()
                drawCircle(color, radius * 2.4f, at(index), alpha = 0.16f)
                drawCircle(color, radius, at(index))
            }
        }
        val width = maxWidth - TOUCH / 2
        val height = maxHeight - TOUCH / 2
        stars.forEach { star ->
            val on = star.anime.id == chosen
            Box(
                Modifier.offset(TOUCH / 4 + width * star.x - TOUCH / 2, TOUCH / 4 + height * star.y - TOUCH / 2).size(TOUCH).clip(CircleShape)
                    .then(if (on) Modifier.border(2.dp, NIGHT.ink, CircleShape) else Modifier)
                    .clickable(role = Role.Button) { onChoose(star.anime.id) }.semantics {
                        contentDescription = star.anime.title
                        selected = on
                    },
            )
        }
    }
}

@Composable
private fun Chosen(anime: YearEntry, onOpen: () -> Unit) = Surface(onOpen, Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface) {
    Row(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        SmallCover(anime.cover)
        Column(Modifier.weight(1f)) {
            Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (anime.score > 0) Text(stringResource(R.string.year_score, numberText(anime.score)), style = MaterialTheme.typography.bodySmall, color = NIGHT.butter)
            Text(anime.genres.map { genreText(it) }.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
