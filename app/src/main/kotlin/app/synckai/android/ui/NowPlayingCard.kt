package app.synckai.android.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.anime.AnimeVerdict
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.of
import app.synckai.android.core.model.Episode
import app.synckai.android.core.model.Platform
import app.synckai.android.core.model.Reason
import app.synckai.android.core.tracking.NowPlaying
import app.synckai.android.core.tracking.confidence
import app.synckai.android.core.tracking.episodeOrNull
import app.synckai.android.core.tracking.seriesOrNull
import app.synckai.android.data.AnimeAnswers
import app.synckai.android.data.verdictOf

/** À partir de là, Kai s'en mêle. */
private const val MIN_IN_A_ROW = 3

class NowPlayingActions(
    val onAnswer: (Platform, String, Boolean) -> Unit = { _, _, _ -> },
    val onChoose: (EntryAnswer, EntryChoice) -> Unit = { _, _ -> },
    val onSearch: suspend (EntryAnswer, String) -> List<EntryChoice>? = { _, _ -> null },
    val onOpen: (String) -> Unit = {},
)

/** L'épisode ouvert dans une application, à la place de la carte « Sur cette page » de l'extension. `inARow` : son rang dans la séance. */
@Composable
fun NowPlayingCard(now: NowPlaying, answers: AnimeAnswers, entries: EntryAnswers, actions: NowPlayingActions, inARow: Int = 1) = Panel {
    val verdict = now.verdict
    val series = verdict.seriesOrNull()
    val episode = verdict.episodeOrNull()
    Text(
        stringResource(if (now.playing) R.string.home_now_playing else R.string.home_paused).uppercase(),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val answer = entries.of(now.platform, series, episode)
    EpisodeHeading(now.platform, series, episode, answer?.entry?.let { entry -> { actions.onOpen(aniListPage(entry.id)) } })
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
    if (inARow >= MIN_IN_A_ROW) InARow(inARow, answer?.entry?.let { entry -> entry.episodes?.minus(entry.progress ?: return@let null) })
    // « Reconnu » contredirait la question qui suit
    val asking = series != null && answers.verdictOf(now.platform, series) == AnimeVerdict.UNKNOWN
    if (!asking) ConfidenceBadge(verdict.confidence())
    when (verdict.reason) {
        Reason.EPISODE_NEVER_SHOWN, Reason.EPISODE_ENDED -> Hint(stringResource(R.string.hint_prime_show_controls))
        Reason.NO_SERIES -> if (now.needsSeriesPage) Hint(stringResource(R.string.hint_open_series_page))
        else -> Unit
    }
    if (series != null && asking) AnimeQuestion { actions.onAnswer(now.platform, series, it) }
    EntryLine(answer, entries, actions.onOpen, actions.onSearch, actions.onChoose)
}

/** Kai se prend au jeu. `left` : épisodes après celui-ci, `null` si on ne le sait pas. */
@Composable
private fun InARow(count: Int, left: Int?) = Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small).padding(horizontal = 12.dp, vertical = 8.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    BlinkingKai(KaiFace.DRIVEN, Modifier.size(48.dp))
    Column {
        Text(pluralStringResource(R.plurals.kai_in_a_row, count, count), style = MaterialTheme.typography.titleMedium)
        val text = when {
            left == null || left < 0 -> null
            left == 0 -> stringResource(R.string.kai_last_one)
            else -> pluralStringResource(R.plurals.kai_left, left, left)
        }
        if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Posée seulement si ni la plateforme ni AniList n'ont pu répondre. */
@Composable
private fun AnimeQuestion(onAnswer: (Boolean) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.anime_question), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    SecondaryButton(onClick = { onAnswer(true) }) { Text(stringResource(R.string.anime_yes)) }
    SecondaryButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.anime_no)) }
}

@Composable
private fun EpisodeHeading(platform: Platform, series: String?, episode: Episode?, onOpen: (() -> Unit)?) = Row(
    Modifier.fillMaxWidth().then(if (onOpen == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onOpen)),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    PlatformLogo(platform)
    Column {
        Text(series ?: stringResource(R.string.series_unknown), style = MaterialTheme.typography.titleMedium)
        val details = LocalResources.current.episodeText(episode)
        if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodyMedium)
        Text(platform.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** La même lecture en une ligne, au-dessus du menu : un appui mène à sa carte. */
@Composable
fun NowPlayingBar(now: NowPlaying, modifier: Modifier = Modifier, onOpen: () -> Unit) = Row(
    modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceVariant)
        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onOpen).heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    PlatformLogo(now.platform, 28.dp)
    Column(Modifier.weight(1f)) {
        Text(now.verdict.seriesOrNull() ?: stringResource(R.string.series_unknown), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val state = stringResource(if (now.playing) R.string.home_now_playing else R.string.home_paused)
        val episode = LocalResources.current.episodeText(now.verdict.episodeOrNull())
        Text(
            listOf(state, episode).filter { it.isNotEmpty() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val position = now.positionMs
    val duration = now.durationMs
    if (position != null && duration != null) CircularProgressIndicator(
        progress = { (position.toFloat() / duration).coerceIn(0f, 1f) },
        modifier = Modifier.size(28.dp),
        color = MaterialTheme.colorScheme.secondary,
        strokeWidth = 3.dp,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
    )
}
