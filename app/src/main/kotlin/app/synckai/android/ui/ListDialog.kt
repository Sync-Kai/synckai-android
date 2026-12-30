package app.synckai.android.ui

import app.synckai.android.ui.theme.Palette
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.SideEffect
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.synckai.android.R
import app.synckai.android.core.profile.YearEntry

/** Entrée d'une page du profil faite avec la liste entière. */
@Composable
internal fun ProfileEntry(title: String, text: String, face: KaiFace, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick).padding(12.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Kai(face, Modifier.size(48.dp))
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Heure et batterie d'une page en plein écran, foncées sur un fond clair. */
@Composable
internal fun PageBars(light: Boolean = Palette.light) {
    val view = LocalView.current
    SideEffect { (view.parent as? DialogWindowProvider)?.window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = light } }
}

/** Page en plein écran, dont `content` attend la liste. `load` : `null` en cas d'échec. */
@Composable
internal fun ListDialog(@StringRes title: Int, load: suspend () -> List<YearEntry>?, onClose: () -> Unit, content: @Composable (List<YearEntry>) -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    PageBars()
    var attempt by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf<List<YearEntry>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        failed = false
        list = load()
        failed = list == null
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        list?.let { content(it) } ?: Box(Modifier.safeDrawingPadding().padding(16.dp), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 480.dp), Arrangement.spacedBy(12.dp)) {
                BackLine(stringResource(R.string.nav_profile), stringResource(title), onClose)
                if (failed) StateCard(stringResource(R.string.profile_failed, Tracker.ANILIST.label)) { attempt++ } else KaiLoading(stringResource(R.string.wardrobe_loading), KaiFace.SEARCHING)
            }
        }
    }
}
