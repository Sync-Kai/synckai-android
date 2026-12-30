package app.synckai.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.data.Account
import app.synckai.android.service.ProfileState
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage

/** Services de suivi, aux noms de l'extension. */
enum class Tracker(val label: String, val short: String, @get:DrawableRes val logo: Int) {
    ANILIST("AniList", "AniList", R.drawable.brand_anilist),
    MAL("MyAnimeList", "MAL", R.drawable.brand_myanimelist),
}

class ProfileActions(
    val onSignIn: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
)

/** Compte et profil de la personne sur un service de suivi. */
class ServiceProfile(val service: Tracker, val account: Account, val state: ProfileState, val actions: ProfileActions)

/** Décoratif : le nom du service est toujours écrit à côté. */
@Composable
fun TrackerLogo(service: Tracker, size: Dp, modifier: Modifier = Modifier, active: Boolean = true) = Image(
    painterResource(service.logo),
    contentDescription = null,
    colorFilter = if (active) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
    modifier = modifier.size(size).alpha(if (active) 1f else 0.5f).clip(RoundedCornerShape(size / 4)),
)

/** Compte manquant ou session expirée, sur un écran qui en a besoin. */
@Composable
fun AccountPanel(account: Account, onSignIn: () -> Unit, service: Tracker = Tracker.ANILIST) = Panel {
    Text(
        if (account.expired) stringResource(R.string.account_expired, service.label) else stringResource(R.string.account_offer, service.label),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    PrimaryButton(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.account_sign_in, service.label)) }
}

/** Carte d'un compte, dans Réglages › Comptes et dans Profil, qui ne propose pas de se déconnecter. */
@Composable
fun AccountCard(shown: ServiceProfile, signOut: Boolean = true) = Panel {
    val account = shown.account
    val actions = shown.actions
    val profile = shown.state.profile?.takeIf { account.connected }
    val waiting = profile == null && account.connected && shown.state.loading
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        // À la même taille : la carte ne bouge pas quand le profil arrive
        if (waiting) WaitingKai(KaiFace.BUSY, Modifier.size(48.dp).late()) else Avatar(shown, profile?.picture)
        Column(Modifier.weight(1f)) {
            Text(shown.service.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val (text, tone) = when {
                profile != null -> stringResource(R.string.profile_connected, profile.name) to Palette.Mint
                waiting -> stringResource(R.string.profile_loading) to Palette.Mint
                account.connected -> stringResource(R.string.account_state_connected) to Palette.Mint
                account.expired -> stringResource(R.string.account_state_expired) to MaterialTheme.colorScheme.error
                else -> stringResource(R.string.account_state_none) to MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(tone, CircleShape))
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!account.connected) {
            val spoken = stringResource(R.string.account_sign_in, shown.service.label)
            PrimaryButton(onClick = actions.onSignIn, modifier = Modifier.semantics { contentDescription = spoken }) {
                Text(stringResource(if (account.expired) R.string.account_reconnect else R.string.account_connect))
            }
        }
    }
    if (account.connected) {
        if (shown.state.failed) {
            Hint(stringResource(R.string.profile_failed, shown.service.label))
            if (shown.service == Tracker.ANILIST) RetryAfterBreather(actions.onRetry)
            SecondaryButton(onClick = actions.onRetry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_retry)) }
        }
        if (profile != null || signOut || waiting) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                if (profile != null) SecondaryButton(onClick = { actions.onOpen(profile.page) }) {
                    Text(stringResource(R.string.profile_open), Modifier.padding(end = 8.dp))
                    SmallIcon(R.drawable.ic_external, null, 14.dp)
                }
                // La place du bouton à venir : ce qui suit la carte ne descend pas quand le profil arrive
                if (waiting) Spacer(Modifier.height(48.dp))
                if (signOut) PlainButton(onClick = actions.onSignOut) {
                    SmallIcon(R.drawable.ic_logout, null, 14.dp, MaterialTheme.colorScheme.error)
                    Text(stringResource(R.string.account_sign_out), Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** Image du profil, avec le logo du service dans son coin. */
@Composable
private fun Avatar(shown: ServiceProfile, picture: String?) = Box {
    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape), Alignment.Center) {
        // Reste visible quand l'image manque
        SmallIcon(R.drawable.ic_user, null, 24.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        AsyncImage(model = picture, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    TrackerLogo(shown.service, 20.dp, Modifier.align(Alignment.BottomEnd).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp)), active = !shown.account.expired)
}
