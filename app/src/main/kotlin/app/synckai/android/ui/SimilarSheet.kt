package app.synckai.android.ui

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.RecoCard
import app.synckai.android.service.SimilarState

class SimilarActions(val onRetry: () -> Unit = {}, val onOpen: (String) -> Unit = {}, val onAdd: (RecoCard) -> Unit = {})

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimilarSheet(state: SimilarState, actions: SimilarActions, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { Similar(state, actions) }

/** « Dans le même esprit » : cinq séries proches, absentes de la liste. */
@Composable
fun Similar(state: SimilarState, actions: SimilarActions) = Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp)) {
    Column {
        Text(stringResource(R.string.similar_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(state.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val cards = state.cards
    when {
        state.failed -> StateCard(stringResource(R.string.reco_failed), actions.onRetry)
        cards == null -> KaiLoading(stringResource(R.string.similar_loading))
        cards.isEmpty() -> Hint(stringResource(R.string.similar_empty))
        else -> cards.forEach { SimilarRow(it, state, actions) }
    }
}

@Composable
private fun SimilarRow(card: RecoCard, state: SimilarState, actions: SimilarActions) = Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.onOpen(aniListPage(card.id)) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    SmallCover(card.cover)
    Column(Modifier.weight(1f)) {
        Text(card.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(card.format?.let { formatText(it) }, card.year?.toString()).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.added[card.id]?.let { Text(stringResource(R.string.announced_listed, stringResource(it.label)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary) }
        if (card.id in state.notAdded) Text(stringResource(R.string.announced_not_added), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
    }
    if (card.id !in state.added) RowActions {
        val label = stringResource(R.string.announced_add_label, card.title)
        SecondaryButton(onClick = { actions.onAdd(card) }, Modifier.height(32.dp).semantics { contentDescription = label }, enabled = card.id !in state.busy) {
            Text(stringResource(if (card.id in state.notAdded) R.string.action_retry else R.string.announced_add), style = MaterialTheme.typography.labelMedium)
        }
    }
}
