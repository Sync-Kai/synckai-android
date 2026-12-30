package app.synckai.android.ui

import app.synckai.android.core.list.panels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Announced
import app.synckai.android.core.list.DELAYS
import app.synckai.android.core.list.ScheduleDay
import app.synckai.android.core.list.ScheduledEpisode
import app.synckai.android.core.list.byPeriod
import app.synckai.android.core.list.searchTitle
import app.synckai.android.core.list.searchable
import app.synckai.android.core.model.Platform
import app.synckai.android.data.Account
import app.synckai.android.service.AnnouncedState
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage
import java.net.URLEncoder
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Actions de l'Agenda. `onDelay` : fiche et délai en minutes, `null` pour revenir au délai par défaut. */
class ScheduleActions(
    val onWeek: (LocalDate) -> Unit = {},
    val onRetry: () -> Unit = {},
    /** `true` : les annoncées plutôt que la semaine. */
    val onRefresh: (Boolean) -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onSignIn: (Tracker) -> Unit = {},
    val onDelay: (Int, Int?) -> Unit = { _, _ -> },
    val onAdd: (Announced) -> Unit = {},
    val onHide: (Announced) -> Unit = {},
    val onManga: (Boolean) -> Unit = {},
)

/** `days` : les 7 jours de `week`, vide sans série en cours, `null` tant que rien n'est lu. `followed` : plateformes où chercher une série. */
@Composable
fun ScheduleScreen(
    week: List<LocalDate>,
    days: List<ScheduleDay>?,
    today: LocalDate,
    failed: Boolean,
    announced: AnnouncedState,
    followed: Set<Platform>,
    account: Account,
    actions: ScheduleActions,
    /** Celui de `account`. */
    service: Tracker = Tracker.ANILIST,
    /** La semaine est en cours de lecture. */
    loading: Boolean = false,
    /** La semaine en planche de manga. */
    manga: Boolean = false,
) {
    // Jamais mémorisée : « Semaine » à chaque ouverture, comme l'extension
    var view by rememberSaveable { mutableIntStateOf(0) }
    KaiRefresh(if (view == 0) loading else announced.loading, if (view == 0) failed else announced.failed, { actions.onRefresh(view == 1) }.takeIf { account.connected }) { Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        // Reste en place quand la semaine défile
        Column(Modifier.padding(horizontal = sideMargin()).padding(top = 16.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
            ScreenTitle(stringResource(R.string.nav_schedule)) {
                if (account.connected && view == 0) RowButton(if (manga) R.drawable.ic_list else R.drawable.ic_panels, stringResource(if (manga) R.string.schedule_list else R.string.schedule_manga), true, 48.dp) { actions.onManga(!manga) }
            }
            if (account.connected) {
                Segmented(listOf(stringResource(R.string.schedule_week), stringResource(R.string.schedule_announced)), view) { view = it }
                if (view == 0) WeekPicker(week, today, actions.onWeek)
            }
        }
        when {
            !account.connected -> Box(Modifier.padding(horizontal = sideMargin(), vertical = 16.dp)) { AccountPanel(account, { actions.onSignIn(service) }, service) }
            view == 0 -> Week(week, days, today, failed, manga, followed, actions)
            else -> AnnouncedList(announced, actions)
        }
    } }
}

private val padding
    @Composable get() = sideMargin().let { PaddingValues(start = it, end = it, top = 4.dp, bottom = 16.dp) }

@Composable
private fun Week(week: List<LocalDate>, days: List<ScheduleDay>?, today: LocalDate, failed: Boolean, manga: Boolean, followed: Set<Platform>, actions: ScheduleActions) {
    val empty = days != null && days.all { it.episodes.isEmpty() }
    if (days == null || empty) {
        // Se laisse tirer comme une liste
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)) {
            when {
                failed -> StateCard(stringResource(R.string.schedule_failed), actions.onRetry)
                days == null -> KaiLoading(stringResource(R.string.schedule_loading))
                days.isEmpty() -> StateCard(stringResource(R.string.schedule_no_series))
                else -> StateCard(stringResource(R.string.schedule_empty))
            }
        }
        return
    }
    // Une fois par semaine affichée : aujourd'hui, ou le premier jour d'une autre semaine
    val list = rememberLazyListState()
    LaunchedEffect(week, manga) { list.scrollToItem(if (manga) 0 else week.indexOf(today).coerceAtLeast(0)) }
    // Sous la planche, le reste de la semaine
    val panels = if (manga) days.panels() else emptyList()
    val rows = if (manga) days.map { day -> day.copy(episodes = day.episodes - panels.toSet()) }.filter { it.episodes.isNotEmpty() } else days
    var editing by remember(week) { mutableStateOf<Int?>(null) }
    Column {
        if (failed) {
            RetryAfterBreather(actions.onRetry)
            Row(Modifier.padding(horizontal = sideMargin()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Text(stringResource(R.string.schedule_stale), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                PlainButton(onClick = actions.onRetry) { Text(stringResource(R.string.action_retry)) }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), list, padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (manga) item(key = "planche") { MangaBoard(panels, today) { actions.onOpen(aniListPage(it.series.id)) } }
            items(rows, key = { it.date.toEpochDay() }) { day ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayHeading(day, today)
                    if (day.episodes.isNotEmpty()) RowCard(day.episodes, ScheduledEpisode::id) { item ->
                        EpisodeRow(item, followed, actions, editing == item.id) { editing = if (it) item.id else null }
                    }
                }
            }
        }
    }
}

/** « Dimanche 27 », « Aujourd'hui » dans une pastille, et « Aucun épisode » à droite d'un jour vide. */
@Composable
private fun DayHeading(day: ScheduleDay, today: LocalDate) = Row(
    Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(horizontal = 4.dp).semantics(mergeDescendants = true) { heading() },
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    Text(
        day.date.format(dayFormatter()).replaceFirstChar { it.titlecase() },
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = if (day.date < today) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    )
    if (day.date == today) Pill(stringResource(R.string.schedule_today))
    if (day.episodes.isEmpty()) {
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.schedule_day_none), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EpisodeRow(item: ScheduledEpisode, followed: Set<Platform>, actions: ScheduleActions, editing: Boolean, onEdit: (Boolean) -> Unit) = Column(Modifier.highlighted(item.series.id)) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.onOpen(aniListPage(item.series.id)) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallCover(item.series.cover, Modifier.alpha(if (item.seen) 0.5f else 1f), item.series.id, item.series.title, item.series.color)
        Column(Modifier.weight(1f).padding(start = 12.dp), Arrangement.spacedBy(2.dp)) {
            val color = if (item.seen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            Row {
                // Le numéro reste entier : c'est le titre qui se tronque
                Text(item.series.title, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(" · " + stringResource(R.string.series_progress, item.episode), style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
            }
            TimeLine(item)
        }
        RowActions {
            item.series.links.firstOrNull()?.let { PlatformButton(item.series.title, it) { actions.onOpen(it.url) } }
            EpisodeMenu(item, followed, actions) { onEdit(true) }
        }
    }
    if (editing) DelayEditor(item, onClose = { onEdit(false) }) { actions.onDelay(item.series.id, it) }
}

/** Recherche de la série sur une plateforme de `searchable`. */
fun searchPage(platform: Platform, title: String): String {
    val search = if (platform == Platform.ADN) "https://animationdigitalnetwork.com/video?search=" else "https://www.crunchyroll.com/search?q="
    return search + URLEncoder.encode(searchTitle(title), "UTF-8").replace("+", "%20")
}

@Composable
private fun EpisodeMenu(item: ScheduledEpisode, followed: Set<Platform>, actions: ScheduleActions, onAdjust: () -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    val close: (() -> Unit) -> () -> Unit = { action -> { open = false; action() } }
    RowButton(R.drawable.ic_more, stringResource(R.string.series_menu, item.series.title), true) { open = true }
    Menu(open, onDismiss = { open = false }) {
        val time = item.estimate?.let { releaseTime(it, item.japan) }
        val summary = time?.let {
            val where = listOfNotNull(it, item.series.links.firstOrNull()?.platform?.label).joinToString(" ")
            "$where · " + stringResource(if (item.delay == null) R.string.schedule_delay_default else R.string.schedule_delay_custom)
        }
        MenuItem(stringResource(R.string.schedule_adjust), description = summary, onClick = close(onAdjust))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        MenuItem(stringResource(R.string.schedule_open_entry), onClick = close { actions.onOpen(aniListPage(item.series.id)) })
        item.series.searchable(followed).forEach { platform ->
            MenuItem(stringResource(R.string.schedule_search_on, platform.label), onClick = close { actions.onOpen(searchPage(platform, item.series.title)) })
        }
    }
}

/** « Lundi 21 », « Monday 21 » (Android écrirait « 21 Monday »), « 21日(月) ». */
@Composable
private fun dayFormatter() = when (LocalConfiguration.current.locales[0].language) {
    "en" -> formatter("EEEE d")
    "ja" -> dateFormatter("EEEd")
    else -> dateFormatter("EEEEd")
}

@Composable
internal fun clock() = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0])

/** Sortie un autre jour que la diffusion : « dim. 00:30 ». */
@Composable
private fun releaseTime(estimate: LocalDateTime, japan: LocalDateTime): String =
    (if (estimate.toLocalDate() == japan.toLocalDate()) "" else estimate.format(formatter("EEE")) + " ") + estimate.format(clock())

/** « ● Vu · 18:00 Crunchyroll · Japon 17:00 » : l'heure japonaise, la moins utile, passe d'un bloc à la ligne. */
@Composable
private fun TimeLine(item: ScheduledEpisode) = Row(Modifier, Arrangement.spacedBy(4.dp)) {
    val seen = stringResource(R.string.schedule_seen)
    val japan = stringResource(R.string.schedule_japan, item.japan.format(clock())).replace(' ', '\u00a0')
    val time = item.estimate?.let { releaseTime(it, item.japan) }
    val strong = SpanStyle(color = if (item.delay == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.ExtraBold)
    if (item.seen) Box(Modifier.padding(top = 5.dp).size(6.dp).background(Palette.Mint, CircleShape))
    Text(
        buildAnnotatedString {
            if (item.seen) {
                withStyle(SpanStyle(color = Palette.Mint, fontWeight = FontWeight.ExtraBold)) { append(seen) }
                append(" · ")
            }
            withStyle(strong) { append(time ?: japan) }
            if (time != null) {
                item.series.links.firstOrNull()?.let { append(" " + it.platform.label) }
                append(" ·\u00a0$japan")
            }
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        // Plus long que la ligne dans la moitié des langues
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** « Ajuster l'heure » : minutes entre la diffusion japonaise et la sortie, avec l'heure que cela donne. */
@Composable
private fun DelayEditor(item: ScheduledEpisode, onClose: () -> Unit, onSave: (Int?) -> Unit) {
    var text by remember { mutableStateOf((item.delay ?: item.usual).toString()) }
    val delay = text.trim().toIntOrNull()?.takeIf { it in DELAYS }
    val save = { value: Int? ->
        onSave(value)
        onClose()
    }
    Column(
        Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 12.dp).background(MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)).padding(12.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.schedule_delay_for, item.series.title), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CompactField(text, { text = it }, Modifier.width(80.dp), isError = delay == null, keyboard = KeyboardType.Number, onDone = { if (delay != null) save(delay) })
            Text(stringResource(R.string.schedule_delay_unit), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.weight(1f))
            if (delay != null) {
                Text("≈", style = MaterialTheme.typography.labelLarge)
                item.series.links.firstOrNull()?.let { PlatformLogo(it.platform, 16.dp) }
                Text(releaseTime(item.japan.plusMinutes(delay.toLong()), item.japan), style = MaterialTheme.typography.labelLarge, color = if (delay == item.usual) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary)
            }
        }
        val number = NumberFormat.getInstance()
        Text(
            stringResource(R.string.schedule_delay_help, number.format(DELAYS.first), number.format(DELAYS.last)),
            style = MaterialTheme.typography.bodySmall,
            color = if (delay == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp, Alignment.End), Alignment.CenterVertically) {
            if (item.delay != null) PlainButton(onClick = { save(null) }) { Text(stringResource(R.string.schedule_delay_reset)) }
            PlainButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) }
            PrimaryButton(onClick = { save(delay) }, enabled = delay != null) { Text(stringResource(R.string.schedule_delay_save)) }
        }
    }
}

/** Séries à venir de la liste et suites annoncées, par saison de sortie. */
@Composable
private fun AnnouncedList(state: AnnouncedState, actions: ScheduleActions) {
    val items = state.items
    if (items.isNullOrEmpty()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)) {
            when {
                items != null -> StateCard(stringResource(R.string.announced_empty))
                state.failed -> StateCard(stringResource(R.string.announced_failed), actions.onRetry)
                else -> KaiLoading(stringResource(R.string.announced_loading))
            }
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items.byPeriod()) { (period, group) ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    periodText(period.season, period.year),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
                )
                group.forEach { AnnouncedRow(it, state, actions.onOpen, actions.onAdd, actions.onHide) }
            }
        }
    }
}

/** Décorative : le titre est écrit à côté. `anime` : celui dont la fiche s'ouvre d'ici. */
@Composable
fun SmallCover(url: String?, modifier: Modifier = Modifier, anime: Int? = null, title: String? = null, color: String? = null) = AsyncImage(
    model = url,
    contentDescription = null,
    modifier = modifier.size(32.dp, 44.dp).perch(anime, url, color = color, title = title).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.outlineVariant),
    contentScale = ContentScale.Crop,
)
