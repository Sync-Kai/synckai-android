package app.synckai.android.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.ui.theme.Palette

/** Accueil sans compte, comme dans l'extension : un compte au choix, puis « Comment ça marche ». */
@Composable
fun ConnectScreen(onPrivacy: () -> Unit = {}, onConnect: (Tracker) -> Unit) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(FORM_WIDTH, menu = false), vertical = 16.dp),
    Arrangement.spacedBy(16.dp),
) {
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.kai), contentDescription = null, modifier = Modifier.size(80.dp))
        // Décor, comme dans l'extension
        Text("ヨウコソ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp).clearAndSetSemantics {})
        Text(stringResource(R.string.connect_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.connect_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Tracker.entries.forEach { ConnectButton(it) { onConnect(it) } } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.connect_how))
        Panel {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).drawBehind {
                    // Du lavande (lecture) au menthe (liste à jour), au centre des pastilles
                    val y = 16.dp.toPx()
                    drawLine(Brush.horizontalGradient(listOf(Palette.Lavender, Palette.Lavender, Palette.Mint)), Offset(size.width / 6, y), Offset(size.width * 5 / 6, y), 2.dp.toPx())
                },
                Arrangement.spacedBy(8.dp),
            ) {
                Step(R.drawable.ic_play, R.string.connect_step_play, Palette.Lavender)
                Step(R.drawable.ic_search, R.string.connect_step_found, Palette.Lavender)
                Step(R.drawable.ic_check, R.string.connect_step_done, Palette.Mint)
            }
        }
    }
    Text(stringResource(R.string.accounts_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    PlainButton(onClick = onPrivacy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_privacy)) }
}

@Composable
internal fun ConnectButton(service: Tracker, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
        .clickable(role = Role.Button, onClick = onClick).padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    TrackerLogo(service, 32.dp)
    Text(stringResource(R.string.account_sign_in, service.label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    Box(Modifier.rotate(-90f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun RowScope.Step(@DrawableRes icon: Int, @StringRes text: Int, color: Color) = Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape).border(1.dp, color, CircleShape), Alignment.Center) { SmallIcon(icon, null, 14.dp, color) }
    Text(stringResource(text), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
}
