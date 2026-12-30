package app.synckai.android.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Closeness
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.RecoCard
import app.synckai.android.service.DuoState
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage

/** Actions de « À deux ». `onOpen` reçoit l'adresse d'une fiche. */
class DuoActions(val onBack: () -> Unit = {}, val onMember: (PersonLink) -> Unit = {}, val onMore: () -> Unit = {}, val onPick: () -> Unit = {}, val onOpen: (String) -> Unit = {})

/** D'abord avec qui, parmi les personnes suivies, puis les animes prévus par les deux. */
@Composable
fun DuoScreen(state: DuoState, actions: DuoActions) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(), vertical = 16.dp),
    Arrangement.spacedBy(16.dp),
) {
    val member = state.member
    if (member == null) BackLine(stringResource(R.string.reco_title), stringResource(R.string.duo_title), actions.onBack) else BackLine(stringResource(R.string.duo_title), member.name, actions.onBack)
    if (member == null) Members(state, actions) else {
        Faces(member)
        val duo = state.duo
        when {
            state.failed -> StateCard(stringResource(R.string.duo_failed, member.name), actions.onMore)
            duo == null -> KaiLoading(stringResource(R.string.duo_loading), KaiFace.SEARCHING)
            else -> {
                Common(state, member, actions)
                duo.closeness?.let { Close(it) }
            }
        }
    }
}

@Composable
private fun Members(state: DuoState, actions: DuoActions) {
    Text(stringResource(R.string.duo_who), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    val members = state.members
    if (members?.isEmpty() == true) Panel { Hint(stringResource(R.string.duo_nobody)) } else Hint(stringResource(R.string.duo_public))
    if (!members.isNullOrEmpty()) RowCard(members, { it.id }) { MemberRow(it) { actions.onMember(it) } }
    when {
        state.failed -> StateCard(stringResource(R.string.entry_search_failed), actions.onMore)
        state.loading -> KaiLoading(stringResource(R.string.duo_reading), KaiFace.SEARCHING, small = members != null)
        state.next != null -> SecondaryButton(onClick = actions.onMore, Modifier.fillMaxWidth()) { Text(stringResource(R.string.feed_more)) }
    }
}

/** Kai pour la personne, avec sa tenue, à côté de l'autre. */
@Composable
private fun Faces(member: PersonLink) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally)) {
    Face(stringResource(R.string.duo_you)) {
        val outfit = LocalOutfit.current
        Kai(KaiFace.HAPPY.takeIf { outfit == null }, Modifier.size(72.dp), outfit?.let { painterResource(it) })
    }
    // Décoratif : le nom est écrit dessous
    Face(member.name) { AsyncImage(member.picture, null, Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop) }
}

@Composable
private fun Face(name: String, picture: @Composable () -> Unit) = Column(Modifier.width(112.dp).heightIn(min = 104.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    picture()
    Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Common(state: DuoState, member: PersonLink, actions: DuoActions) {
    val items = state.duo?.items.orEmpty()
    if (items.isEmpty()) {
        Panel {
            Text(stringResource(R.string.duo_none), style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(R.string.duo_none_text, member.name))
        }
        return
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Text(pluralStringResource(R.plurals.duo_common, items.size, items.size), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.duo_common_text, member.name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
    state.pick?.let { pick ->
        Panel(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(stringResource(R.string.duo_picked), style = MaterialTheme.typography.labelMedium, color = Palette.Butter)
            Anime(pick.card, actions.onOpen)
        }
    }
    PrimaryButton(onClick = actions.onPick, Modifier.fillMaxWidth()) {
        SmallIcon(R.drawable.ic_dice, null, 16.dp, Palette.OnFill)
        Text(stringResource(if (state.pick == null) R.string.duo_pick else R.string.duo_pick_again), modifier = Modifier.padding(start = 8.dp))
    }
    RowCard(items, { it.card.id }) { Anime(it.card, actions.onOpen) }
}

@Composable
private fun Anime(card: RecoCard, onOpen: (String) -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(aniListPage(card.id)) }.padding(vertical = 8.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    SmallCover(card.cover, title = card.title)
    Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
        Text(card.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val episodes = card.episodes?.takeIf { it > 1 }?.let { pluralStringResource(R.plurals.entry_episodes, it, it) }
        Text(listOfNotNull(card.format?.let { formatText(it) }, card.year?.toString(), episodes).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Close(closeness: Closeness) = Panel {
    Text(stringResource(R.string.duo_close, closeness.percent), style = MaterialTheme.typography.titleMedium)
    // Décorative : le pourcentage est écrit
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.fillMaxWidth(closeness.percent / 100f).height(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
    }
    Hint(pluralStringResource(R.plurals.duo_close_text, closeness.rated, closeness.rated))
}
