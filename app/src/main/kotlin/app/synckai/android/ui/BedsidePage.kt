package app.synckai.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Sky
import app.synckai.android.core.list.SkyTime
import app.synckai.android.core.list.WidgetPlan
import app.synckai.android.core.list.at
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** « Écran de veille » : ses trois moments, avec les épisodes du jour de la personne, puis le choix dans les réglages d'Android. */
@Composable
internal fun BedsidePage(dawn: Boolean, actions: SettingsActions, date: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()) {
    val plan by produceState<WidgetPlan?>(null) { value = actions.releases() }
    fun at(hour: Int, minute: Int) = date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    val wake = at(7, 0)
    Hint(stringResource(R.string.bedside_text))
    SectionTitle(stringResource(R.string.bedside_night))
    Preview(Sky(SkyTime.NIGHT, 0f), null, wake, at(3, 12), zone)
    Hint(stringResource(R.string.bedside_night_text))
    SectionTitle(stringResource(R.string.bedside_morning))
    Preview(if (dawn) Sky(SkyTime.DAWN, 1f) else Sky(SkyTime.NIGHT, 0f), plan, wake, at(6, 59), zone)
    SettingsCard { SwitchRow(stringResource(R.string.bedside_dawn), dawn, stringResource(R.string.bedside_dawn_text)) { on -> actions.onChange { it.copy(dawn = on) } } }
    SectionTitle(stringResource(R.string.bedside_day))
    Preview(Sky(SkyTime.DAY, 1f), plan, null, at(16, 10), zone)
    Hint(stringResource(R.string.bedside_day_text))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(onClick = actions.onBedside, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.bedside_choose)) }
        Hint(stringResource(R.string.bedside_choose_text))
    }
}

/** Le téléphone posé à l'horizontale. Décoratif : le texte d'à côté dit la même chose. */
@Composable
private fun Preview(sky: Sky, plan: WidgetPlan?, alarm: Long?, now: Long, zone: ZoneId) = Surface(
    Modifier.fillMaxWidth().aspectRatio(2.15f).clearAndSetSemantics {},
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    val context = LocalContext.current
    BedsideScene(remember(sky, plan, alarm, now) { context.bedside(sky, plan?.at(now), true, alarm, now, zone) }, zone, Modifier.fillMaxSize())
}
