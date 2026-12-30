package app.synckai.android.ui

import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.ui.theme.Palette

/** Sections de l'application, aux noms et aux icônes de l'extension. */
enum class Section(@get:StringRes val label: Int, @get:DrawableRes val icon: Int) {
    WATCHING(R.string.nav_watching, R.drawable.ic_list),
    ACTIVITY(R.string.nav_activity, R.drawable.ic_history),
    SEARCH(R.string.entry_search, R.drawable.ic_search),
    AGENDA(R.string.nav_schedule, R.drawable.ic_calendar),
    PROFILE(R.string.nav_profile, R.drawable.ic_user),
    /** Hors du menu : le bouton en haut des autres sections y mène. */
    SETTINGS(R.string.settings_title, R.drawable.ic_gear),
}

internal val MENU = Section.entries - Section.SETTINGS

/** Le rail de l'extension, couché en bas de l'écran. `toCheck` : cartes « À vérifier ». La sélection est neutre : le sakura est réservé à l'action principale. */
@Composable
fun SectionBar(selected: Section, toCheck: Int = 0, onSelect: (Section) -> Unit) = Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 8.dp).selectableGroup()) {
        MENU.forEach { Item(it, it == selected, if (it == Section.ACTIVITY) toCheck else 0, Modifier.weight(1f)) { onSelect(it) } }
    }
}

/** Le même menu à gauche d'un écran large, comme dans l'extension. */
@Composable
fun SectionRail(selected: Section, toCheck: Int = 0, onSelect: (Section) -> Unit) = Row(Modifier.background(MaterialTheme.colorScheme.surface)) {
    Column(
        Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .verticalScroll(rememberScrollState()).width(MENU_WIDTH - 1.dp).padding(horizontal = 8.dp, vertical = 8.dp).selectableGroup(),
        Arrangement.spacedBy(8.dp),
    ) {
        MENU.forEach { Item(it, it == selected, if (it == Section.ACTIVITY) toCheck else 0, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)) { onSelect(it) } }
    }
    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Item(section: Section, selected: Boolean, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    // Le cadre suffit : pas de surbrillance au toucher
    val source = remember { MutableInteractionSource() }
    Column(
        modifier.heightIn(min = 56.dp).selectable(selected, source, null, role = Role.Tab, onClick = onClick),
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .size(56.dp, 32.dp)
                .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent, shape)
                .border(BorderStroke(1.dp, tabBorder(selected, source)), shape),
            Alignment.Center,
        ) {
            val outfit = LocalOutfit.current
            // Kai garde ses couleurs : le cadre et le nom disent si l'onglet est choisi
            if (section == Section.PROFILE) Kai(if (outfit == null) KaiFace.HAPPY else null, Modifier.size(32.dp), outfit?.let { painterResource(it) })
            else Icon(painterResource(section.icon), contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            if (count > 0) {
                val spoken = pluralStringResource(R.plurals.activity_count, count, count)
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.OnFill,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp).background(Palette.Butter, CircleShape).padding(horizontal = 5.dp).semantics { contentDescription = spoken },
                )
            }
        }
        // Cinq noms sur une ligne : au-delà de 1,3, le titre de l'écran grandit à leur place
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
            val style = MaterialTheme.typography.labelSmall
            // « アクティビティ » est plus large que sa case : il rétrécit plutôt que d'être coupé
            Text(stringResource(section.label), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize))
        }
    }
}
