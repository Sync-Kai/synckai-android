package app.synckai.android.ui

import androidx.compose.foundation.layout.statusBarsPadding
import app.synckai.android.core.list.STATUS_ORDER
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.OwnEntry
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.list.at
import app.synckai.android.core.list.with
import app.synckai.android.service.SeriesForm
import app.synckai.android.service.SeriesNotice
import java.time.LocalDate
import kotlin.math.roundToInt

private const val DAY_MS = 86_400_000L
private const val MAX_NUMBER = 9_999

class EntryFormActions(val onChange: (OwnEntry) -> Unit = {}, val onSave: () -> Unit = {}, val onRemove: () -> Unit = {}, val onClose: () -> Unit = {})

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryFormSheet(form: SeriesForm, notice: SeriesNotice?, today: LocalDate, actions: EntryFormActions) = ModalBottomSheet(
    onDismissRequest = actions.onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { EntryForm(form, notice, today, actions) }

/** Tout ce que la personne peut changer de son entrée ; rien n'est envoyé avant « Enregistrer ». `notice` : l'envoi précédent a échoué. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryForm(form: SeriesForm, notice: SeriesNotice?, today: LocalDate, actions: EntryFormActions) {
    val (series, before, episodes) = form
    val entry = form.after
    var removing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp)) {
        Column {
            Text(stringResource(R.string.page_list), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(series.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            STATUS_ORDER.forEach { status -> ChoiceChip(stringResource(status.label), status == entry.status) { actions.onChange(entry.with(status, before, episodes)) } }
        }
        NumberRow(stringResource(R.string.profile_episodes), entry.progress, episodes) { actions.onChange(entry.at(it, before, episodes)) }
        ScoreRow(entry.score, if (form.onAniList) 2 else 1) { actions.onChange(entry.copy(score = it)) }
        DateRow(stringResource(R.string.entry_start), entry.started, today) { actions.onChange(entry.copy(started = it)) }
        DateRow(stringResource(R.string.entry_end), entry.finished, today) { actions.onChange(entry.copy(finished = it)) }
        NumberRow(stringResource(R.string.entry_rewatches), entry.repeat, null) { actions.onChange(entry.copy(repeat = it)) }
        if (form.lists.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.lists_custom), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                form.lists.forEach { name ->
                    val on = name in entry.lists
                    ChoiceChip(name, on, Role.Checkbox) { actions.onChange(entry.copy(lists = if (on) entry.lists - name else entry.lists + name)) }
                }
            }
        }
        notice?.takeIf { it.result == SeriesNotice.Result.FAILED }?.let { Notice(it) }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
            PlainButton(onClick = actions.onClose) { Text(stringResource(R.string.action_cancel)) }
            PrimaryButton(onClick = actions.onSave, enabled = entry != before) { Text(stringResource(R.string.schedule_delay_save)) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PlainButton(onClick = { removing = true }) {
            SmallIcon(R.drawable.ic_trash, null, 16.dp, MaterialTheme.colorScheme.error)
            Text(stringResource(R.string.series_remove), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 8.dp))
        }
    }
    if (removing) ConfirmDialog(series.title, stringResource(R.string.series_remove_question), stringResource(R.string.series_remove_confirm), onClose = { removing = false }, onConfirm = actions.onRemove)
}

@Composable
private fun Line(label: String, content: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
    content()
}

/** −, le nombre à écrire, et +. `max` : `null` si on ne le connaît pas. */
@Composable
private fun NumberRow(label: String, value: Int, max: Int?, onChange: (Int) -> Unit) = Line(label) {
    // Ce que la personne écrit, tant qu'il dit la même chose : un champ vidé vaut 0
    var typed by rememberSaveable { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    val top = maxOf(max ?: MAX_NUMBER, value)
    RowButton(R.drawable.ic_minus, stringResource(R.string.entry_less, label), value > 0, 40.dp) { onChange(value - 1) }
    CompactField(
        typed.takeIf { it.toCount() == value && focused } ?: value.toString(),
        { text ->
            val digits = text.filter(Char::isDigit)
            if (digits.toCount() <= top) {
                typed = digits
                onChange(digits.toCount())
            }
        },
        Modifier.width(64.dp).onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
        keyboard = KeyboardType.Number,
    )
    if (max != null) Text("/ $max", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    RowButton(R.drawable.ic_plus, stringResource(R.string.entry_more, label), value < top, 40.dp) { onChange(value + 1) }
}

private fun String.toCount(): Int = if (isEmpty()) 0 else toIntOrNull() ?: Int.MAX_VALUE

/** `parts` : MyAnimeList ne connaît que les notes entières. Tout à gauche : sans note. */
@Composable
private fun ScoreRow(score: Double?, parts: Int, onChange: (Double?) -> Unit) = Column {
    val label = stringResource(R.string.series_score)
    Line(label) {
        Text(
            if (score == null) stringResource(R.string.series_not_rated) else stringResource(R.string.series_score_value, numberText(score)),
            style = MaterialTheme.typography.labelLarge,
            color = if (score == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
    Slider(
        ((score ?: 0.0) * parts).toFloat(),
        onValueChange = { moved -> onChange((moved.roundToInt() / parts.toDouble()).takeIf { it > 0 }) },
        valueRange = 0f..10f * parts,
        steps = 10 * parts - 1,
        colors = sliderColors(),
        // Au bord de l'écran, glisser la poignée serait pris pour le geste « retour »
        modifier = Modifier.padding(horizontal = 24.dp).systemGestureExclusion().semantics { contentDescription = label },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRow(label: String, date: PartialDate?, today: LocalDate, onChange: (PartialDate?) -> Unit) = Line(label) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val text = date?.let { LocalResources.current.dateText(it) } ?: stringResource(R.string.entry_pick_date)
    PlainButton(onClick = { picking = true }, Modifier.semantics { contentDescription = "$label, $text" }) { Text(text) }
    if (date != null) RowButton(R.drawable.ic_close, stringResource(R.string.entry_clear, label), true, 40.dp) { onChange(null) }
    if (picking) {
        val last = today.toEpochDay() * DAY_MS
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date?.let { known -> LocalDate.of(known.year, known.month ?: 1, 1).plusDays((known.day ?: 1) - 1L).toEpochDay() * DAY_MS } ?: last,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= last
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                SecondaryButton(enabled = state.selectedDateMillis != null, onClick = {
                    picking = false
                    state.selectedDateMillis?.let { LocalDate.ofEpochDay(it / DAY_MS) }?.let { onChange(PartialDate(it.year, it.monthValue, it.dayOfMonth)) }
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = { PlainButton(onClick = { picking = false }) { Text(stringResource(R.string.action_cancel)) } },
            // En paysage, le mois entier ne tient pas en hauteur
        ) { DatePicker(state, Modifier.verticalScroll(rememberScrollState())) }
    }
}
