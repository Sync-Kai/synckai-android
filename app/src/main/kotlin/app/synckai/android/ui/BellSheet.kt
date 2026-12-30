package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.BellItem
import app.synckai.android.core.list.BellKind
import app.synckai.android.core.list.FeedItem
import app.synckai.android.service.BellState
import coil3.compose.AsyncImage

class BellActions(
    val onClose: () -> Unit = {},
    val onMore: () -> Unit = {},
    val onAnime: (Int) -> Unit = {},
    val onMember: (Int) -> Unit = {},
    val onTalk: (FeedItem) -> Unit = {},
    val onPage: (String) -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BellSheet(state: BellState, now: Long, own: Boolean, actions: BellActions) = ModalBottomSheet(
    onDismissRequest = actions.onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { BellList(state, now, own, actions) }

/** Notifications, les plus récentes d'abord. `own` : celles de SyncKai, quand le service ne donne pas les siennes. */
@Composable
fun BellList(state: BellState, now: Long, own: Boolean, actions: BellActions) = LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
    item { Text(stringResource(R.string.bell_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
    if (own) item { Box(Modifier.padding(top = 4.dp, bottom = 8.dp)) { Hint(stringResource(R.string.bell_own)) } }
    if (state.items?.isEmpty() == true) item { Box(Modifier.padding(vertical = 8.dp)) { Hint(stringResource(R.string.bell_empty)) } }
    itemsIndexed(state.items.orEmpty(), key = { _, item -> "${item.kind}-${item.id}" }) { index, item -> BellRow(item, index < state.fresh, now, actions) }
    when {
        state.failed -> item { StateCard(stringResource(R.string.entry_search_failed), actions.onMore) }
        state.loading -> item { KaiLoading(stringResource(R.string.bell_loading), small = state.items != null) }
        state.next != null -> item { SecondaryButton(onClick = actions.onMore, Modifier.fillMaxWidth()) { Text(stringResource(R.string.feed_more)) } }
    }
}

@Composable
private fun BellRow(item: BellItem, fresh: Boolean, now: Long, actions: BellActions) {
    val member = item.member
    val anime = item.anime
    val page = item.page
    val talk = item.talk
    val open: (() -> Unit)? = when {
        talk != null -> ({ actions.onTalk(talk) })
        anime != null -> ({ actions.onAnime(anime) })
        page != null -> ({ actions.onPage(page) })
        member != null -> ({ actions.onMember(member.id) })
        else -> null
    }
    val unread = stringResource(R.string.bell_new)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(MaterialTheme.shapes.small).clickable(open != null, role = Role.Button) { open?.invoke() }
            .semantics { if (fresh) stateDescription = unread }.padding(vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        // Décoratifs : le nom ou le titre est écrit à côté
        if (member != null) AsyncImage(member.picture, null, Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant), contentScale = ContentScale.Crop)
        else if (item.title != null) SmallCover(item.cover)
        else SmallIcon(R.drawable.ic_bell, null, 24.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(bellText(item), style = MaterialTheme.typography.bodyMedium)
            Text(agoText(now - item.at, LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (fresh) Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
    }
}

@Composable
private fun bellText(item: BellItem): String {
    val title = item.title.orEmpty()
    val name = item.member?.name.orEmpty()
    return when (item.kind) {
        BellKind.EPISODE -> stringResource(R.string.episode_new_title, item.episode ?: 0, title)
        BellKind.SEQUEL -> stringResource(R.string.sequel_new_title, title)
        BellKind.RELATED -> stringResource(R.string.bell_related, title)
        BellKind.CHANGED -> stringResource(R.string.bell_changed, title)
        BellKind.REMOVED -> stringResource(R.string.bell_removed, title)
        BellKind.FOLLOW -> stringResource(R.string.bell_follow, name)
        BellKind.FOLLOW_REQUEST -> stringResource(R.string.bell_follow_request, name)
        BellKind.FOLLOW_ACCEPTED -> stringResource(R.string.bell_follow_accepted, name)
        BellKind.MESSAGE -> stringResource(R.string.bell_message, name)
        BellKind.MENTION -> stringResource(R.string.bell_mention, name)
        BellKind.REPLY -> stringResource(R.string.bell_reply, name)
        BellKind.REPLY_TOO -> stringResource(R.string.bell_reply_too, name)
        BellKind.LIKE -> stringResource(R.string.bell_like, name)
        BellKind.REPLY_LIKE -> stringResource(R.string.bell_reply_like, name)
        BellKind.FORUM_REPLY -> stringResource(R.string.bell_forum_reply, name)
        BellKind.FORUM_LIKE -> stringResource(R.string.bell_forum_like, name)
        BellKind.OTHER -> stringResource(R.string.bell_other)
    }
}
