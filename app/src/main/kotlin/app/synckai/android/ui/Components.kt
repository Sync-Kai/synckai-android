package app.synckai.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.ui.theme.Palette

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = Text(
    text = text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.padding(top = 12.dp).semantics { heading() },
)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** Décoratif : le nom de la plateforme est toujours écrit à côté. */
@Composable
fun PlatformLogo(platform: Platform, size: Dp = 32.dp) = Image(
    painter = painterResource(
        when (platform) {
            Platform.CRUNCHYROLL -> R.drawable.brand_crunchyroll
            Platform.NETFLIX -> R.drawable.brand_netflix
            Platform.DISNEY -> R.drawable.brand_disney
            Platform.PRIME -> R.drawable.brand_prime
        },
    ),
    contentDescription = null,
    modifier = Modifier.size(size).clip(RoundedCornerShape(6.dp)),
)

/** L'état est porté par la pastille et le mot, jamais par la couleur seule. */
@Composable
fun ConfidenceBadge(confidence: Confidence) {
    val (label, color) = when (confidence) {
        Confidence.SURE -> R.string.confidence_sure to Palette.Mint
        Confidence.TO_CONFIRM -> R.string.confidence_to_confirm to Palette.Butter
        Confidence.UNKNOWN -> R.string.confidence_unknown to Palette.Butter
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** « Saison 1, épisode 3 », « Épisode 181 », ou `null` sans numéro. */
@Composable
fun episodeLabel(episode: Episode): String? {
    val number = episode.number ?: return null
    val season = episode.season
    return if (season == null) stringResource(R.string.episode_number, number) else stringResource(R.string.episode_season_number, season, number)
}

@Composable
fun PermissionCard(title: String, text: String, allowed: Boolean, onAllow: () -> Unit) = Panel {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (allowed) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).background(Palette.Mint, CircleShape))
            Text(stringResource(R.string.permission_allowed), style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Button(onClick = onAllow) { Text(stringResource(R.string.permission_allow)) }
    }
}
