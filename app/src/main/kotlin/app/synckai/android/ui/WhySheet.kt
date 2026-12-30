package app.synckai.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.model.Reason
import app.synckai.android.core.sync.Conclusion
import app.synckai.android.core.sync.Doubt
import app.synckai.android.core.sync.Proof
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.sync.conclusion
import app.synckai.android.core.sync.numberProof
import app.synckai.android.core.sync.seriesProof
import app.synckai.android.core.tracking.Watched
import app.synckai.android.ui.theme.Palette
import java.time.ZoneId

/** Épisode touché dans « Activité ». `doubt` : celui de sa carte ; `waiting` : pas encore envoyé ; `finished` : `false` s'il a été laissé avant la fin. */
internal class Question(val watched: Watched, val doubt: Doubt? = null, val waiting: Boolean = false, val finished: Boolean = true)

/** « Pourquoi ? » : ne s'ouvre qu'à l'appui, et ne change rien. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WhySheet(question: Question, answer: EntryAnswer?, threshold: Int, onOpen: (Int) -> Unit, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { Why(question, answer, threshold, onOpen) }

@Composable
internal fun Why(question: Question, answer: EntryAnswer?, threshold: Int, onOpen: (Int) -> Unit, now: Long = System.currentTimeMillis()) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(16.dp)) {
    val watched = question.watched
    val sync = watched.sync
    Column {
        Text(stringResource(R.string.why_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text("${episodeLabel(watched)} · ${watched.platform.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val (face, head) = when (watched.conclusion(question.doubt, question.finished)) {
        Conclusion.SURE -> KaiFace.HAPPY to R.string.why_sure
        Conclusion.CONFIRMED -> KaiFace.WINK to R.string.why_confirmed
        Conclusion.DOUBT -> KaiFace.THINKING to R.string.why_doubt
        Conclusion.UNFINISHED -> KaiFace.MEH to R.string.why_unfinished
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Kai(face, Modifier.size(56.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(head), style = MaterialTheme.typography.titleMedium)
            Hint(stringResource(when {
                !question.finished -> R.string.why_untouched
                question.doubt != null -> question.doubt.reason
                question.waiting || sync == null -> R.string.why_waiting
                sync.result == SyncResult.ALREADY_THERE -> R.string.why_already
                sync.result == SyncResult.NOT_LISTED -> R.string.activity_not_on_mal
                else -> R.string.why_saved
            }))
        }
    }
    val proof = watched.proof
    val name = watched.series
    val number = watched.numberProof()
    Step(watched.seriesProof(), if (name == null) stringResource(R.string.series_unknown) else stringResource(R.string.why_series, name), if (name == null) stringResource(R.string.why_nowhere) else stringResource(proof.aboutSeries, watched.platform.label))
    Step(number, LocalResources.current.episodeText(watched.episode).ifEmpty { "—" }, if (watched.episode.film) stringResource(R.string.why_film) else if (number == Proof.MISSING) stringResource(R.string.why_nowhere) else stringResource(proof.aboutNumber, watched.platform.label))

    val percent = watched.percent
    val time = moment(watched.at, now, ZoneId.systemDefault())
    val deduced = proof == Reason.FINISHED_BUTTON
    Step(if (!question.finished) Proof.MISSING else if (deduced) Proof.DOUBTFUL else Proof.CHECKED, stringResource(R.string.why_end), when {
        !question.finished -> stringResource(R.string.why_end_stopped, percent ?: 0, time, threshold)
        deduced -> stringResource(R.string.why_deduced)
        // Compté avec un seuil plus bas que celui d'aujourd'hui : le citer se contredirait
        percent == null || percent < threshold -> stringResource(R.string.why_end_counted, time)
        percent >= 100 -> stringResource(R.string.why_end_over, time)
        else -> stringResource(R.string.why_end_seen, percent, time, threshold)
    })
    if (!question.finished) SeenBar(percent ?: 0, threshold)

    val entry = answer?.entry
    val id = sync?.mediaId ?: entry?.id
    val title = sync?.title ?: entry?.title
    Step(
        if (id == null) Proof.MISSING else if (question.doubt in setOf(Doubt.ENTRY, Doubt.JUMP)) Proof.DOUBTFUL else Proof.CHECKED,
        if (id == null) stringResource(R.string.why_no_entry) else if (title == null) stringResource(R.string.page_title) else stringResource(R.string.why_entry, title),
        stringResource(when {
            id == null -> if (answer?.choices.isNullOrEmpty()) R.string.why_entry_waiting else R.string.review_entry
            answer?.byUser == true && entry?.id == id -> R.string.why_entry_chosen
            else -> R.string.why_entry_found
        }),
    )
    if (id != null) SecondaryButton(onClick = { onOpen(id) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.series_open_entry)) }
}

@Composable
private fun Step(proof: Proof, title: String, text: String) = Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    when (proof) {
        Proof.CHECKED -> SmallIcon(R.drawable.ic_check, stringResource(R.string.why_checked), 20.dp, Palette.Mint)
        Proof.DOUBTFUL -> SmallIcon(R.drawable.ic_help, stringResource(R.string.why_uncertain), 20.dp, Palette.Butter)
        Proof.MISSING -> SmallIcon(R.drawable.ic_close, stringResource(R.string.why_missing), 20.dp, Palette.Sakura)
        Proof.UNKNOWN -> SmallIcon(R.drawable.ic_minus, null, 20.dp, muted)
    }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(text, style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

/** Part vue, et le seuil d'un trait. Décorative : tout est écrit au-dessus. */
@Composable
private fun SeenBar(percent: Int, threshold: Int) {
    val ink = MaterialTheme.colorScheme.onSurface
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Palette.Line).drawBehind { drawRect(Palette.Sakura, size = Size(size.width * percent / 100, size.height)) })
        Box(Modifier.fillMaxWidth().height(8.dp).drawBehind { drawRect(ink, Offset(size.width * threshold / 100, -4.dp.toPx()), Size(2.dp.toPx(), 16.dp.toPx())) })
    }
}

/** D'où vient le nom de la série. `null` : enregistré par une version qui ne le gardait pas. */
private val Reason?.aboutSeries
    get() = when (this) {
        Reason.SESSION -> R.string.why_announced
        Reason.PLAYER_SCREEN -> R.string.why_player_name
        Reason.SERIES_PAGE, Reason.RESUME_BUTTON, Reason.FINISHED_BUTTON -> R.string.why_page
        Reason.TAPPED_CARD -> R.string.why_card
        Reason.TAPPED_EPISODE -> R.string.why_page_episode
        Reason.NEXT_NUMBER, Reason.CHECKED_CHAIN, Reason.QUEUE_CHAIN -> R.string.why_before
        Reason.ANNOUNCED_NEXT -> R.string.why_next
        Reason.EMPTY_SESSION, Reason.NO_SERIES, Reason.EPISODE_NEVER_SHOWN, Reason.EPISODE_ENDED, Reason.OUTSIDE_PLAYER, null -> R.string.why_not_kept
    }

private val Reason?.aboutNumber
    get() = when (this) {
        // Netflix annonce le numéro dans tous les cas : seule la série lui manque
        Reason.SESSION, Reason.TAPPED_CARD, Reason.TAPPED_EPISODE, Reason.NEXT_NUMBER, Reason.NO_SERIES -> R.string.why_announced
        Reason.PLAYER_SCREEN -> R.string.why_player_number
        Reason.SERIES_PAGE -> R.string.why_page_list
        Reason.CHECKED_CHAIN -> R.string.why_chain_checked
        Reason.QUEUE_CHAIN -> R.string.why_chain
        Reason.RESUME_BUTTON -> R.string.why_button
        Reason.FINISHED_BUTTON -> R.string.why_deduced
        Reason.ANNOUNCED_NEXT -> R.string.why_next
        Reason.EMPTY_SESSION, Reason.EPISODE_NEVER_SHOWN, Reason.EPISODE_ENDED, Reason.OUTSIDE_PLAYER, null -> R.string.why_not_kept
    }
