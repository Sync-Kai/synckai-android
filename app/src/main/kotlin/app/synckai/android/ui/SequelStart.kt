package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.startsFor

private const val COLUMNS = 6

/** Cases montrées, dont une rangée avant le numéro proposé. */
private const val CELLS = 48

/** « Où commence la suite ? » : les numéros de la plateforme, à toucher. `proposed` : celui proposé d'office ; `start` : celui choisi. */
@Composable
fun SequelStart(answer: EntryAnswer, choice: EntryChoice, proposed: Int, start: Int?, onStart: (Int) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Column {
        Text(stringResource(R.string.sequel_question), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.sequel_hint, answer.platform.label, choice.title), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val starts = choice.startsFor(answer.number)
    val top = maxOf(starts.first, minOf(proposed - COLUMNS, starts.last - CELLS + 1))
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(4.dp)) {
        (top..minOf(starts.last, top + CELLS - 1)).chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { number -> StartCell(number, start, Modifier.weight(1f)) { onStart(number) } }
                if (row.size < COLUMNS) Spacer(Modifier.weight((COLUMNS - row.size).toFloat()))
            }
        }
    }
    val next = start?.let { answer.number + 2 - it }?.takeIf { it <= (choice.episodes ?: it) }
    if (next != null) Text(stringResource(R.string.sequel_next, answer.number + 1, choice.title, next), style = MaterialTheme.typography.bodyMedium)
}

/** Le numéro de la plateforme et, dès le début de la suite, celui de la fiche. */
@Composable
private fun StartCell(number: Int, start: Int?, modifier: Modifier, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    val on = number == start
    val after = start != null && number >= start
    val label = stringResource(R.string.entry_progress, number)
    Column(
        modifier.heightIn(min = 48.dp).clip(shape).background(if (after) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(on, role = Role.RadioButton, onClick = onClick).semantics { contentDescription = label },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Text(number.toString(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.clearAndSetSemantics {})
        if (after) Text(stringResource(R.string.episode_short, number - (start ?: number) + 1), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.clearAndSetSemantics {})
    }
}
