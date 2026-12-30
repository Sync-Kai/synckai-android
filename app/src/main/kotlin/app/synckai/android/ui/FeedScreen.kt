package app.synckai.android.ui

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

/** Fil d'activité. `tabs` : le choix du fil, sous le titre ; `hint` : ce que montre ce fil ; `picture` : l'image de la personne, quand le fil ne la donne pas. */
@Composable
fun FeedScreen(state: FeedState, now: Long, actions: FeedActions, hint: String? = null, picture: String? = null, tabs: @Composable () -> Unit) = LazyColumn(
    modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    item { ScreenTitle(stringResource(R.string.nav_activity)) }
    item { tabs() }
    if (hint != null) item { Hint(hint) }
    val items = state.items
    if (items == null && !state.failed) item { KaiLoading(stringResource(R.string.feed_loading)) }
    if (state.failed && items == null) item { StateCard(stringResource(R.string.entry_search_failed), actions.onRefresh) }
    if (items?.isEmpty() == true) item { Hint(stringResource(R.string.feed_empty)) }
    items(items.orEmpty(), key = { it.id }) { FeedRow(it, now, actions, picture) }
    if (state.failed && items != null) item {
        Hint(stringResource(R.string.entry_search_failed))
        // En bas du fil, c'est la suite qui manque
        RetryAfterBreather(if (state.before != null) actions.onMore else actions.onRefresh)
    }
    if (state.before != null) item { SecondaryButton(onClick = actions.onMore, Modifier.fillMaxWidth(), enabled = !state.loading) { Text(stringResource(if (state.loading) R.string.feed_loading else R.string.feed_more)) } }
}

/** `onTalk` : `null` dans la page des commentaires. */
@Composable
internal fun FeedRow(item: FeedItem, now: Long, actions: FeedActions, picture: String? = null, onTalk: (() -> Unit)? = { actions.onTalk(item) }) = Surface(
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
        if (text != null) FreeText(item.id, text)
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
