package app.synckai.android.ui

import androidx.compose.ui.semantics.Role
import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Announced
import app.synckai.android.core.matching.EntryAnswer
import app.synckai.android.core.matching.EntryAnswers
import app.synckai.android.core.matching.EntryChoice
import app.synckai.android.core.matching.of
import app.synckai.android.core.sync.Activity
import app.synckai.android.core.sync.SyncResult
import app.synckai.android.core.tracking.DEFAULT_THRESHOLD_PERCENT
import app.synckai.android.core.tracking.Watched
import app.synckai.android.data.Account
import app.synckai.android.service.AnnouncedState
import app.synckai.android.service.SeriesNotice
import app.synckai.android.service.SeriesState
import app.synckai.android.service.ToRate
import app.synckai.android.ui.theme.Palette

/** Actions d'« Activité ». `onExclude` : « Ne plus synchroniser » la série. */
class ActivityActions(
    val onAnime: (Watched) -> Unit = {},
    val onExclude: (Watched) -> Unit = {},
    val onIgnore: (Watched) -> Unit = {},
    val onConfirm: (Watched, EntryAnswer, EntryChoice) -> Unit = { _, _, _ -> },
    val onSearch: suspend (EntryAnswer, String) -> List<EntryChoice>? = { _, _ -> null },
    val onAbandon: (Watched) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onAdd: (Announced) -> Unit = {},
    val onHide: (Announced) -> Unit = {},
    val onSignIn: () -> Unit = {},
    val onRate: (ToRate, Double) -> Unit = { _, _ -> },
    val onIgnoreRating: (ToRate) -> Unit = {},
)

/** Suites montrées avant « N autres suites annoncées ». */
private const val COLLAPSED = 3

/** `tabs` : le choix du fil, avec un compte AniList ; `unfinished` : épisodes laissés avant la fin ; `fill` : « À compléter ». Sections de l'extension, dans son ordre : en attente, à vérifier, à noter, suites annoncées, dernières synchros. */
@Composable
fun ActivityScreen(activity: Activity, entries: EntryAnswers, announced: AnnouncedState, isExcluded: (Watched) -> Boolean, account: Account, actions: ActivityActions, series: SeriesState = SeriesState(), service: Tracker = Tracker.ANILIST, tabs: (@Composable () -> Unit)? = null, threshold: Int = DEFAULT_THRESHOLD_PERCENT, unfinished: List<Watched> = emptyList(), fill: (@Composable () -> Unit)? = null) {
    // Synchros rouvertes par « Corriger »
    var correcting by remember { mutableStateOf(emptySet<Long>()) }
    var all by rememberSaveable { mutableStateOf(false) }
    val shown = if (account.connected) activity else Activity()
    var question by remember { mutableStateOf<Question?>(null) }
    question?.let { asked ->
        WhySheet(asked, entries.of(asked.watched.platform, asked.watched.series, asked.watched.episode), threshold, onOpen = {
            question = null
            actions.onOpen(aniListPage(it))
        }) { question = null }
    }
    val corrections = shown.recent.filter { it.at in correcting && !isExcluded(it) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(horizontal = sideMargin(), vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ScreenTitle(stringResource(R.string.nav_activity)) }
        tabs?.let { item { it() } }
        if (!account.connected) item { AccountPanel(account, actions.onSignIn, service) }
        if (shown.waiting.isNotEmpty()) {
            item { SectionTitle(counted(R.string.activity_waiting, shown.waiting.size), color = MaterialTheme.colorScheme.secondary) }
            items(shown.waiting) { WaitingCard(it, service, actions) { question = Question(it, waiting = true) } }
        }
        val count = shown.reviews.size + corrections.size
        item { SectionTitle(counted(R.string.activity_to_check, count), color = Palette.Butter) }
        if (count == 0) item { EmptyCard(stringResource(R.string.review_empty), done = true) }
        items(corrections, key = { "c${it.at}" }) { watched ->
            val close = { correcting = correcting - watched.at }
            ReviewCard(watched, null, entries.answerFor(watched), entries, actions, onWhy = { question = Question(watched) }, onIgnore = close) { answer, choice ->
                close()
                actions.onConfirm(watched, answer, choice)
            }
        }
        items(shown.reviews, key = { "r${it.watched.at}" }) { review ->
            ReviewCard(review.watched, review.doubt, review.answer ?: entries.answerFor(review.watched), entries, actions, onWhy = { question = Question(review.watched, review.doubt) }, onIgnore = { actions.onIgnore(review.watched) }) { answer, choice ->
                actions.onConfirm(review.watched, answer, choice)
            }
        }
        if (account.connected && series.toRate.isNotEmpty()) {
            item { SectionTitle(counted(R.string.activity_to_rate, series.toRate.size), color = Palette.Butter) }
            items(series.toRate, key = { "n${it.id}" }) { rated ->
                RateCard(rated, series.pageFormat, series.canRate && rated.id !in series.busy, onIgnore = { actions.onIgnoreRating(rated) }, onOpen = { actions.onOpen(aniListPage(rated.id)) }) { actions.onRate(rated, it) }
                if (series.notice?.result == SeriesNotice.Result.FAILED && series.notice.title == rated.title) Notice(series.notice)
            }
        }
        if (fill != null) item("fill") { fill() }
        val sequels = announced.sequels
        if (sequels.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.announced_sequels), color = MaterialTheme.colorScheme.secondary) }
            items(if (all) sequels else sequels.take(COLLAPSED), key = { "s${it.anime.id}" }) { AnnouncedRow(it, announced, actions.onOpen, actions.onAdd, actions.onHide) }
            val more = sequels.size - COLLAPSED
            if (!all && more > 0) item { PlainButton(onClick = { all = true }) {
                Text(pluralStringResource(R.plurals.announced_more, more, more), Modifier.padding(end = 8.dp))
                SmallIcon(R.drawable.ic_chevron_down, null, 14.dp)
            } }
        }
        item { SectionTitle(stringResource(R.string.activity_recent)) }
        if (shown.recent.isEmpty()) item { EmptyCard(stringResource(R.string.activity_recent_empty), done = false) }
        items(shown.recent) { watched ->
            RecentRow(watched, entries, isExcluded(watched), watched.at in correcting, actions, onWhy = { question = Question(watched) }) { correcting = correcting + watched.at }
        }
        if (account.connected && unfinished.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.activity_unfinished)) }
            items(unfinished, key = { "u${it.platform}${it.at}" }) { watched -> UnfinishedRow(watched) { question = Question(watched, finished = false) } }
        }
    }
}

/** Fiche déjà trouvée, ou une question sans proposition : la recherche reste possible. */
private fun EntryAnswers.answerFor(watched: Watched): EntryAnswer? = of(watched.platform, watched.series, watched.episode)
    ?: watched.series?.let { series -> watched.episode.number?.let { EntryAnswer(watched.platform, series, watched.episode.season, it, null, emptyList()) } }

@Composable
internal fun counted(title: Int, count: Int) = stringResource(title) + if (count > 0) " · $count" else ""

/** « Mushoku Tensei · S2 · E5 ». */
@Composable
fun episodeLabel(watched: Watched): String = LocalResources.current.episodeLabel(watched)

fun Resources.episodeLabel(watched: Watched): String = listOfNotNull(
    watched.series ?: getString(R.string.series_unknown),
    watched.episode.season?.let { getString(R.string.season_short, it) },
    if (watched.episode.film) getString(R.string.format_movie) else watched.episode.number?.let { getString(R.string.episode_short, it) },
).joinToString(" · ")

@Composable
fun ActivityCard(border: Color = MaterialTheme.colorScheme.outlineVariant, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, border),
) { Column(Modifier.padding(12.dp), Arrangement.spacedBy(12.dp), content = content) }

@Composable
private fun EmptyCard(text: String, done: Boolean) = ActivityCard {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (done) SmallIcon(R.drawable.ic_check, null, 14.dp, Palette.Mint)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WaitingCard(watched: Watched, service: Tracker, actions: ActivityActions, onWhy: () -> Unit) = ActivityCard {
    val title = episodeLabel(watched)
    Row(Modifier.asksWhy(onWhy), Arrangement.spacedBy(12.dp)) {
        SmallIcon(R.drawable.ic_clock, null, 18.dp, MaterialTheme.colorScheme.secondary)
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge)
            // Déjà réglé avec AniList : il reste MyAnimeList
            val target = if (watched.sync == null || watched.sync?.result == SyncResult.ASK) service else Tracker.MAL
            Text("${watched.platform.label} → ${target.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.activity_waiting_text), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End)) {
        PlainButton(onClick = { actions.onAbandon(watched) }) { Text(stringResource(R.string.activity_abandon)) }
        SecondaryButton(onClick = actions.onRetry) { Text(stringResource(R.string.action_retry)) }
    }
}

/** « ✓ Frieren · E6 », « → Sousou no Frieren · épisode 6 », « Corriger » et « Ne plus synchroniser ». Un appui explique ; la feuille ouvre la fiche. */
@Composable
private fun RecentRow(watched: Watched, entries: EntryAnswers, excluded: Boolean, correcting: Boolean, actions: ActivityActions, onWhy: () -> Unit, onCorrect: () -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.small,
    color = if (watched.sync?.let { isOpen(it.mediaId) } == true) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    val sync = watched.sync ?: return@Surface
    val entry = entries.of(watched.platform, watched.series, watched.episode)?.entry?.takeIf { it.id == sync.mediaId }
    val title = episodeLabel(watched)
    Row(Modifier.asksWhy(onWhy).heightIn(min = 52.dp).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        SmallIcon(R.drawable.ic_check, null, 14.dp, Palette.Mint)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            val name = sync.title ?: entry?.title
            val number = sync.progress ?: entry?.progress
            if (name != null && number != null) {
                Text(stringResource(R.string.activity_recent_line, name, number), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val mal = watched.mal
            val services = when {
                (mal ?: sync).result == SyncResult.NOT_LISTED -> R.string.activity_not_on_mal
                mal != null && mal.result != SyncResult.ASK -> R.string.activity_both
                else -> null
            }
            if (services != null) Text(stringResource(services), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (excluded) {
            Pill(stringResource(R.string.activity_excluded), Modifier.padding(end = 8.dp))
        } else RowActions {
            val label = stringResource(R.string.activity_correct_label, title)
            PlainButton(onClick = onCorrect, enabled = !correcting, modifier = Modifier.semantics { contentDescription = label }) {
                if (correcting) Text(stringResource(R.string.activity_correcting), color = MaterialTheme.colorScheme.onSurfaceVariant) else Text(stringResource(R.string.activity_correct))
            }
            if (watched.series != null) RowButton(R.drawable.ic_ban, stringResource(R.string.activity_exclude_label, watched.series.orEmpty()), true) { actions.onExclude(watched) }
        }
    }
}

/** « Pas terminé, donc pas noté » : rien à faire ici, seulement une explication à demander. */
@Composable
private fun UnfinishedRow(watched: Watched, onWhy: () -> Unit) = Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.small,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Row(Modifier.asksWhy(onWhy).heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        SmallIcon(R.drawable.ic_pause, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(episodeLabel(watched), style = MaterialTheme.typography.labelLarge)
            Text("${watched.platform.label} · ${stringResource(R.string.activity_stopped_at, watched.percent ?: 0)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Ouvre « Pourquoi ? ». Seul un lecteur d'écran l'annonce : rien ne s'ajoute à la ligne. */
@Composable
internal fun Modifier.asksWhy(onWhy: () -> Unit): Modifier = fillMaxWidth().clickable(onClickLabel = stringResource(R.string.why_title), role = Role.Button, onClick = onWhy)
