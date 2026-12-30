package app.synckai.android.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.draw.rotate
import app.synckai.android.service.RecoSource
import app.synckai.android.core.list.Friend
import java.time.ZoneId
import java.time.Instant
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import coil3.request.crossfade
import coil3.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.PlatformLink
import app.synckai.android.core.list.RecoCard
import app.synckai.android.core.list.RecoFilter
import app.synckai.android.core.list.RecoFormat
import app.synckai.android.core.list.RecoItem
import app.synckai.android.core.list.RecoReason
import app.synckai.android.service.RecoState
import app.synckai.android.ui.theme.Palette
import app.synckai.android.ui.theme.coverColor
import coil3.compose.AsyncImage
import java.text.NumberFormat

private const val MAX_GENRES = 8

/** Les visages montrés avant de déplier. */
private const val MAX_FANS = 6

/** Actions de « Pour toi ». */
class ForYouActions(
    val onBack: () -> Unit = {},
    val onFilter: (RecoFilter) -> Unit = {},
    val onAnother: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onUndo: () -> Unit = {},
    val onRestore: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onSource: (RecoSource) -> Unit = {},
    /** Le profil d'un membre suivi. */
    val onMember: (Int) -> Unit = {},
    /** « À deux ». */
    val onDuo: () -> Unit = {},
)

/** Une suggestion à la fois, tirée d'après les notes, ou un anime de « À regarder ». */
@Composable
fun ForYouScreen(state: RecoState, actions: ForYouActions) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(), vertical = 16.dp),
    Arrangement.spacedBy(16.dp),
) {
    BackLine(stringResource(R.string.nav_watching), stringResource(R.string.reco_title), actions.onBack)
    Segmented(listOf(stringResource(R.string.reco_new), stringResource(R.string.reco_own), stringResource(R.string.reco_friends)), state.source.ordinal) { actions.onSource(RecoSource.entries[it]) }
    if (state.source == RecoSource.OWN) SecondaryButton(onClick = actions.onDuo, Modifier.fillMaxWidth()) {
        SmallIcon(R.drawable.ic_user, null, 16.dp)
        Text(stringResource(R.string.duo_open), modifier = Modifier.padding(start = 8.dp))
    }
    val item = state.current
    when {
        state.failed -> StateCard(stringResource(R.string.reco_failed), actions.onRetry)
        state.loading -> KaiLoading(stringResource(if (state.own) R.string.reco_own_loading else R.string.reco_loading))
        else -> {
            if (state.cold) Panel {
                Text(stringResource(R.string.reco_cold_title), style = MaterialTheme.typography.titleMedium)
                Hint(stringResource(R.string.reco_cold_text))
                if (item != null) Text(stringResource(R.string.reco_cold_meanwhile), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            Filters(state, actions.onFilter)
            if (item == null) Empty(state, actions) else Suggestion(item, state, actions)
            if (state.previous.isNotEmpty()) Previous(state.previous, actions.onOpen)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filters(state: RecoState, onFilter: (RecoFilter) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val filter = state.filter
    Segmented(listOf(stringResource(R.string.reco_all), stringResource(R.string.reco_series), stringResource(R.string.reco_movies)), filter.format.ordinal) { onFilter(filter.copy(format = RecoFormat.entries[it])) }
    // Le genre choisi reste visible, même au-delà des premiers
    val genres = (state.genres.take(MAX_GENRES) + listOfNotNull(filter.genre)).distinct()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        genres.forEach { genre ->
            val on = genre == filter.genre
            Box(
                Modifier.heightIn(min = 32.dp).clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                    .border(1.dp, if (on) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .selectable(on, role = Role.Checkbox) { onFilter(filter.copy(genre = genre.takeUnless { on })) }.padding(horizontal = 12.dp),
                Alignment.Center,
            ) { Text(genreText(genre), style = MaterialTheme.typography.labelMedium, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** Le lot est épuisé, ou seulement ce que le filtre laisse passer. */
@Composable
private fun Empty(state: RecoState, actions: ForYouActions) = Panel {
    Text(stringResource(if (state.more) R.string.reco_empty else when (state.source) {
        RecoSource.NEW -> R.string.reco_empty
        RecoSource.OWN -> R.string.reco_own_empty
        RecoSource.FRIENDS -> R.string.reco_friends_empty
    }), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    if (state.more) SecondaryButton(onClick = { actions.onFilter(RecoFilter()) }) { Text(stringResource(R.string.reco_clear_filter)) } else if (!state.own) SecondaryButton(onClick = actions.onRestore) { Text(stringResource(R.string.reco_restore)) }
}

@Composable
private fun Suggestion(item: RecoItem, state: RecoState, actions: ForYouActions) {
    val card = item.card
    val spoken = when (val reason = item.reason) {
        null -> stringResource(R.string.reco_announce, card.title)
        else -> stringResource(if (reason.score == null) R.string.reco_announce_watched else R.string.reco_announce_rated, card.title, reason.title)
    }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        // Sans rien annoncer : « Ouvrir la fiche » le dit déjà à un lecteur d'écran
        Column(Modifier.pointerInput(card.id) { detectTapGestures { actions.onOpen(aniListPage(card.id)) } }) {
            Banner(card.banner, card.color)
            Details(card, spoken, item, state, actions)
        }
    }
}

@Composable
private fun Details(card: RecoCard, spoken: String, item: RecoItem, state: RecoState, actions: ForYouActions) = Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Décorative : le titre est écrit à côté
        AsyncImage(card.cover, null, Modifier.raised(36.dp).size(84.dp, 118.dp).perch(card.id, card.cover, color = card.color).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f).padding(top = 8.dp), Arrangement.spacedBy(4.dp)) {
            Text(
                card.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                // Un nouveau tirage est annoncé avec sa raison
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = spoken
                },
            )
            val episodes = card.episodes?.takeIf { it > 1 }?.let { pluralStringResource(R.plurals.entry_episodes, it, it) }
            Text(listOfNotNull(card.format?.let { formatText(it) }, card.year?.toString(), episodes).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            card.score?.let { Text("★ ${stringResource(R.string.series_score_value, NumberFormat.getInstance().format(it / 10.0))}", style = MaterialTheme.typography.labelMedium, color = Palette.Butter) }
        }
    }
    item.reason?.let { Reason(it, card.genres) }
    if (state.friends.isNotEmpty()) key(card.id) { Fans(state.friends, actions.onMember) }
    item.since?.let { Hint(stringResource(R.string.reco_own_since, dateFormatter("dMMMyyyy").format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())))) }
    if (card.links.isNotEmpty()) Where(card.links, actions.onOpen)
    RowActions { if (state.own) OwnChoices(card, actions) else if (state.dismissed) Dismissed(card.title, actions.onUndo) else Choices(card, state, actions) }
}

/** Remonte sur ce qui précède, sans laisser de vide en dessous. */
fun Modifier.raised(by: Dp) = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    val up = by.roundToPx()
    layout(placed.width, placed.height - up) { placed.place(0, -up) }
}

/** Image venue du réseau : en fondu plutôt que d'un coup. Déjà en mémoire, elle est là tout de suite. */
@Composable
fun fadingIn(url: String?): ImageRequest = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build()

/** Bannière d'AniList, ou la couleur dominante de l'affiche. */
@Composable
fun Banner(image: String?, color: String?) = Box(
    Modifier.fillMaxWidth().height(72.dp).background(coverColor(color) ?: Palette.Raised),
) {
    if (image != null) AsyncImage(fadingIn(image), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.surface))))
}

/** Qui a aimé, et sa note ; dépliée, avec les noms. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Fans(friends: List<Friend>, onMember: (Int) -> Unit) = Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant)) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.semantics { if (open) collapse { open = false; true } else expand { open = true; true } }.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Text(pluralStringResource(R.plurals.reco_fans, friends.size, friends.size), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Box(Modifier.rotate(if (open) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (open) friends.forEach { friend ->
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { onMember(friend.member.id) }.heightIn(min = 48.dp).padding(horizontal = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            FaceStack(listOf(friend.member))
            Text(friend.member.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            FanScore(friend)
        }
    } else FlowRow(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(16.dp), Arrangement.spacedBy(8.dp)) {
        friends.take(MAX_FANS).forEach { friend ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FaceStack(listOf(friend.member))
                FanScore(friend)
            }
        }
    }
}

@Composable
private fun FanScore(friend: Friend) = Text("★ " + numberText(friend.score ?: 0.0), style = MaterialTheme.typography.labelLarge, color = Palette.Butter)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Reason(reason: RecoReason, genres: List<String>) = Column(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)).padding(12.dp),
    Arrangement.spacedBy(8.dp),
) {
    Text(
        if (reason.score == null) stringResource(R.string.reco_because_watched, reason.title) else stringResource(R.string.reco_because_rated, reason.title, NumberFormat.getInstance().format(reason.score)),
        style = MaterialTheme.typography.bodySmall,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        reason.matched.forEach { label ->
            if (label !in genres) Pill(tagText(label)) else Text(
                genreText(label),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.Lavender,
                modifier = Modifier.background(Palette.Lavender.copy(alpha = if (Palette.light) 0.08f else 0.16f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Where(links: List<PlatformLink>, onOpen: (String) -> Unit, trailer: String? = null) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (links.isNotEmpty()) Text(stringResource(R.string.reco_where), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        links.forEach { link -> LinkPill(link.platform.label, { onOpen(link.url) }) { PlatformLogo(link.platform, 18.dp) } }
        trailer?.let { LinkPill(stringResource(R.string.page_trailer), { onOpen(it) }) { SmallIcon(R.drawable.ic_external, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}

@Composable
private fun LinkPill(text: String, onClick: () -> Unit, icon: @Composable () -> Unit) = Row(
    Modifier.heightIn(min = 36.dp).clip(CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    icon()
    Text(text, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun Choices(card: RecoCard, state: RecoState, actions: ForYouActions) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        val added = state.added
        if (added == null) PrimaryButton(onClick = actions.onAdd, Modifier.weight(1f), enabled = !state.busy) { Text(stringResource(if (state.notAdded) R.string.action_retry else R.string.announced_add), maxLines = 1) }
        else Row(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            SmallIcon(R.drawable.ic_check, null, 16.dp, Palette.Mint)
            Text(stringResource(R.string.announced_listed, stringResource(added.label)), style = MaterialTheme.typography.labelMedium, color = Palette.Mint)
        }
        val another = stringResource(R.string.reco_another_label)
        SecondaryButton(onClick = actions.onAnother, Modifier.weight(1f).semantics { contentDescription = another }, enabled = !state.busy) {
            SmallIcon(R.drawable.ic_dice, null, 16.dp)
            Text(stringResource(R.string.reco_another), maxLines = 1, modifier = Modifier.padding(start = 8.dp))
        }
    }
    if (state.notAdded) Text(stringResource(R.string.announced_not_added), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        if (state.added == null) PlainButton(onClick = actions.onDismiss, Modifier.weight(1f), enabled = !state.busy) { Text(stringResource(R.string.reco_dismiss)) }
        PlainButton(onClick = { actions.onOpen(aniListPage(card.id)) }, Modifier.weight(1f)) { Text(stringResource(R.string.series_open_entry)) }
    }
}

@Composable
private fun OwnChoices(card: RecoCard, actions: ForYouActions) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    PrimaryButton(onClick = { actions.onOpen(aniListPage(card.id)) }, Modifier.weight(1f)) { Text(stringResource(R.string.series_open_entry), maxLines = 1) }
    val another = stringResource(R.string.reco_own_another)
    SecondaryButton(onClick = actions.onAnother, Modifier.weight(1f).semantics { contentDescription = another }) {
        SmallIcon(R.drawable.ic_dice, null, 16.dp)
        Text(stringResource(R.string.reco_another), maxLines = 1, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun Dismissed(title: String, onUndo: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Text(stringResource(R.string.reco_dismissed, title), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
    SecondaryButton(onClick = onUndo) { Text(stringResource(R.string.reco_undo)) }
}

@Composable
private fun Previous(items: List<RecoItem>, onOpen: (String) -> Unit) {
    SectionTitle(stringResource(R.string.reco_previous))
    RowCard(items, { it.card.id }) { (card) ->
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(aniListPage(card.id)) }.padding(vertical = 8.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            SmallCover(card.cover, anime = card.id, title = card.title)
            Text(card.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
    }
}
