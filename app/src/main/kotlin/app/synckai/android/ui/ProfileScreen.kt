package app.synckai.android.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.meanIn
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.data.Account
import app.synckai.android.data.Profile
import app.synckai.android.service.ProfileState
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage
import java.text.NumberFormat

class ProfileActions(
    val onSignIn: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
)

/** Profil de la personne sur un service de suivi. */
class ServiceProfile(val service: String, val account: Account, val state: ProfileState, val actions: ProfileActions)

@Composable
fun ProfileScreen(profiles: List<ServiceProfile>) = Column(
    modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    ScreenTitle(stringResource(R.string.nav_profile))
    profiles.forEach { ServiceSection(it) }
}

@Composable
private fun ServiceSection(shown: ServiceProfile) {
    val actions = shown.actions
    if (!shown.account.connected) {
        AccountPanel(shown.account, actions.onSignIn)
        return
    }
    val profile = shown.state.profile
    Panel {
        if (profile != null) {
            Identity(shown.service, profile)
            Tiles(profile.stats)
        } else if (!shown.state.failed) {
            Hint(stringResource(R.string.profile_loading))
        }
        if (shown.state.failed) {
            Hint(stringResource(R.string.entry_search_failed))
            SecondaryButton(onClick = actions.onRetry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_retry)) }
        }
        if (profile != null) {
            SecondaryButton(onClick = { actions.onOpen(profile.page) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.profile_open)) }
        }
        PlainButton(onClick = actions.onSignOut, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.account_sign_out), color = MaterialTheme.colorScheme.error)
        }
    }
    if (profile != null) Blocks(profile.stats)
}

@Composable
private fun Identity(service: String, profile: Profile) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) {
        // Reste visible quand l'image manque
        Icon(painterResource(R.drawable.ic_user), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
        // Décorative : le nom est écrit à côté
        AsyncImage(model = profile.picture, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    Column {
        Text(profile.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(Palette.Mint, CircleShape))
            Text(stringResource(R.string.profile_connected, service), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Tiles(stats: ProfileStats) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    val tiles = listOf<Pair<Number, Int>>(stats.animes to R.string.profile_animes, stats.episodes to R.string.profile_episodes, stats.days to R.string.profile_days)
    tiles.forEach { (value, label) ->
        Column(
            Modifier.weight(1f).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small).padding(8.dp).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(numberText(value), style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

/** Les blocs de l'extension, dans son ordre. Un bloc vide n'est pas affiché. */
@Composable
private fun Blocks(stats: ProfileStats) {
    if (stats.statuses.isNotEmpty()) Block(R.string.profile_statuses) {
        BarRows(stats.statuses.map { (status, count) -> Bar(stringResource(status.label), count, status.color) })
    }
    if (stats.mean != null || stats.scores.isNotEmpty()) Block(R.string.profile_scores) {
        stats.mean?.let { MeanScore(it, stats.format) }
        if (stats.scores.isNotEmpty()) BarColumns(stats.scores)
    }
    if (stats.genres.isNotEmpty()) Block(R.string.profile_genres) {
        BarRows(stats.genres.map { genre -> Bar(genreText(genre.name), genre.count, mean = genre.mean?.let { numberText(meanIn(stats.format, it).value) }) })
    }
    if (stats.formats.isNotEmpty()) Block(R.string.profile_formats) {
        BarRows(stats.formats.map { Bar(formatText(it.name), it.count) })
    }
    if (stats.studios.isNotEmpty()) Block(R.string.profile_studios) { BarRows(stats.studios.map { Bar(it.name, it.count) }) }
    if (stats.decades.isNotEmpty()) Block(R.string.profile_decades) { BarColumns(stats.decades) }
}

@Composable
private fun Block(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    SectionTitle(stringResource(title))
    Panel(content = content)
}

@Composable
private fun MeanScore(mean: Double, format: ScoreFormat) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    val shown = meanIn(format, mean)
    Text("${numberText(shown.value)} / ${shown.max}", style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.profile_mean), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** `color` : ton d'un statut, rappelé par un point devant son nom. `mean` : note moyenne déjà écrite. */
private class Bar(val label: String, val count: Int, val color: Color? = null, val mean: String? = null)

/** Les colonnes gardent la même largeur d'une ligne à l'autre : les barres se comparent. TalkBack lit le nom et le nombre. */
@Composable
private fun BarRows(bars: List<Bar>) {
    val max = bars.maxOf { it.count }.coerceAtLeast(1)
    val rated = bars.any { it.mean != null }
    bars.forEach { bar ->
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(0.38f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                bar.color?.let { Box(Modifier.size(8.dp).background(it, CircleShape)) }
                Text(bar.label, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(0.38f)) {
                Box(Modifier.fillMaxWidth((bar.count.toFloat() / max).coerceIn(0.02f, 1f)).height(8.dp).background(bar.color ?: MaterialTheme.colorScheme.secondary, CircleShape))
            }
            Text(numberText(bar.count), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.weight(0.14f))
            if (rated) Row(Modifier.weight(0.16f), Arrangement.spacedBy(2.dp, Alignment.End), Alignment.CenterVertically) {
                if (bar.mean != null) {
                    Icon(painterResource(R.drawable.ic_star), contentDescription = stringResource(R.string.profile_mean), tint = Palette.Butter, modifier = Modifier.size(10.dp))
                    Text(bar.mean, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/** Une colonne par note ou par décennie. TalkBack lit « 8, 118 animes » et saute les colonnes vides. */
@Composable
private fun BarColumns(counts: Map<Int, Int>) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.Bottom) {
    val max = counts.values.max().coerceAtLeast(1)
    counts.forEach { (value, count) ->
        val spoken = pluralStringResource(R.plurals.profile_anime_count, count, value.toString(), count)
        Column(
            Modifier.weight(1f).clearAndSetSemantics { if (count > 0) contentDescription = spoken },
            Arrangement.spacedBy(2.dp),
            Alignment.CenterHorizontally,
        ) {
            val color = if (count > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
            if (count > 0) Text(numberText(count), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Box(Modifier.fillMaxWidth().height(if (count > 0) (64.dp * (count.toFloat() / max)).coerceAtLeast(4.dp) else 2.dp).background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
            Text(value.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

private fun numberText(value: Number): String = NumberFormat.getInstance().format(value)

private val ListStatus.label
    get() = when (this) {
        ListStatus.CURRENT -> R.string.nav_watching
        ListStatus.COMPLETED -> R.string.status_completed
        ListStatus.PAUSED -> R.string.status_paused
        ListStatus.DROPPED -> R.string.status_dropped
        ListStatus.PLANNING -> R.string.status_planning
        ListStatus.REPEATING -> R.string.status_repeating
    }

private val ListStatus.color
    get() = when (this) {
        ListStatus.CURRENT, ListStatus.REPEATING -> Palette.Lavender
        ListStatus.COMPLETED -> Palette.Mint
        ListStatus.PAUSED -> Palette.Butter
        ListStatus.DROPPED -> Palette.Danger
        ListStatus.PLANNING -> Palette.Muted
    }

/** Les autres formats (TV, OVA, ONA…) restent tels qu'AniList les nomme, comme dans l'extension. */
@Composable
private fun formatText(format: String): String = when (format) {
    "MOVIE" -> stringResource(R.string.format_movie)
    "SPECIAL" -> stringResource(R.string.format_special)
    "TV_SHORT" -> stringResource(R.string.format_tv_short)
    "MUSIC" -> stringResource(R.string.genre_music)
    else -> format
}

/** Les genres absents d'ici (Action, Fantasy, Romance…) s'écrivent pareil en français. */
@Composable
private fun genreText(genre: String): String = when (genre) {
    "Adventure" -> stringResource(R.string.genre_adventure)
    "Comedy" -> stringResource(R.string.genre_comedy)
    "Drama" -> stringResource(R.string.genre_drama)
    "Horror" -> stringResource(R.string.genre_horror)
    "Music" -> stringResource(R.string.genre_music)
    "Mystery" -> stringResource(R.string.genre_mystery)
    "Psychological" -> stringResource(R.string.genre_psychological)
    "Sci-Fi" -> stringResource(R.string.genre_sci_fi)
    "Slice of Life" -> stringResource(R.string.genre_slice_of_life)
    "Sports" -> stringResource(R.string.genre_sports)
    "Supernatural" -> stringResource(R.string.genre_supernatural)
    else -> genre
}
