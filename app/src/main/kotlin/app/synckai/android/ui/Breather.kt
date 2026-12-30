package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.sync.secondsLeft
import kotlinx.coroutines.delay

/** Secondes avant qu'AniList réponde à nouveau, 0 sans pause. */
internal val LocalBreather = staticCompositionLocalOf<State<Int>> { mutableIntStateOf(0) }

@Composable
internal fun rememberBreather(until: Long): State<Int> = produceState(0, until) {
    while (true) {
        val now = System.currentTimeMillis()
        value = secondsLeft(until, now)
        if (value == 0) break
        delay(until - now - (value - 1) * 1000L)
    }
}

/** « AniList souffle, encore 40 s ». */
@Composable
internal fun BreatherBar(modifier: Modifier = Modifier) {
    val left by LocalBreather.current
    if (left == 0) return
    val text = stringResource(R.string.anilist_breather, left)
    // Le texte de l'arrivée : un lecteur d'écran le dit une fois, pas à chaque seconde
    val spoken = remember { text }
    Row(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium).border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium).clearAndSetSemantics {
            contentDescription = spoken
            liveRegion = LiveRegionMode.Polite
        }.padding(horizontal = 12.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        BlinkingKai(KaiFace.CALM, Modifier.size(32.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

/** À poser à côté d'un échec affiché : à la fin de la pause d'AniList, `retry` part une fois. Seulement une lecture. */
@Composable
internal fun RetryAfterBreather(retry: () -> Unit) {
    val left = LocalBreather.current
    val breathing by remember(left) { derivedStateOf { left.value > 0 } }
    var blocked by remember { mutableStateOf(false) }
    LaunchedEffect(breathing) {
        if (breathing) blocked = true else if (blocked) {
            blocked = false
            retry()
        }
    }
}
