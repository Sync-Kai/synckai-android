package app.synckai.android.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Friend
import app.synckai.android.core.list.Talks
import app.synckai.android.core.list.Topic
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.ui.theme.Palette
import kotlin.math.roundToInt

private const val FEW_FRIENDS = 5
private const val FEW_TALKS = 8

/** Sujets montrés à la fois. */
private const val MOST_TOPICS = 15

/** AniList n'en donne pas plus d'un coup. */
private const val MOST_FRIENDS = 50

/** Bloc qui se déplie d'un appui sur sa première ligne. */
@Composable
internal fun Unfolding(open: Boolean, onToggle: () -> Unit, head: @Composable RowScope.() -> Unit, always: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onToggle).semantics { if (open) collapse { onToggle(); true } else expand { onToggle(); true } }.heightIn(min = 48.dp).padding(12.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                head()
                Box(Modifier.rotate(if (open) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (always != null || open) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                always?.invoke(this)
                if (open) content()
            }
        }
    }

/** Les membres suivis qui ont cet anime. `score` : la moyenne d'AniList, sur 100 ; `seen` : où en est la personne. */
@Composable
internal fun FriendsCard(friends: List<Friend>, seen: Int?, score: Int?, onMember: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var all by rememberSaveable { mutableStateOf(false) }
    Unfolding(open, { open = !open }, {
        SmallIcon(R.drawable.ic_users, null, 20.dp, MaterialTheme.colorScheme.secondary)
        Text(stringResource(R.string.friends_title), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        if (!open) FaceStack(friends.take(3).map { it.member })
        Text(numberText(friends.size) + if (friends.size >= MOST_FRIENDS) "+" else "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }) {
        val scores = friends.filterNot { it.ahead(seen) }.mapNotNull { it.score }
        if (scores.isNotEmpty()) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            Tile("★ " + numberText((scores.average() * 10).roundToInt() / 10.0), pluralStringResource(R.plurals.friends_scores, scores.size, scores.size), Modifier.weight(1f))
            if (score != null) Tile("★ " + numberText(score / 10.0), stringResource(R.string.friends_everyone), Modifier.weight(1f))
        }
        Column { (if (all) friends else friends.take(FEW_FRIENDS)).forEach { FriendRow(it, seen, scores.isNotEmpty()) { onMember(it.member.id) } } }
        val rest = friends.size - FEW_FRIENDS
        if (rest > 0) PlainButton(onClick = { all = !all }, Modifier.fillMaxWidth()) { Text(if (all) stringResource(R.string.page_less) else pluralStringResource(R.plurals.friends_more, rest, rest)) }
    }
}

@Composable
private fun FriendRow(friend: Friend, seen: Int?, scored: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    val ahead = friend.ahead(seen)
    FaceStack(listOf(friend.member))
    Text(friend.member.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    Text(friendText(friend, seen), style = MaterialTheme.typography.labelMedium, color = if (ahead) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    // La colonne reste droite, notée ou non ; sans aucune note, pas de colonne
    if (scored) Text(friend.score?.takeUnless { ahead }?.let { "★ " + numberText(it) }.orEmpty(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.widthIn(min = 44.dp))
}

/** Sans dire jusqu'où il est allé quand il est devant. */
@Composable
private fun friendText(friend: Friend, seen: Int?): String {
    val episode = if (friend.progress > 0) stringResource(R.string.episode_number, friend.progress) else null
    return when (friend.status) {
        ListStatus.CURRENT -> when {
            friend.ahead(seen) -> stringResource(R.string.friend_ahead)
            episode == null -> stringResource(R.string.friend_current)
            friend.progress == seen -> stringResource(R.string.friend_level)
            else -> episode
        }
        ListStatus.PAUSED, ListStatus.DROPPED -> listOfNotNull(stringResource(if (friend.status == ListStatus.PAUSED) R.string.friend_paused else R.string.friend_dropped), episode.takeUnless { friend.ahead(seen) }).joinToString(" · ")
        ListStatus.COMPLETED -> stringResource(R.string.friend_completed)
        ListStatus.REPEATING -> stringResource(R.string.friend_repeating)
        ListStatus.PLANNING -> stringResource(R.string.friend_planning)
    }
}

/** Les sujets du forum : celui du dernier épisode vu d'abord. `shield` : un épisode pas encore vu le dit, et ses commentaires resteront cachés. */
@Composable
internal fun TalksCard(talks: Talks, seen: Int?, now: Long, shield: Boolean, more: Boolean, onTalk: (Topic, Boolean) -> Unit, onAll: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val last = talks.last(seen)
    val first: (@Composable ColumnScope.() -> Unit)? = if (last == null) null else ({ LastTalk(last, now) { onTalk(last, false) } })
    Unfolding(open, { open = !open }, {
        SmallIcon(R.drawable.ic_comment, null, 20.dp, MaterialTheme.colorScheme.secondary)
        Text(stringResource(R.string.talks_title), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        if (last == null || talks.episodes.size > 1) Text(numberText(talks.episodes.size + talks.others.size) + if (more) "+" else "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }, first) {
        var all by rememberSaveable { mutableStateOf(false) }
        val episodes = talks.episodes.filterNot { it == last }
        val across = if (LocalDensity.current.fontScale < LARGE_TEXT) 4 else 2
        (if (all) episodes else episodes.take(FEW_TALKS)).chunked(across).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                row.forEach { topic ->
                    val ahead = shield && topic.ahead(seen)
                    EpisodeTalk(topic, ahead, Modifier.weight(1f)) { onTalk(topic, ahead) }
                }
                repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (episodes.size > FEW_TALKS) PlainButton(onClick = { all = !all }, Modifier.fillMaxWidth()) { Text(stringResource(if (all) R.string.page_less else R.string.page_show_all)) }
        if (talks.others.isNotEmpty()) Others(talks.others, more) { onTalk(it, shield && it.ahead(seen)) }
        PlainButton(onClick = onAll) {
            Text(stringResource(R.string.friends_all), Modifier.padding(end = 8.dp))
            SmallIcon(R.drawable.ic_external, null, 14.dp)
        }
    }
}

@Composable
private fun LastTalk(topic: Topic, now: Long, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button, onClick = onClick).padding(12.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Text(listOfNotNull(topic.episodes?.let { episodesText(it) }, pluralStringResource(R.plurals.talks_replies, topic.replies, topic.replies)).joinToString(" · "), style = MaterialTheme.typography.labelLarge)
        if (topic.repliedAt > 0) Text(stringResource(R.string.talks_last, agoText(now - topic.repliedAt, LocalConfiguration.current.locales[0])), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Box(Modifier.rotate(-90f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun EpisodeTalk(topic: Topic, ahead: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val range = topic.episodes ?: return
    val unseen = stringResource(R.string.talks_unseen)
    val label = episodesText(range) + ", " + if (ahead) unseen else pluralStringResource(R.plurals.talks_replies, topic.replies, topic.replies)
    Column(
        modifier.clip(MaterialTheme.shapes.small).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = label }.heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 8.dp),
        Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.talks_short, range.text()), style = MaterialTheme.typography.labelLarge, color = if (ahead) muted else MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIcon(if (ahead) R.drawable.ic_shield else R.drawable.ic_comment, null, 12.dp, if (ahead) Palette.Mint else muted)
            Text(if (ahead) unseen else numberText(topic.replies), style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Repliés : leurs titres peuvent révéler la suite. */
@Composable
private fun Others(topics: List<Topic>, more: Boolean, onTopic: (Topic) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableIntStateOf(MOST_TOPICS) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { open = !open }.semantics { if (open) collapse { open = false; true } else expand { open = true; true } }.heightIn(min = 48.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.talks_others) + " · " + numberText(topics.size) + if (more) "+" else "", style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.talks_others_hint), style = MaterialTheme.typography.bodySmall, color = muted)
        }
        Box(Modifier.rotate(if (open) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, muted) }
    }
    if (open) Column { topics.take(shown).forEach { topic ->
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { onTopic(topic) }.heightIn(min = 48.dp).padding(vertical = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(topic.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(numberText(topic.replies), style = MaterialTheme.typography.labelMedium, color = muted)
            SmallIcon(R.drawable.ic_comment, null, 14.dp, muted)
        }
    }
        if (topics.size > shown) PlainButton(onClick = { shown += MOST_TOPICS }) { Text(stringResource(R.string.feed_more)) }
    }
}

private fun IntRange.text() = if (first == last) "$first" else "$first–$last"

/** « Épisode 7 », « Ép. 1–4 ». */
@Composable
internal fun episodesText(range: IntRange): String = if (range.first == range.last) stringResource(R.string.episode_number, range.first) else stringResource(R.string.talks_short, range.text())
