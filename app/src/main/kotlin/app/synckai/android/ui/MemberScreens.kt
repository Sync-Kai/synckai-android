package app.synckai.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.FeedItem
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.readableReply
import app.synckai.android.service.Chat
import app.synckai.android.service.MemberState
import app.synckai.android.service.Members
import app.synckai.android.service.MembersState

/** Suivre un membre et lui écrire. */
class BondActions(val onFollow: (Boolean) -> Unit = {}, val onRetry: () -> Unit = {}, val onMessage: () -> Unit = {})

/** Sous la carte d'un membre. Ne plus suivre se confirme : l'appui est vite parti. */
@Composable
internal fun BondRow(name: String, state: MemberState?, actions: BondActions) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    var leaving by rememberSaveable { mutableStateOf(false) }
    val bond = state?.bond
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val half = Modifier.weight(1f)
        when {
            bond?.following == true -> SecondaryButton(onClick = { leaving = true }, half, enabled = !state.busy) {
                SmallIcon(R.drawable.ic_check, null, 16.dp, MaterialTheme.colorScheme.secondary)
                Text(stringResource(R.string.member_following), Modifier.padding(start = 8.dp))
            }
            bond?.requested == true -> SecondaryButton(onClick = {}, half, enabled = false) { Text(stringResource(R.string.member_requested)) }
            else -> PrimaryButton(onClick = { if (bond == null) actions.onRetry() else actions.onFollow(true) }, half, enabled = state != null && !state.busy && (bond != null || state.failed)) { Text(stringResource(R.string.member_follow)) }
        }
        SecondaryButton(onClick = actions.onMessage, half) { Text(stringResource(R.string.member_message)) }
    }
    if (state?.unsent == true) Text(stringResource(R.string.chat_unconfirmed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    if (state?.failed == true) Text(stringResource(R.string.entry_search_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    else if (bond?.follower == true) Hint(stringResource(R.string.member_follows_you))
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false },
        title = { Text(stringResource(R.string.member_unfollow_title, name), style = MaterialTheme.typography.titleLarge) },
        text = { Text(stringResource(R.string.member_unfollow_text), style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            PrimaryButton(onClick = {
                leaving = false
                actions.onFollow(false)
            }) { Text(stringResource(R.string.member_unfollow)) }
        },
        dismissButton = { PlainButton(onClick = { leaving = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** `onTalk` : le message et ses réponses. */
class ChatActions(
    val onBack: () -> Unit = {},
    val onDraft: (String) -> Unit = {},
    val onPrivate: (Boolean) -> Unit = {},
    val onSend: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onTalk: (FeedItem) -> Unit = {},
    val onOpen: (String) -> Unit = {},
)

/** Ce que la personne et ce membre se sont écrit, le plus récent en haut, sous le champ. */
@Composable
fun ChatScreen(member: String, page: String, chat: Chat, now: Long, actions: ChatActions) = LazyColumn(
    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    item { BackLine(member, stringResource(R.string.chat_title), actions.onBack) }
    item { NewMessage(member, chat, actions) }
    val items = chat.items
    if (items?.isEmpty() == true) item { Hint(stringResource(R.string.chat_empty)) }
    items(items.orEmpty(), key = { it.id }) { Message(it, now) { actions.onTalk(it) } }
    if (chat.failed) item { StateCard(stringResource(R.string.entry_search_failed), actions.onRetry) }
    else if (chat.loading && items == null) item { KaiLoading(stringResource(R.string.chat_loading)) }
    item { PlainButton(onClick = { actions.onOpen(page) }) { Text(stringResource(R.string.talk_open)) } }
}

@Composable
private fun NewMessage(member: String, chat: Chat, actions: ChatActions) = Panel {
    OutlinedTextField(
        chat.draft,
        onValueChange = actions.onDraft,
        modifier = Modifier.fillMaxWidth(),
        enabled = !chat.sending,
        label = { Text(stringResource(R.string.chat_write, member)) },
        maxLines = 6,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.secondary,
            focusedLabelColor = MaterialTheme.colorScheme.secondary,
            cursorColor = MaterialTheme.colorScheme.secondary,
        ),
    )
    // Qui le lira se voit avant l'envoi
    SwitchRow(stringResource(R.string.chat_keep_private), chat.private, stringResource(if (chat.private) R.string.chat_private_text else R.string.chat_public_text)) { if (!chat.sending) actions.onPrivate(it) }
    if (chat.notSent) Text(stringResource(R.string.chat_not_sent), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        PlainButton(onClick = { actions.onOpen("https://anilist.co/forum/thread/14") }, Modifier.weight(1f)) { Text(stringResource(R.string.talk_terms)) }
        PrimaryButton(onClick = actions.onSend, enabled = chat.draft.isNotBlank() && !chat.sending) { Text(stringResource(R.string.chat_send)) }
    }
}

/** Les siens à droite, ceux du membre à gauche. */
@Composable
private fun Message(item: FeedItem, now: Long, onOpen: () -> Unit) = Box(Modifier.fillMaxWidth(), if (item.mine) Alignment.CenterEnd else Alignment.CenterStart) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.widthIn(max = 320.dp),
        shape = MaterialTheme.shapes.medium,
        color = if (item.mine) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(12.dp), Arrangement.spacedBy(4.dp)) {
            Text(readableReply(item.text.orEmpty()), style = MaterialTheme.typography.bodyMedium)
            val who = if (item.mine) stringResource(R.string.feed_you) else item.member?.name
            val replies = if (item.replies > 0) stringResource(R.string.feed_comments) + " : " + numberText(item.replies) else null
            Text(
                listOfNotNull(who, agoText(now - item.at, LocalConfiguration.current.locales[0]), stringResource(if (item.private) R.string.chat_private else R.string.chat_public), replies).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

class MembersActions(val onBack: () -> Unit = {}, val onKind: (Members) -> Unit = {}, val onType: (String) -> Unit = {}, val onMore: () -> Unit = {}, val onMember: (PersonLink) -> Unit = {})

/** Les personnes suivies, les abonnés, et n'importe quel membre par son nom. */
@Composable
fun MembersScreen(state: MembersState, actions: MembersActions) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(), vertical = 16.dp),
    Arrangement.spacedBy(16.dp),
) {
    BackLine(stringResource(R.string.nav_profile), stringResource(R.string.members_title), actions.onBack)
    CompactField(state.text, actions.onType, Modifier.fillMaxWidth(), stringResource(R.string.members_search), action = ImeAction.Search, icon = R.drawable.ic_search)
    val searching = state.text.isNotBlank()
    if (!searching) Segmented(listOf(stringResource(R.string.feed_following), stringResource(R.string.members_followers)), state.kind.ordinal) { actions.onKind(Members.entries[it]) }
    val items = state.items
    if (items?.isEmpty() == true) Panel { Hint(stringResource(if (searching) R.string.members_none else if (state.kind == Members.FOLLOWED) R.string.duo_nobody else R.string.members_no_follower)) }
    if (!items.isNullOrEmpty()) RowCard(items, { it.id }) { MemberRow(it) { actions.onMember(it) } }
    when {
        state.failed -> StateCard(stringResource(R.string.entry_search_failed), actions.onMore)
        state.loading -> KaiLoading(stringResource(R.string.members_loading), KaiFace.SEARCHING, small = items != null)
        state.next != null -> SecondaryButton(onClick = actions.onMore, Modifier.fillMaxWidth()) { Text(stringResource(R.string.feed_more)) }
    }
}

/** Entrée dans le profil. */
@Composable
internal fun MembersEntry(onOpen: () -> Unit) = Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        SmallIcon(R.drawable.ic_user, null, 20.dp, MaterialTheme.colorScheme.secondary)
        Text(stringResource(R.string.members_title), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.members_open), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
