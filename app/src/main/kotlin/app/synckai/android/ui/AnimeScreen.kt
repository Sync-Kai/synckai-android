package app.synckai.android.ui

import app.synckai.android.service.Around
import app.synckai.android.core.list.Topic
import app.synckai.android.core.list.talks
import app.synckai.android.core.list.seenOf
import app.synckai.android.service.OriginState
import app.synckai.android.service.Heart
import app.synckai.android.core.list.Like
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.kai.costumeOf
import app.synckai.android.core.list.AiringStatus
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.Badge
import app.synckai.android.core.list.ListEdit
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.Resume
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.list.Series
import app.synckai.android.core.list.decode
import app.synckai.android.data.malPage
import app.synckai.android.service.AnimePageState
import app.synckai.android.service.SeriesNotice
import app.synckai.android.service.SynopsisTranslation
import app.synckai.android.service.TranslationStep
import app.synckai.android.ui.theme.CoverTheme
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage

private const val FOLDED_LINES = 5
private const val FADE_MS = 250
private val COVER = DpSize(100.dp, 142.dp)

fun aniListPage(id: Int) = "https://anilist.co/anime/$id"

class AnimeActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onEdit: (Series, ListEdit) -> Unit = { _, _ -> },
    val onComment: (Series) -> Unit = {},
    /** Statut, épisodes, note, dates et revisionnages. */
    val onEditEntry: (AnimePage) -> Unit = {},
    val onOrder: (AnimePage) -> Unit = {},
    val onSimilar: (AnimePage) -> Unit = {},
    val onOpen: (String) -> Unit = {},
    /** Synopsis à traduire, et si le téléchargement de la langue est accepté. */
    val onTranslate: (String, Boolean) -> Unit = { _, _ -> },
    val onKeepOriginal: () -> Unit = {},
    /** Un autre anime, dans SyncKai. */
    val onAnime: (Int) -> Unit = {},
    /** Une autre fiche : personnage, équipe, studio. */
    val onPerson: (PersonKind, Int) -> Unit = { _, _ -> },
    /** Les autres animes de ce tag. */
    val onTag: (String) -> Unit = {},
    /** Favoris et œuvre d'origine : `null` sans compte AniList. */
    val onLove: ((Like) -> Unit)? = null,
    val onPlanOrigin: ((Int) -> Unit)? = null,
    val onDropOrigin: (Int) -> Unit = {},
    /** Une critique, en entier. */
    val onReview: (Int) -> Unit = {},
    /** Un sujet du forum, et si la personne n'en est pas encore là. */
    val onTalk: (Topic, Boolean) -> Unit = { _, _ -> },
    /** Hauteur de la barre du bas, 0 sans elle : ce qui flotte au-dessus de la page se pose plus haut. */
    val onFoot: (Int) -> Unit = {},
)

/** Fiche d'un anime, d'après la carte « En lecture » de l'extension. `series` : son entrée dans « Mes séries », `parent` : l'écran d'où l'on vient, `null` quand la fiche est à côté de lui, `format` : celui des notes de « Mes séries », `null` tant qu'il est inconnu. */
@Composable
fun AnimeScreen(state: AnimePageState, series: Series?, busy: Boolean, notice: SeriesNotice?, now: Long, parent: String?, links: EntryLinks, actions: AnimeActions, translation: SynopsisTranslation? = null, resume: Resume? = null, format: ScoreFormat? = null, heart: Heart? = null, origins: Map<Int, OriginState> = emptyMap(), around: Around = Around(), shield: Boolean = true) = key(state.id) {
    // Affiche et titre de la liste d'où l'on vient, déjà là
    val flight = LocalCoverFlight.current
    val known = remember { flight?.known(state.id) }
    val cover = remember { known?.cover ?: series?.cover }
    val fade = remember { Animatable(if (state.page == null) 0f else 1f) }
    // Lue pendant le vol, elle attend l'atterrissage : la composer d'un coup le ferait sauter
    val waiting by remember { derivedStateOf { fade.value < 1f } }
    val page = state.page.takeIf { !waiting || flight?.flying == null }
    LaunchedEffect(page != null) { if (page != null) fade.animateTo(1f, tween(FADE_MS)) }
    Box {
        // Reste dessous pendant le fondu : l'affiche, à la même place, ne pâlit pas
        if (waiting) PageFrame(known?.color ?: series?.color) { PageColumn(parent, actions.onBack) {
            val title = series?.title ?: known?.title
            if (title != null) LoadingHeading(state.id, title, cover ?: series?.cover, known?.color ?: series?.color, series, format, !state.failed)
            else if (!state.failed) KaiLoading(stringResource(R.string.page_loading))
            if (state.failed) StateCard(stringResource(R.string.page_failed), actions.onRetry)
        } }
        if (page != null) PageFrame(page.color, Modifier.graphicsLayer { alpha = fade.value }) {
            val scroll = rememberScrollState()
            val parts = rememberPageParts(scroll)
            val addable = series == null && page.listed == null && page.canList && (links.aniList || links.mal)
            Column {
                PageColumn(parent, actions.onBack, Modifier.weight(1f), scroll) {
                    parts.Part(PagePart.HEADING) { Heading(page, cover, now, heart, actions) }
                    if (addable) parts.Part(PagePart.ADD) { AddToList(state, page, notice, actions) }
                    else if (series != null || page.listed != null) parts.Part(PagePart.LIST) {
                        if (resume != null && series != null) ResumeBlock(resume, series, page.links, busy, actions.onOpen, actions.onEdit)
                        YourList(state, page, series, busy, notice, actions)
                    }
                    val seen = series?.let { seenOf(it.status, it.progress, page.episodes) } ?: page.listed.let { seenOf(it?.status, it?.progress ?: 0, page.episodes) }
                    around.friends?.takeIf { it.isNotEmpty() }?.let { friends -> parts.Part(PagePart.FRIENDS) { FriendsCard(friends, seen, page.score) { actions.onPerson(PersonKind.MEMBER, it) } } }
                    around.topics?.takeIf { it.isNotEmpty() }?.let { topics -> parts.Part(PagePart.TALKS) { TalksCard(remember(topics, page.episodes) { topics.talks(page.episodes) }, seen, now, shield, around.next != null, actions.onTalk) { actions.onOpen("https://anilist.co/forum/recent?media=${page.id}") } } }
                    if (page.links.isNotEmpty() || page.details.trailer != null) parts.Part(if (page.links.isNotEmpty()) PagePart.WATCH else PagePart.TRAILER) { Watch(page, actions.onOpen) }
                    page.details.origin?.let { parts.Part(PagePart.ORIGIN) { OriginCard(it, origins[it.id], actions.onPlanOrigin, actions.onDropOrigin, actions.onOpen) } }
                    page.synopsis?.let { parts.Part(PagePart.SYNOPSIS) { Synopsis(R.string.page_synopsis, it, translation, actions.onTranslate, actions.onKeepOriginal) } }
                    Details(page.details, parts, actions)
                    parts.Part(PagePart.INFO) {
                        Facts(page.details, actions)
                        More(page, links, actions)
                    }
                }
                ThumbBar(state, page, series, addable, busy, notice, now, resume, parts, actions)
            }
            FoldedHeading(page, parent, parts, actions.onBack)
        }
    }
}

/** Fond aux couleurs de l'affiche. Rien n'est posé sous les barres d'Android. */
@Composable
private fun PageFrame(color: String?, modifier: Modifier = Modifier, content: @Composable () -> Unit) = CoverTheme(color) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) { content() }
}

@Composable
private fun PageColumn(parent: String?, onBack: () -> Unit, modifier: Modifier = Modifier, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = sideMargin(), vertical = PART_GAP),
    Arrangement.spacedBy(PART_GAP),
) {
    PageTop(parent, R.string.page_title, onBack)
    content()
}

/** Retour vers `parent`, ou « Fermer » quand la fiche est à côté de la liste. */
@Composable
fun PageTop(parent: String?, @StringRes title: Int, onBack: () -> Unit) {
    if (parent != null) BackLine(parent, stringResource(title), onBack)
    else Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
        RowButton(R.drawable.ic_close, stringResource(R.string.page_close), true, 40.dp, onClick = onBack)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Heading(page: AnimePage, known: String?, now: Long, heart: Heart?, actions: AnimeActions) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column {
        Enlargeable(page.banner, R.string.banner_open, page.title) { Banner(page.banner, page.color) }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Enlargeable(page.cover, R.string.image_open, page.title, Modifier.raised(36.dp).size(COVER).perch(page.id, page.cover, page = true).clip(RoundedCornerShape(6.dp))) {
                    Portrait(known ?: page.cover, Modifier.fillMaxSize())
                    // La grande se pose sur la petite, sans blanc entre les deux
                    if (known != null) AsyncImage(fadingIn(page.cover), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column(Modifier.weight(1f).padding(top = 8.dp), Arrangement.spacedBy(4.dp)) {
                    Text(page.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    val small = MaterialTheme.typography.bodySmall
                    page.english?.let { Text(it, style = small, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    val period = page.year?.let { if (page.season != null) periodText(page.season, it) else it.toString() }
                    val episodes = page.episodes?.takeIf { it > 1 }?.let { pluralStringResource(R.plurals.entry_episodes, it, it) }
                    Text(listOfNotNull(page.format?.let { formatText(it) }, period, episodes, page.minutes?.let { timeText(it) }).joinToString(" · "), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // L'année seule est déjà écrite plus haut
                    page.details.start?.takeUnless { it.month == null && it.year == page.year }?.let { start ->
                        val resources = LocalResources.current
                        val first = resources.dateText(start)
                        val end = page.details.end?.takeIf { it != start }
                        val dates = if (end != null) "$first – ${resources.dateText(end)}" else if (page.airing == AiringStatus.RELEASING && start.day != null) stringResource(R.string.page_since, first) else first
                        Text(dates, style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val origin = sourceText(page.details.source)?.let { stringResource(R.string.page_origin, it) }
                    val studio = page.details.studios.firstOrNull()
                    if (page.studio != null || origin != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Le point suit le studio, pour ne pas commencer une ligne
                        page.studio?.let { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Text(it, style = small, color = if (studio == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary, modifier = if (studio == null) Modifier else Modifier.clickable(role = Role.Button) { actions.onPerson(studio.kind, studio.id) })
                            if (origin != null) Text("·", style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } }
                        origin?.let { Text(it, style = small, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            if (page.airing != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                page.airing?.let { AiringChip(it) }
                page.next?.takeIf { it.at > now }?.let { Text(badgeText(Badge.Upcoming(it.episode, it.at - now)), style = MaterialTheme.typography.labelMedium, color = Palette.Lavender) }
            }
            if (page.genres.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) { page.genres.forEach { Pill(genreText(it)) } }
                costumeOf(page.genres, page.details.tags)?.let { NamedKai(it, Modifier.size(56.dp)) }
            }
            Figures(page, heart, actions.onLove)
        }
    }
}

/** Ce que la liste sait déjà. Même place pour l'affiche et le titre que dans `Heading` : ils ne bougent plus quand la fiche arrive. */
@Composable
private fun LoadingHeading(anime: Int, title: String, cover: String?, color: String?, series: Series?, format: ScoreFormat?, loading: Boolean) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column {
        Banner(null, color)
        Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
            Portrait(cover, Modifier.raised(36.dp).size(COVER).perch(anime, cover, page = true))
            Column(Modifier.weight(1f).padding(top = 8.dp), Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                if (series != null) {
                    val small = MaterialTheme.typography.bodySmall
                    Text(stringResource(series.status.label) + " · " + progressText(series.progress, series.episodes), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (format != null) series.score?.let(format::decode)?.let { Text(stringResource(R.string.page_your_score) + " · " + stringResource(R.string.series_score_value, numberText(it)), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (loading) KaiLoading(stringResource(R.string.page_loading), small = true)
            }
        }
    }
}

/** L'entrée de « Mes séries » a en plus − et +. */
@Composable
private fun YourList(state: AnimePageState, page: AnimePage, series: Series?, busy: Boolean, notice: SeriesNotice?, actions: AnimeActions) {
    val listed = page.listed
    when {
        series != null -> Panel {
            ListHeading(page, !state.kept, actions.onEditEntry)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(series.status.label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                ProgressStepper(series, busy, actions.onEdit)
            }
            Mine(page)
            Comment(page, series, actions.onComment)
            notice?.let { Notice(it) }
        }
        listed != null -> Panel {
            ListHeading(page, !state.kept, actions.onEditEntry)
            Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(listed.status.label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                if (listed.progress > 0) Text(progressText(listed.progress, page.episodes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Mine(page)
            Comment(page, Series(page.id, page.title, page.cover), actions.onComment)
            notice?.let { Notice(it) }
        }
    }
}

/** « + À regarder », dans la page ou dans la barre du bas. */
@Composable
internal fun AddToList(state: AnimePageState, page: AnimePage, notice: SeriesNotice?, actions: AnimeActions) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val label = stringResource(R.string.announced_add_label, page.title)
    PrimaryButton(onClick = actions.onAdd, Modifier.fillMaxWidth().semantics { contentDescription = label }, enabled = !state.adding) { Text(stringResource(if (state.notAdded) R.string.action_retry else R.string.announced_add)) }
    notice?.let { Notice(it) }
    if (state.notAdded) Text(stringResource(R.string.announced_not_added), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

/** « Ta liste », et de quoi la modifier si la fiche connaît l'entrée. */
@Composable
private fun ListHeading(page: AnimePage, sure: Boolean, onEdit: (AnimePage) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(stringResource(R.string.page_list), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    if (page.listed != null) PlainButton(onClick = { onEdit(page) }, enabled = sure) {
        SmallIcon(R.drawable.ic_pencil, null, 16.dp)
        Text(stringResource(R.string.entry_edit), modifier = Modifier.padding(start = 8.dp))
    }
}

/** Note, dates et revisionnages de la personne. */
@Composable
private fun Mine(page: AnimePage) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val resources = LocalResources.current
    page.myScore?.let { Info(R.string.page_your_score, stringResource(R.string.series_score_value, numberText(it))) }
    page.startedOn?.let { Info(R.string.page_started, resources.dateText(it)) }
    page.finishedOn?.let { Info(R.string.page_finished, resources.dateText(it)) }
    page.customLists.filterValues { it }.keys.takeIf { it.isNotEmpty() }?.let { Info(R.string.lists_title, it.joinToString(", ")) }
    page.listed?.repeat?.takeIf { it > 0 }?.let { Text(pluralStringResource(R.plurals.profile_rewatched, it, it), style = MaterialTheme.typography.bodySmall) }
}

/** Commentaire de la personne : entier, il n'est lu que par elle. */
@Composable
private fun Comment(page: AnimePage, series: Series, onComment: (Series) -> Unit) = Column {
    page.comment?.let {
        PanelTitle(R.string.page_comment)
        Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
    }
    val label = when {
        page.comment != null -> R.string.page_comment_edit
        page.listed != null -> R.string.page_comment_add
        // Sans compte AniList, la fiche ne dit pas s'il y en a un
        else -> R.string.notes_title
    }
    PlainButton(onClick = { onComment(series) }, Modifier.offset(x = (-12).dp)) { Text(stringResource(label)) }
}

@Composable
fun Synopsis(@StringRes title: Int, original: String, translation: SynopsisTranslation?, onTranslate: (String, Boolean) -> Unit, onKeepOriginal: () -> Unit) = Panel {
    var showOriginal by rememberSaveable { mutableStateOf(false) }
    val translated = translation?.text
    val text = translated?.takeUnless { showOriginal } ?: original
    var open by rememberSaveable { mutableStateOf(false) }
    // Court, il n'a pas de bouton
    var long by remember { mutableStateOf(false) }
    PanelTitle(title)
    Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = if (open) Int.MAX_VALUE else FOLDED_LINES, overflow = TextOverflow.Ellipsis, onTextLayout = { long = if (open) it.lineCount > FOLDED_LINES else it.hasVisualOverflow })
    // Le texte des boutons s'aligne sur celui du synopsis
    FlowRow(Modifier.offset(x = (-12).dp)) {
        if (long) PlainButton(onClick = { open = !open }) { Text(stringResource(if (open) R.string.page_less else R.string.page_more)) }
        // AniList écrit ses synopsis en anglais
        TranslateButton(translation, showOriginal, { onTranslate(original, false) }) { showOriginal = !showOriginal }
    }
    if (translation != null && translated == null && !translation.step.waiting) TranslationStatus(translation.step, R.string.page_translate_ask, { onTranslate(original, it) }, onKeepOriginal)
    Text(stringResource(if (text === original) R.string.page_source else R.string.page_source_translated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** « Traduire », puis où en est la traduction, puis de quoi passer d'un texte à l'autre. Rien en anglais. */
@Composable
internal fun TranslateButton(translation: SynopsisTranslation?, original: Boolean, onTranslate: () -> Unit, onSwitch: () -> Unit) = when {
    LocalConfiguration.current.locales[0].language == "en" -> {}
    translation?.text != null -> PlainButton(onClick = onSwitch) { Text(stringResource(if (original) R.string.page_translated else R.string.page_original)) }
    translation == null -> PlainButton(onClick = onTranslate) { Text(stringResource(R.string.page_translate)) }
    // À la place du bouton : la page ne bouge pas
    translation.step.waiting -> Box(Modifier.padding(start = 12.dp).heightIn(min = 48.dp), Alignment.CenterStart) {
        val downloading = translation.step == TranslationStep.DOWNLOADING
        KaiLoading(stringResource(if (downloading) R.string.page_translate_downloading else R.string.page_translating), if (downloading) KaiFace.BUSY else KaiFace.THINKING, small = true)
    }
    else -> {}
}

/** Le bouton, et ce qu'il demande ou annonce, au-dessus d'un texte traduit en entier. */
@Composable
internal fun TranslateBlock(translation: SynopsisTranslation?, original: Boolean, translated: Boolean, onTranslate: (Boolean) -> Unit, onKeepOriginal: () -> Unit, onSwitch: () -> Unit) = Column {
    TranslateButton(translation, original, { onTranslate(false) }, onSwitch)
    if (translation != null && translation.text == null && !translation.step.waiting) TranslationStatus(translation.step, R.string.talk_translate_ask, onTranslate, onKeepOriginal)
    if (translated) Text(stringResource(R.string.page_source_translated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** `ask` : demande de télécharger la langue. */
@Composable
internal fun TranslationStatus(step: TranslationStep, @StringRes ask: Int, onTranslate: (Boolean) -> Unit, onCancel: () -> Unit) {
    // Les boutons s'ouvrent souvent sous le bas de l'écran
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(step) { view.bringIntoView() }
    Column(Modifier.bringIntoViewRequester(view).padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp)) {
        if (step == TranslationStep.ASKING) {
            Hint(stringResource(ask))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(onClick = { onTranslate(true) }) { Text(stringResource(R.string.page_translate_download)) }
                PlainButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
            }
        } else {
            Text(stringResource(R.string.page_translate_failed), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            // La langue déjà là, rien n'est redemandé
            SecondaryButton(onClick = { onTranslate(false) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

/** Une ligne par action : leurs noms, de longueurs très différentes selon la langue, ne tiendraient pas côte à côte. */
@Composable
private fun More(page: AnimePage, links: EntryLinks, actions: AnimeActions) = Surface(shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column {
        if (links.aniList) {
            MoreRow(stringResource(R.string.order_title), { SmallIcon(R.drawable.ic_list, null, 18.dp) }) { actions.onOrder(page) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MoreRow(stringResource(R.string.similar_title), { SmallIcon(R.drawable.ic_sparkles, null, 18.dp) }) { actions.onSimilar(page) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        val aniList = Tracker.ANILIST to aniListPage(page.id)
        val mal = page.malId?.takeIf { links.mal }?.let { Tracker.MAL to malPage(it) }
        (if (links.malFirst) listOfNotNull(mal, aniList) else listOfNotNull(aniList, mal)).forEachIndexed { index, (service, address) ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MoreRow(service.label, { TrackerLogo(service, 18.dp) }, stringResource(R.string.series_open_title_on, page.title, service.label)) { actions.onOpen(address) }
        }
    }
}

/** `spoken` : la ligne sort de SyncKai, et le dit. */
@Composable
private fun MoreRow(text: String, icon: @Composable () -> Unit, spoken: String? = null, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp).then(if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken }),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    icon()
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    if (spoken != null) SmallIcon(R.drawable.ic_external, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
}
