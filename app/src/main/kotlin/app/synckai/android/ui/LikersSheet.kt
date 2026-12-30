package app.synckai.android.ui

import app.synckai.android.core.list.PersonLink
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.service.Likers
import coil3.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikersSheet(likers: Likers, onMember: (Int) -> Unit, onMore: () -> Unit, onClose: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    modifier = Modifier.statusBarsPadding(),
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { LikersList(likers, onMember, onMore) }

/** « Aimé par » : un appui ouvre la page du membre. */
@Composable
fun LikersList(likers: Likers, onMember: (Int) -> Unit, onMore: () -> Unit) = LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
    item { Text(counted(R.string.feed_likers, likers.count), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
    if (likers.members?.isEmpty() == true) item { Hint(stringResource(R.string.feed_likers_none)) }
    items(likers.members.orEmpty(), key = { it.id }) { member ->
        MemberRow(member) { onMember(member.id) }
    }
    when {
        likers.failed -> item { StateCard(stringResource(R.string.entry_search_failed), onMore) }
        likers.loading -> item {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) { BlinkingKai(KaiFace.BUSY, Modifier.size(if (likers.members == null) 96.dp else 48.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) }
        }
        likers.next != null -> item { SecondaryButton(onClick = onMore, Modifier.fillMaxWidth()) { Text(stringResource(R.string.feed_more)) } }
    }
}

@Composable
internal fun MemberRow(member: PersonLink, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    // Décoratif : le nom est écrit à côté
    AsyncImage(member.picture, null, Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant), contentScale = ContentScale.Crop)
    Text(member.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
