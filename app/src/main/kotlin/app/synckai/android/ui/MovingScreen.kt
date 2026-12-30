package app.synckai.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.service.Permissions
import app.synckai.android.ui.theme.Palette

/** Expression de Kai et haut de sa tête dans le carton, selon le nombre d'étapes faites. */
private val RISING = listOf(KaiFace.ASLEEP to 62.dp, KaiFace.AWAKE to 30.dp, KaiFace.WINK to 18.dp, KaiFace.PARTY to 4.dp)

/** Nouveau téléphone : la copie d'abord, puis les comptes et les autorisations, qu'elle ne contient pas. */
@Composable
fun MovingScreen(backup: BackupState, actions: BackupActions, permissions: Permissions, connected: Set<Tracker>, onConnect: (Tracker) -> Unit, onBack: () -> Unit, onDone: () -> Unit) {
    // Gardé à part : Android peut fermer l'application pendant la connexion dans le navigateur
    var restored by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(backup.note) { if (backup.note == R.string.backup_done) restored = true }
    BackHandler(onBack = onBack)
    val steps = listOf(restored, connected.isNotEmpty(), permissions.all)
    val left = steps.count { !it }
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(FORM_WIDTH, menu = false), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BackLine(stringResource(R.string.welcome_title), stringResource(R.string.moving_title), onBack)
        KaiInBox(steps.size - left, Modifier.align(Alignment.CenterHorizontally))
        Text(
            if (left == 0) stringResource(R.string.moving_done) else pluralStringResource(R.plurals.moving_left, left, left),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        )
        val next = steps.indexOf(false)
        Panel {
            MovingStep(stringResource(R.string.moving_copy), stringResource(R.string.backup_help), restored, next == 0)
            MovingStep(stringResource(R.string.settings_accounts), stringResource(R.string.moving_accounts_text), steps[1], next == 1)
            MovingStep(stringResource(R.string.settings_permissions), listOf(R.string.permission_playback_title, R.string.permission_screen_title).map { stringResource(it) }.joinToString(" · "), permissions.all, next == 2)
        }
        if (!restored) {
            PrimaryButton(onClick = actions.onImport, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.moving_choose)) }
            BackupResult(backup, actions)
        } else {
            // Le second compte reste proposé : la copie ne dit pas si la personne en avait un ou deux
            (Tracker.entries - connected).forEach { ConnectButton(it) { onConnect(it) } }
            if (connected.isNotEmpty() && !permissions.all) {
                PermissionCards(permissions)
                PlainButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_later)) }
            }
        }
        if (left == 0) {
            if (!permissions.notifications) Text(stringResource(R.string.welcome_notifications), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PrimaryButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.welcome_continue)) }
        }
    }
}

@Composable
private fun MovingStep(title: String, text: String, done: Boolean, next: Boolean) = Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    val state = stringResource(if (done) R.string.moving_step_done else R.string.moving_step_todo)
    val tone = if (done) Palette.Mint else if (next) Palette.Sakura else Palette.Field
    Box(Modifier.size(28.dp).background(if (done) tone else Color.Transparent, CircleShape).border(2.dp, tone, CircleShape).semantics { contentDescription = state }, Alignment.Center) {
        if (done) SmallIcon(R.drawable.ic_check, null, 16.dp, Palette.OnFill)
    }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Kai monte à chaque étape, entre le fond et l'avant du carton. */
@Composable
private fun KaiInBox(done: Int, modifier: Modifier) = Box(modifier.size(260.dp, 196.dp)) {
    val (face, top) = RISING[done]
    val height by animateDpAsState(top, spring(dampingRatio = 0.6f, stiffness = 200f), label = "carton")
    Image(painterResource(R.drawable.box_back), contentDescription = null, modifier = Modifier.fillMaxSize())
    BlinkingKai(face, Modifier.offset { IntOffset(70.dp.roundToPx(), height.roundToPx()) }.size(120.dp))
    Image(painterResource(R.drawable.box_front), contentDescription = null, modifier = Modifier.fillMaxSize())
    // Décor : écrit sur le carton, il ne grandit pas avec le texte du téléphone
    val size = with(LocalDensity.current) { 16.dp.toSp() }
    Text("KAI · FRAGILE", style = MaterialTheme.typography.titleMedium.copy(fontSize = size, lineHeight = size), color = Color(0xFF2C1A0B), modifier = Modifier.align(Alignment.TopCenter).padding(top = 152.dp).clearAndSetSemantics {})
}
