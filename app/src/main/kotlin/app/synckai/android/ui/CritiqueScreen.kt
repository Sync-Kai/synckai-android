package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Critique
import app.synckai.android.core.list.MediaReview
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.Reply
import app.synckai.android.core.list.apart
import app.synckai.android.core.list.hasSpoiler
import app.synckai.android.core.list.readableReply
import app.synckai.android.core.list.together
import app.synckai.android.service.CritiqueState
import app.synckai.android.service.SynopsisTranslation
import app.synckai.android.ui.theme.Palette
import java.time.Instant
import java.time.ZoneId

class CritiqueActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onMember: (Int) -> Unit = {},
    val onNext: (Int) -> Unit = {},
    /** Le texte, et si le téléchargement de la langue est accepté. */
    val onTranslate: (String, Boolean) -> Unit = { _, _ -> },
    val onKeepOriginal: () -> Unit = {},
    val onHide: (PersonLink) -> Unit = {},
)

/** Les critiques d'une fiche : les mieux notées par les membres, ou les moins tendres. */
@Composable
internal fun Critiques(useful: List<MediaReview>, harsh: List<MediaReview>, onReview: (Int) -> Unit) = Titled(R.string.page_reviews) {
    var severe by rememberSaveable { mutableStateOf(false) }
    // Trois critiques en tout : les deux listes diraient la même chose
    val both = harsh.any { it !in useful }
    if (both) Segmented(listOf(stringResource(R.string.critic_useful), stringResource(R.string.critic_harsh)), if (severe) 1 else 0) { severe = it == 1 }
    (if (both && severe) harsh else useful).forEach { CritiqueRow(it) { onReview(it.id) } }
}

@Composable
private fun CritiqueRow(review: MediaReview, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(vertical = 4.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Mark(review.score)
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Text(review.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        val votes = if (review.votes > 0) stringResource(R.string.critic_votes_short, numberText(review.found), numberText(review.votes)) else null
        Text(listOfNotNull(review.member.ifEmpty { null }, votes).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Box(Modifier.rotate(-90f)) { SmallIcon(R.drawable.ic_chevron_down, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** La note de la critique, sur 100. */
@Composable
private fun Mark(score: Int?) {
    if (score != null) Box(Modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant).defaultMinSize(48.dp, 44.dp).padding(horizontal = 4.dp), Alignment.Center) {
        Text(stringResource(R.string.percent, score), style = MaterialTheme.typography.labelLarge, color = Palette.Butter, maxLines = 1)
    }
}

/** Une critique en entier. `unfinished` : la personne n'a pas fini l'anime, le texte attend son accord ; `seen` : où elle en est ; `next` : la suivante de la fiche. */
@Composable
fun CritiqueScreen(state: CritiqueState, parent: String, unfinished: Boolean, seen: Int?, next: MediaReview?, actions: CritiqueActions, translation: SynopsisTranslation? = null) = Column(
    Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(), vertical = 16.dp),
    Arrangement.spacedBy(16.dp),
) {
    BackLine(parent, stringResource(R.string.critic_title), actions.onBack)
    val critique = state.critique
    when {
        state.failed -> StateCard(stringResource(R.string.entry_search_failed), actions.onRetry)
        critique == null -> KaiLoading(stringResource(R.string.critic_loading))
        else -> Whole(critique, unfinished, seen, actions, translation)
    }
    if (next != null) Panel(Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button) { actions.onNext(next.id) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Mark(next.score)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.critic_next), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(next.member, style = MaterialTheme.typography.labelLarge)
            }
            Box(Modifier.rotate(-90f)) { SmallIcon(R.drawable.ic_chevron_down, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Whole(critique: Critique, unfinished: Boolean, seen: Int?, actions: CritiqueActions, translation: SynopsisTranslation?) {
    val page = "https://anilist.co/review/${critique.id}"
    var reporting by rememberSaveable { mutableStateOf(false) }
    var read by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { actions.onMember(critique.member.id) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Mark(critique.score)
        FaceStack(listOf(critique.member))
        Column(Modifier.weight(1f)) {
            Text(critique.member.name, style = MaterialTheme.typography.labelLarge)
            Text(dateFormatter("dMMMMyyyy").format(Instant.ofEpochMilli(critique.at).atZone(ZoneId.systemDefault())), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
    Text(critique.summary, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    if (critique.votes > 0) Text(stringResource(R.string.critic_votes, numberText(critique.found), numberText(critique.votes)), style = MaterialTheme.typography.bodySmall, color = muted)
    if (unfinished && !read) Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BlinkingKai(KaiFace.CALM, Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(if (seen == null || seen == 0) stringResource(R.string.critic_not_started) else stringResource(R.string.critic_at, seen), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.critic_warning), style = MaterialTheme.typography.bodySmall, color = muted)
            }
        }
        PrimaryButton(onClick = { read = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.critic_read)) }
    } else {
        // Mêmes règles qu'un commentaire : passages cachés, et traduction ligne par ligne
        val text = remember(critique) { listOf(Reply(critique.id, critique.at, critique.member, critique.body)) }
        var spoilers by rememberSaveable { mutableStateOf(false) }
        var original by rememberSaveable { mutableStateOf(false) }
        val translated = translation?.text?.takeUnless { original }?.let { text.apart(it)[critique.id to spoilers] }
        TranslateBlock(translation, original, translated != null, { actions.onTranslate(text.together(), it) }, actions.onKeepOriginal) { original = !original }
        Text(translated ?: readableReply(critique.body, spoilers), style = MaterialTheme.typography.bodyMedium)
        if (!spoilers && hasSpoiler(critique.body)) SecondaryButton(onClick = { spoilers = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.talk_spoiler)) }
    }
    Column {
        PlainButton(onClick = { reporting = true }) {
            SmallIcon(R.drawable.ic_flag, null, 16.dp, muted)
            Text(stringResource(R.string.report_member, critique.member.name), modifier = Modifier.padding(start = 8.dp))
        }
        PlainButton(onClick = { actions.onOpen(page) }) { Text(stringResource(R.string.talk_open)) }
    }
    if (reporting) ReportDialog(critique.member.name, { actions.onOpen(page) }, { actions.onHide(critique.member) }) { reporting = false }
}
