package app.synckai.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.Resume
import app.synckai.android.core.list.Series
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId

/** « Où j'en étais ? », pour une série laissée de côté. `links` : où la regarder. */
@Composable
fun ResumeBlock(resume: Resume, series: Series, links: List<PlatformLink>, busy: Boolean, onOpen: (String) -> Unit, onEdit: (Series, ListEdit) -> Unit) = Panel {
    var dropping by rememberSaveable { mutableStateOf(false) }
    PanelTitle(R.string.resume_title)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallIcon(R.drawable.ic_clock, null, 16.dp, Palette.Butter)
        Text(pluralStringResource(R.plurals.resume_since, resume.weeks, resume.weeks), style = MaterialTheme.typography.labelLarge, color = Palette.Butter)
    }
    val resources = LocalResources.current
    resume.seen.forEach { episode ->
        val date = episode.at?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
        val seen = date?.let { stringResource(R.string.resume_seen, resources.dateText(PartialDate(it.year, it.monthValue, it.dayOfMonth))) } ?: stringResource(R.string.resume_seen_undated)
        Step(R.drawable.ic_check, Palette.Mint, episode.number, episode.title, seen)
    }
    Step(R.drawable.ic_play, Palette.Lavender, resume.next, null, stringResource(R.string.resume_next))
    // Là où le dernier épisode a été vu, si la série y est encore
    (links.find { it.platform == resume.platform } ?: links.firstOrNull())?.let { link ->
        PrimaryButton(onClick = { onOpen(link.url) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.resume_on, link.platform.label)) }
    }
    PlainButton(onClick = { dropping = true }, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.series_drop)) }
    if (dropping) ConfirmDialog(series.title, stringResource(ListStatus.DROPPED.question), stringResource(R.string.action_confirm), onClose = { dropping = false }) { onEdit(series, ListEdit.Status(ListStatus.DROPPED)) }
}

@Composable
private fun Step(icon: Int, tint: Color, number: Int, title: String?, detail: String) = Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
    SmallIcon(icon, null, 16.dp, tint)
    Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
        Text(listOfNotNull(stringResource(R.string.episode_number, number), title).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
