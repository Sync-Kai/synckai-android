package app.synckai.android.ui

import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.EveningPart
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.evenings
import coil3.compose.AsyncImage

/** En minutes : un épisode, un et demi, trois, cinq. */
private val BUDGETS = listOf(25, 45, 90, 120)

/** En dessous, le programme tombe pile. */
private const val SPARE_MINUTES = 5

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EveningSheet(series: List<Series>, now: Long, onDetails: (Series) -> Unit, onOpen: (String) -> Unit, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { EveningPlan(series, now, onDetails, onOpen) }

/** « Tu as combien de temps ? » : un programme avec ce qui attend dans « Mes séries ». */
@Composable
fun EveningPlan(series: List<Series>, now: Long, onDetails: (Series) -> Unit, onOpen: (String) -> Unit) = Column(
    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    Arrangement.spacedBy(16.dp),
) {
    var choice by rememberSaveable { mutableIntStateOf(1) }
    var idea by rememberSaveable { mutableIntStateOf(0) }
    val budget = BUDGETS[choice]
    val plans = remember(series, budget, now) { series.evenings(budget, now) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BlinkingKai(if (plans.isEmpty()) KaiFace.MEH else KaiFace.WINK, Modifier.size(48.dp))
        Text(stringResource(R.string.evening_question), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    }
    Segmented(BUDGETS.map { timeText(it) }, choice) {
        choice = it
        idea = 0
    }
    if (plans.isEmpty()) return@Column Hint(stringResource(R.string.evening_none))
    val plan = plans[idea % plans.size]
    val used = plan.sumOf { it.minutes }
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text(stringResource(R.string.evening_used, exactTime(used)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(
            if (budget - used < SPARE_MINUTES) stringResource(R.string.evening_full) else stringResource(R.string.evening_left, exactTime(budget - used)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    TimeBar(plan, budget - used)
    RowCard(plan, { it.series.id }) { PartRow(it) { onDetails(it.series) } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val first = plan.first().series
        PrimaryButton(onClick = { first.links.firstOrNull()?.let { onOpen(it.url) } ?: onDetails(first) }, Modifier.fillMaxWidth()) {
            SmallIcon(R.drawable.ic_play, null, 16.dp)
            Text(stringResource(R.string.evening_start), Modifier.padding(start = 8.dp))
        }
        if (plans.size > 1) PlainButton(onClick = { idea++ }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.evening_other)) }
    }
}

/** « 1 h 10 min » : arrondie à l'heure comme ailleurs, la somme ne tomberait pas juste. */
@Composable
private fun exactTime(minutes: Int): String {
    val rounded = (minutes / 5f).roundToInt() * 5
    if (rounded < 60) return timeText(minutes)
    val hours = stringResource(R.string.time_hours, (rounded / 60).toString())
    return if (rounded % 60 == 0) hours else hours + " " + stringResource(R.string.time_minutes, rounded % 60)
}

/** Décor : la place de chaque série dans le temps donné. */
@Composable
private fun TimeBar(plan: List<EveningPart>, spare: Int) = Row(
    Modifier.fillMaxWidth().height(52.dp).background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.medium).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium).padding(4.dp),
    Arrangement.spacedBy(4.dp),
) {
    plan.forEach {
        AsyncImage(it.series.cover, null, Modifier.weight(it.minutes.toFloat()).fillMaxHeight().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)
    }
    if (spare > 0) Spacer(Modifier.weight(spare.toFloat()))
}

@Composable
private fun PartRow(part: EveningPart, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(top = 12.dp, bottom = 12.dp, end = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    SmallCover(part.series.cover)
    Column(Modifier.weight(1f)) {
        Text(part.series.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            when {
                part.series.episodes == 1 -> stringResource(R.string.format_movie)
                part.first == part.last -> stringResource(R.string.episode_number, part.first)
                else -> stringResource(R.string.evening_episodes, part.first, part.last)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Text(exactTime(part.minutes), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
}
