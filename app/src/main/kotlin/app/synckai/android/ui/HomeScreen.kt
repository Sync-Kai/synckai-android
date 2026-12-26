package app.synckai.android.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.Watched
import app.synckai.android.core.tracking.confidence
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.service.Permissions

@Composable
fun HomeScreen(nowPlaying: NowPlaying?, last: NowPlaying?, finished: List<Watched>, permissions: Permissions, onSettings: () -> Unit) = LazyColumn(
    modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    contentPadding = PaddingValues(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    item {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            TextButton(onClick = onSettings) { Text(stringResource(R.string.home_settings)) }
        }
    }
    if (!permissions.all) {
        item { SectionTitle(stringResource(R.string.permission_missing)) }
        item { PermissionCards(permissions) }
    }
    val title = when {
        nowPlaying == null && last != null -> R.string.home_last
        nowPlaying?.playing == false -> R.string.home_paused
        else -> R.string.home_now_playing
    }
    item { SectionTitle(stringResource(title)) }
    item { NowPlayingCard(nowPlaying ?: last) }
    item { SectionTitle(stringResource(R.string.home_finished)) }
    item { Hint(stringResource(R.string.home_not_syncing)) }
    if (finished.isEmpty()) item { Panel { Hint(stringResource(R.string.home_nothing_finished)) } }
    items(finished) { WatchedCard(it) }
}

@Composable
private fun NowPlayingCard(now: NowPlaying?) = Panel {
    if (now == null) {
        Hint(stringResource(R.string.home_nothing_playing))
        return@Panel
    }
    val verdict = now.verdict
    EpisodeRow(now.platform, verdict.seriesOrNull(), verdict.episodeOrNull())
    val position = now.positionMs
    val duration = now.durationMs
    if (position != null && duration != null) {
        LinearProgressIndicator(
            progress = { (position.toFloat() / duration).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            drawStopIndicator = {},
        )
    }
    ConfidenceBadge(verdict.confidence())
    when (verdict.reason) {
        Reason.EPISODE_NEVER_SHOWN, Reason.EPISODE_ENDED -> Hint(stringResource(R.string.hint_prime_show_controls))
        Reason.NO_SERIES -> Hint(stringResource(R.string.hint_open_series_page))
        else -> Unit
    }
}

@Composable
private fun WatchedCard(watched: Watched) = Panel {
    EpisodeRow(watched.platform, watched.series, watched.episode)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        ConfidenceBadge(watched.confidence)
        Text(
            DateUtils.formatDateTime(LocalContext.current, watched.at, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EpisodeRow(platform: Platform, series: String?, episode: Episode?) = Row(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    PlatformLogo(platform)
    Column {
        Text(series ?: stringResource(R.string.series_unknown), style = MaterialTheme.typography.titleMedium)
        val details = LocalResources.current.episodeText(episode)
        if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodyMedium)
        Text(platform.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
