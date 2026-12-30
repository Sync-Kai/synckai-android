package app.synckai.android.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.collapse
import androidx.compose.foundation.layout.Box
import kotlin.math.roundToInt
import app.synckai.android.core.list.spread
import app.synckai.android.core.list.byAnime
import app.synckai.android.core.list.FeedStep
import app.synckai.android.core.list.FeedGroup
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import app.synckai.android.ui.theme.Palette
import app.synckai.android.core.list.readableReply
import app.synckai.android.core.list.hasSpoiler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.foundation.combinedClickable
import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.text.RelativeDateTimeFormatter.Direction
import android.icu.text.RelativeDateTimeFormatter.RelativeUnit
import android.icu.util.ULocale
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.core.list.FeedAction
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.Like
import app.synckai.android.R
import app.synckai.android.service.FeedState
import coil3.compose.AsyncImage
import java.util.Locale

private const val MINUTE_MS = 60_000L

class FeedActions(val onRefresh: () -> Unit = {}, val onMore: () -> Unit = {}, val onAnime: (Int) -> Unit = {}, val onMember: (Int) -> Unit = {}, val onLike: (FeedItem) -> Unit = {}, val onTalk: (FeedItem) -> Unit = {}, val onLikers: (FeedItem) -> Unit = {})

/** Les synchros de SyncKai, puis les deux fils d'AniList. Avec MyAnimeList seul, les deux derniers montrent son fil. */
enum class ActivityTab { SYNCKAI, FOLLOWING, GLOBAL }

@Composable
fun ActivityTabs(shown: ActivityTab, mal: Boolean = false, bubble: Bubble = remember { Bubble(shown.ordinal) }, onSelect: (ActivityTab) -> Unit) {
    val feeds = if (mal) listOf(Tracker.MAL.label) else listOf(stringResource(R.string.feed_following), stringResource(R.string.feed_global))
    Segmented(listOf(stringResource(R.string.app_name)) + feeds, shown.ordinal.coerceAtMost(feeds.size), bubble = bubble) { onSelect(ActivityTab.entries[it]) }
}

/** Fil d'activité. `tabs` : le choix du fil, sous le titre ; `hint` : ce que montre ce fil ; `picture` : l'image de la personne, quand le fil ne la donne pas ; `onByAnime` : `null` quand le fil n'a que la personne, sans rien à ranger. */
@Composable
fun FeedScreen(state: FeedState, now: Long, actions: FeedActions, hint: String? = null, picture: String? = null, byAnime: Boolean = false, onByAnime: ((Boolean) -> Unit)? = null, tabs: @Composable () -> Unit) {
    val groups = remember(state.items, byAnime) { if (byAnime) state.items?.byAnime() else null }
    // Un seul anime ouvert à la fois
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.nav_activity)) }
        item { tabs() }
        if (hint != null) item { Hint(hint) }
        if (onByAnime != null) item {
            Row(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp)) {
                ChoiceChip(stringResource(R.string.feed_by_anime), byAnime) { onByAnime(true) }
                ChoiceChip(stringResource(R.string.feed_in_order), !byAnime) { onByAnime(false) }
            }
        }
        val items = state.items
        if (items == null && !state.failed) item { KaiLoading(stringResource(R.string.feed_loading)) }
        if (state.failed && items == null) item { StateCard(stringResource(R.string.entry_search_failed), actions.onRefresh) }
        if (items?.isEmpty() == true) item { Hint(stringResource(R.string.feed_empty)) }
        if (groups != null) items(groups, key = { it.last.anime }) { group -> FeedGroupCard(group, now, actions, group.last.anime == open) { open = group.last.anime.takeIf { it != open } } }
        else items(items.orEmpty(), key = { it.id }) { FeedRow(it, now, actions, picture) }
        if (state.failed && items != null) item {
            Hint(stringResource(R.string.entry_search_failed))
            // En bas du fil, c'est la suite qui manque
            RetryAfterBreather(if (state.before != null) actions.onMore else actions.onRefresh)
        }
        if (state.before != null) item { SecondaryButton(onClick = actions.onMore, Modifier.fillMaxWidth(), enabled = !state.loading) { Text(stringResource(if (state.loading) R.string.feed_loading else R.string.feed_more)) } }
    }
}

private val AVATAR = 28.dp

/** Un anime et ceux qui le regardent, replié : qui en est où. Ouvert, chacun a sa ligne. */
@Composable
private fun FeedGroupCard(group: FeedGroup, now: Long, actions: FeedActions, open: Boolean, onToggle: () -> Unit) = Surface(
    Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = if (isOpen(group.last.anime)) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle).semantics {
            val toggle = { onToggle(); true }
            if (open) collapse(action = toggle) else expand(action = toggle)
        }.padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            SmallCover(group.last.cover, Modifier.align(Alignment.Top), anime = group.last.anime, title = group.last.title)
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(group.last.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    group.total?.let { Text(stringResource(R.string.review_episodes, it), style = MaterialTheme.typography.labelSmall, color = muted) }
                }
                Track(group)
                Text(standing(group), style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Box(Modifier.rotate(if (open) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, muted) }
        }
        if (open) Column(Modifier.padding(start = 12.dp, end = 4.dp)) {
            group.steps.forEach { step ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Step(step.item, now, actions)
                if (step.older.isNotEmpty()) {
                    var all by rememberSaveable(step.item.id) { mutableStateOf(false) }
                    // Leurs « J'aime » et leurs commentaires ne se verraient nulle part ici
                    if (all) step.older.forEach { Step(it, now, actions) }
                    else PlainButton(onClick = { all = true }) { Text(pluralStringResource(R.plurals.feed_older, step.older.size, step.older.size)) }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PlainButton(onClick = { actions.onAnime(group.last.anime) }) { Text(stringResource(R.string.series_open_entry)) }
        }
    }
}

/** Les images des membres, à leur épisode, le long de la série. Décoratif : la phrase du dessous et les lignes disent la même chose. */
@Composable
private fun Track(group: FeedGroup) {
    val shown = group.steps.filter { it.episode != null }.sortedBy { it.episode }
    if (shown.isEmpty()) return
    val end = maxOf(group.total ?: 0, group.seen ?: 0, shown.last().episode ?: 0, 2)
    val seen = group.seen
    val line = MaterialTheme.colorScheme.outlineVariant
    val done = MaterialTheme.colorScheme.secondary
    val ground = MaterialTheme.colorScheme.surface
    fun share(episode: Int) = (episode - 1).coerceAtLeast(0) / (end - 1f)
    Layout(
        content = {
            shown.forEach { step ->
                AsyncImage(step.item.member?.picture, null, Modifier.size(AVATAR).border(2.dp, if (step.item.mine) done else ground, CircleShape).padding(2.dp).clip(CircleShape).background(line), contentScale = ContentScale.Crop)
            }
        },
        modifier = Modifier.fillMaxWidth().height(AVATAR).drawBehind {
            val (thick, half) = 4.dp.toPx() to AVATAR.toPx() / 2
            drawLine(line, Offset(half, half), Offset(size.width - half, half), thick, StrokeCap.Round)
            if (seen != null && seen > 0) drawLine(done, Offset(half, half), Offset(half + (size.width - 2 * half) * share(seen), half), thick, StrokeCap.Round)
        },
    ) { images, constraints ->
        val width = constraints.maxWidth
        val placed = images.map { it.measure(Constraints()) }
        val places = shown.map { share(it.episode ?: 0) * (width - AVATAR.roundToPx()) }.spread(18.dp.toPx(), (width - AVATAR.roundToPx()).toFloat())
        layout(width, AVATAR.roundToPx()) { placed.forEachIndexed { i, image -> image.placeRelative(places[i].roundToInt(), 0) } }
    }
}

/** « Devant toi : Léa, Nora +1 », ou ce que le dernier a fait quand aucun épisode n'est connu. */
@Composable
private fun standing(group: FeedGroup): String {
    val names: (List<FeedStep>) -> String = { steps -> steps.take(2).joinToString(", ") { it.item.member?.name.orEmpty() } + if (steps.size > 2) " +${steps.size - 2}" else "" }
    return when {
        group.others.none { it.episode != null } -> "${if (group.last.mine) stringResource(R.string.feed_you) else group.last.member?.name.orEmpty()} · ${actionText(group.last)}"
        group.seen == null -> stringResource(R.string.feed_not_listed)
        group.ahead.isNotEmpty() -> stringResource(R.string.feed_ahead, names(group.ahead))
        group.level.isNotEmpty() -> stringResource(R.string.feed_level, names(group.level))
        else -> stringResource(R.string.feed_leading)
    }
}

@Composable
private fun Step(item: FeedItem, now: Long, actions: FeedActions) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val member = item.member ?: return@Row
    Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { actions.onMember(member.id) }.padding(vertical = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        AsyncImage(member.picture, null, Modifier.size(AVATAR).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant), contentScale = ContentScale.Crop)
        Column {
            Text(if (item.mine) stringResource(R.string.feed_you) else member.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${actionText(item)} · ${agoText(now - item.at, LocalConfiguration.current.locales[0])}", style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
    LikeButton(item.like, { actions.onLikers(item) }) { actions.onLike(item) }
    CountButton(R.drawable.ic_comment, item.replies, stringResource(R.string.feed_comments), muted, Modifier.clickable(role = Role.Button) { actions.onTalk(item) })
}

/** `onTalk` : `null` dans la page des commentaires. */
@Composable
internal fun FeedRow(item: FeedItem, now: Long, actions: FeedActions, picture: String? = null, shielded: Boolean = false, onTalk: (() -> Unit)? = { actions.onTalk(item) }) = Surface(
    Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = if (isOpen(item.anime)) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val member = item.member
        val open = if (member == null) Modifier else Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { actions.onMember(member.id) }
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).then(open), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            // Décoratif : le nom est écrit à côté
            AsyncImage(member?.picture ?: picture, null, Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant), contentScale = ContentScale.Crop)
            Text(if (member == null || item.mine) stringResource(R.string.feed_you) else member.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(agoText(now - item.at, LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelSmall, color = muted)
        }
        val text = item.text
        var read by rememberSaveable(item.id) { mutableStateOf(false) }
        if (text != null && shielded && !item.mine && !read) HiddenText { read = true }
        else if (text != null) FreeText(item.id, text)
        else Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(item.anime != 0, role = Role.Button) { actions.onAnime(item.anime) }.padding(vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            SmallCover(item.cover, anime = item.anime, title = item.title)
            Column(Modifier.weight(1f)) {
                Text(actionText(item), style = MaterialTheme.typography.bodySmall, color = muted)
                Text(item.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (member != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LikeButton(item.like, { actions.onLikers(item) }) { actions.onLike(item) }
            if (onTalk != null) CountButton(R.drawable.ic_comment, item.replies, stringResource(R.string.feed_comments), muted, Modifier.clickable(role = Role.Button, onClick = onTalk))
        }
    }
}

/** Texte d'un membre : un spoiler reste caché jusqu'à ce qu'on le demande. */
@Composable
private fun FreeText(id: Int, text: String) {
    var spoilers by rememberSaveable(id) { mutableStateOf(false) }
    Text(readableReply(text, spoilers), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
    if (!spoilers && hasSpoiler(text)) PlainButton(onClick = { spoilers = true }) { Text(stringResource(R.string.talk_spoiler)) }
}

/** Un appui long montre qui aime, s'il y a quelqu'un. */
@Composable
internal fun LikeButton(like: Like, onLikers: () -> Unit, onLike: () -> Unit) = CountButton(
    if (like.mine) R.drawable.ic_heart_full else R.drawable.ic_heart,
    like.count,
    stringResource(R.string.feed_like),
    if (like.mine) Palette.Sakura else MaterialTheme.colorScheme.onSurfaceVariant,
    Modifier.combinedClickable(
        role = Role.Switch,
        onLongClickLabel = stringResource(R.string.feed_likers_show).takeIf { like.count > 0 },
        // Toujours là : sans lui, relâcher un appui long aimerait
        onLongClick = { if (like.count > 0) onLikers() },
        onClick = onLike,
    ).semantics { toggleableState = ToggleableState(like.mine) },
)

/** Icône et compte, sans « 0 ». `modifier` : ce que fait l'appui. */
@Composable
private fun CountButton(@DrawableRes icon: Int, count: Int, label: String, color: Color, modifier: Modifier) = Row(
    Modifier.clip(CircleShape).then(modifier).heightIn(min = 48.dp).widthIn(min = 48.dp).padding(horizontal = 8.dp).semantics { contentDescription = label },
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    SmallIcon(icon, null, 20.dp, color)
    if (count > 0) Text("$count", style = MaterialTheme.typography.labelMedium, color = color)
}

@Composable
private fun actionText(item: FeedItem): String {
    // « 5 - 7 » chez AniList
    val episodes = item.episodes?.replace(" - ", "–")
    return when (item.action) {
        // Son texte prend cette place
        FeedAction.STATUS -> ""
        FeedAction.READ -> stringResource(R.string.feed_read, episodes.orEmpty())
        FeedAction.TO_READ -> stringResource(R.string.feed_to_read)
        FeedAction.WATCHED -> if (episodes == null) stringResource(R.string.nav_watching) else stringResource(if ('–' in episodes) R.string.feed_watched_many else R.string.feed_watched, episodes)
        FeedAction.REWATCHED_EPISODE -> if (episodes == null) stringResource(R.string.feed_rewatched) else stringResource(if ('–' in episodes) R.string.feed_rewatched_many else R.string.feed_rewatched_episode, episodes)
        FeedAction.COMPLETED -> stringResource(R.string.feed_completed)
        FeedAction.PLANNED -> stringResource(R.string.feed_planned)
        FeedAction.DROPPED -> stringResource(R.string.feed_dropped)
        FeedAction.PAUSED -> stringResource(R.string.feed_paused)
        FeedAction.REWATCHED -> stringResource(R.string.feed_rewatched)
    }
}

/** « il y a 5 min », dans la langue de SyncKai. Une horloge en retard ne donne pas une date à venir. */
internal fun agoText(ms: Long, locale: Locale): String {
    val formatter = RelativeDateTimeFormatter.getInstance(ULocale.forLocale(locale), null, RelativeDateTimeFormatter.Style.SHORT, DisplayContext.CAPITALIZATION_NONE)
    val minutes = (ms / MINUTE_MS).coerceAtLeast(0)
    return when {
        minutes < 1 -> formatter.format(Direction.PLAIN, RelativeDateTimeFormatter.AbsoluteUnit.NOW)
        minutes < 60 -> formatter.format(minutes.toDouble(), Direction.LAST, RelativeUnit.MINUTES)
        minutes < 24 * 60 -> formatter.format((minutes / 60).toDouble(), Direction.LAST, RelativeUnit.HOURS)
        else -> formatter.format((minutes / (24 * 60)).toDouble(), Direction.LAST, RelativeUnit.DAYS)
    }
}
