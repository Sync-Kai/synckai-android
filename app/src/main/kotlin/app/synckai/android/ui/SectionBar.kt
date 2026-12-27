package app.synckai.android.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.synckai.android.R

/** Sections de l'application, aux noms et aux icônes de l'extension. */
enum class Section(@get:StringRes val label: Int, @get:DrawableRes val icon: Int) {
    WATCHING(R.string.nav_watching, R.drawable.ic_list),
    ACTIVITY(R.string.nav_activity, R.drawable.ic_history),
    AGENDA(R.string.nav_schedule, R.drawable.ic_calendar),
    SETTINGS(R.string.settings_title, R.drawable.ic_gear),
}

/** Le rail de l'extension, couché en bas de l'écran. La sélection est neutre : le sakura est réservé à l'action principale. */
@Composable
fun SectionBar(selected: Section, onSelect: (Section) -> Unit) = Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp).selectableGroup(), Arrangement.spacedBy(8.dp)) {
        Section.entries.forEach { Item(it, it == selected) { onSelect(it) } }
    }
}

@Composable
private fun RowScope.Item(section: Section, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f).heightIn(min = 56.dp).selectable(selected, role = Role.Tab, onClick = onClick),
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .size(56.dp, 32.dp)
                .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent, shape)
                .border(BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.outline else Color.Transparent), shape),
            Alignment.Center,
        ) { Icon(painterResource(section.icon), contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) }
        Text(stringResource(section.label), style = MaterialTheme.typography.labelSmall, color = color)
    }
}
