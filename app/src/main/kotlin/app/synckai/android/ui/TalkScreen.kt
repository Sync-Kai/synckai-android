package app.synckai.android.ui

import androidx.compose.material3.LocalContentColor
import app.synckai.android.service.SynopsisTranslation
import app.synckai.android.core.list.together
import app.synckai.android.core.list.apart
import app.synckai.android.core.list.Topic
import androidx.compose.foundation.layout.Spacer
import app.synckai.android.ui.theme.Palette
import app.synckai.android.core.list.PersonLink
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.core.list.hasSpoiler
import app.synckai.android.core.list.readableReply
import app.synckai.android.core.list.Reply
import app.synckai.android.R
import app.synckai.android.service.Talk
import coil3.compose.AsyncImage

class TalkActions(
    val onBack: () -> Unit = {},
    val onDraft: (String) -> Unit = {},
    val onSend: () -> Unit = {},
    val onLike: (Reply) -> Unit = {},
    val onLikers: (Reply) -> Unit = {},
    val onDelete: (Reply) -> Unit = {},
    val onMore: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    /** Suivre le sujet ; `null` sans compte. */
    val onFollow: (() -> Unit)? = null,
    /** Pour quels commentaires, leur texte, et si le téléchargement de la langue est accepté. */
    val onTranslate: (String, String, Boolean) -> Unit = { _, _, _ -> },
    val onKeepOriginal: () -> Unit = {},
    val onHide: (PersonLink) -> Unit = {},
)

/** Commentaires d'une activité du fil. `shield` : ceux d'un épisode pas encore vu restent cachés jusqu'à ce qu'on les touche. AniList n'annonce pas la longueur permise : il refuse, et le texte reste. */
@Composable
fun TalkScreen(talk: Talk, now: Long, parent: String, feed: FeedActions, actions: TalkActions, shield: Boolean = true, translation: SynopsisTranslation? = null) {
    var original by rememberSaveable { mutableStateOf(false) }
    val episodes = talk.item.takeIf { it.forum }?.text?.lineSequence()?.firstOrNull()?.let { Topic(0, it).episodes }
    var deleting by rememberSaveable { mutableStateOf<Int?>(null) }
    var reported by rememberSaveable { mutableStateOf<Int?>(null) }
    var reporting by rememberSaveable { mutableStateOf(false) }
    val author = talk.item.member.takeIf { talk.item.text != null && !talk.item.mine }
    val address = if (talk.item.forum) "https://anilist.co/forum/thread/${talk.item.id}" + talk.item.comment?.let { "/comment/$it" }.orEmpty() else "https://anilist.co/activity/${talk.item.id}"
    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { BackLine(parent, episodes?.let { episodesText(it) } ?: stringResource(R.string.feed_comments), actions.onBack) }
        if (talk.item.known) item { FeedRow(talk.item, now, feed, onTalk = null) }
        val followed = talk.item.followed
        val onFollow = actions.onFollow
        if (followed != null && onFollow != null) item {
            PlainButton(onClick = onFollow) {
                SmallIcon(R.drawable.ic_bell, null, 16.dp, if (followed) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(if (followed) R.string.talk_followed else R.string.talk_follow), modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (author != null) item {
            PlainButton(onClick = { reporting = true }) {
                SmallIcon(R.drawable.ic_flag, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.report_member, author.name), modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (talk.item.known) item { if (talk.item.locked) Hint(stringResource(R.string.talk_locked)) else Writing(talk, actions) }
        val replies = talk.replies
        val shielded = shield && talk.item.ahead
        if (shielded && replies.orEmpty().any { !it.mine }) item { Hint(stringResource(R.string.talk_shield)) }
        if (replies?.isEmpty() == true && !talk.item.locked) item { Hint(stringResource(R.string.talk_empty)) }
        // Le forum d'AniList est en anglais. La suite chargée, tout est à retraduire
        val page = "talk/${talk.item.id}/${replies?.size}/${replies?.lastOrNull()?.id}"
        val done = translation?.takeIf { it.page == page }
        val texts = done?.text?.takeUnless { original }?.let { replies.orEmpty().apart(it) }.orEmpty()
        if (talk.item.forum && !replies.isNullOrEmpty()) item { Column {
            TranslateButton(done, original, { actions.onTranslate(page, replies.together(), false) }) { original = !original }
            if (done != null && done.text == null && !done.step.waiting) TranslationStatus(done.step, R.string.talk_translate_ask, { actions.onTranslate(page, replies.together(), it) }, actions.onKeepOriginal)
            if (texts.isNotEmpty()) Text(stringResource(R.string.page_source_translated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        items(replies.orEmpty(), key = { it.id }) { reply -> ReplyRow(reply, { texts[reply.id to it] }, now, shielded && !reply.mine, feed.onMember, { actions.onLikers(reply) }, { actions.onLike(reply) }, { reported = reply.id }) { deleting = reply.id } }
        when {
            talk.failed -> item { StateCard(stringResource(if (talk.item.known) R.string.entry_search_failed else R.string.talk_gone), actions.onMore) }
            talk.loading -> item { KaiLoading(stringResource(R.string.talk_loading), small = replies != null) }
            talk.next != null -> item { SecondaryButton(onClick = actions.onMore, Modifier.fillMaxWidth()) { Text(stringResource(R.string.feed_more)) } }
        }
        item { PlainButton(onClick = { actions.onOpen(address) }) { Text(stringResource(R.string.talk_open)) } }
    }
    if (reporting && author != null) ReportDialog(author.name, { actions.onOpen(address) }, { actions.onHide(author) }) { reporting = false }
    talk.replies?.find { it.id == reported }?.let { reply -> ReportDialog(reply.member.name, { actions.onOpen(address) }, { actions.onHide(reply.member) }) { reported = null } }
    talk.replies?.find { it.id == deleting }?.let { reply ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.talk_delete), style = MaterialTheme.typography.titleLarge) },
            text = { Text(readableReply(reply.text), style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                PrimaryButton(onClick = {
                    deleting = null
                    actions.onDelete(reply)
                }) { Text(stringResource(R.string.talk_delete_button)) }
            },
            dismissButton = { PlainButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun Writing(talk: Talk, actions: TalkActions) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedTextField(
        talk.draft,
        onValueChange = actions.onDraft,
        modifier = Modifier.fillMaxWidth(),
        enabled = !talk.sending,
        label = { Text(stringResource(R.string.talk_write)) },
        maxLines = 6,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.secondary,
            focusedLabelColor = MaterialTheme.colorScheme.secondary,
            cursorColor = MaterialTheme.colorScheme.secondary,
        ),
    )
    if (talk.notSent) Text(stringResource(R.string.talk_not_sent), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        // Une réponse à un message privé ne se voit pas par tous
        if (talk.item.private) Spacer(Modifier.weight(1f)) else Text(stringResource(R.string.talk_public), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        PrimaryButton(onClick = actions.onSend, enabled = talk.draft.isNotBlank() && !talk.sending) { Text(stringResource(R.string.talk_send)) }
    }
    PlainButton(onClick = { actions.onOpen("https://anilist.co/forum/thread/14") }) { Text(stringResource(R.string.talk_terms)) }
}

@Composable
private fun ReplyRow(reply: Reply, translated: (Boolean) -> String?, now: Long, shielded: Boolean, onMember: (Int) -> Unit, onLikers: () -> Unit, onLike: () -> Unit, onReport: () -> Unit, onDelete: () -> Unit) = Surface(
    Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { onMember(reply.member.id) }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            // Décoratif : le nom est écrit à côté
            AsyncImage(reply.member.picture, null, Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant), contentScale = ContentScale.Crop)
            Text(if (reply.mine) stringResource(R.string.feed_you) else reply.member.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(agoText(now - reply.at, LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        var spoilers by rememberSaveable(reply.id) { mutableStateOf(false) }
        var read by rememberSaveable(reply.id) { mutableStateOf(false) }
        // Le texte n'est pas là du tout : un lecteur d'écran ne le lirait pas non plus
        if (shielded && !read) Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button) { read = true }.padding(horizontal = 12.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            SmallIcon(R.drawable.ic_shield, null, 16.dp, Palette.Mint)
            Text(stringResource(R.string.talk_shield_read), style = MaterialTheme.typography.labelMedium)
        } else Text(translated(spoilers) ?: readableReply(reply.text, spoilers), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            LikeButton(reply.like, onLikers, onLike)
            if ((!shielded || read) && !spoilers && hasSpoiler(reply.text)) PlainButton(onClick = { spoilers = true }) { Text(stringResource(R.string.talk_spoiler)) }
            if (reply.mine) RowButton(R.drawable.ic_trash, stringResource(R.string.talk_delete_button), true, 48.dp, onDelete)
            else RowButton(R.drawable.ic_flag, stringResource(R.string.report_member, reply.member.name), true, 48.dp, onReport)
        }
    }
}
