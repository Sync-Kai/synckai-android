package app.synckai.android.ui

import app.synckai.android.service.Members
import app.synckai.android.core.list.Crowd
import app.synckai.android.core.list.Circle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.synckai.android.R
import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.Tally
import app.synckai.android.core.profile.meanIn
import app.synckai.android.core.sync.ListStatus
import coil3.compose.AsyncImage
import java.util.Locale

/** Rubriques du profil, dans l'ordre. */
internal enum class ProfileTopic(@get:StringRes val title: Int, @get:DrawableRes val icon: Int) {
    ACTIVITY(R.string.stats_activity, R.drawable.ic_chart),
    LISTS(R.string.profile_lists, R.drawable.ic_list),
    SCORES(R.string.profile_scores, R.drawable.ic_star),
    TASTES(R.string.profile_tastes, R.drawable.ic_tag),
    CREW(R.string.profile_crew, R.drawable.ic_mic),
    FAVOURITES(R.string.profile_favourites, R.drawable.ic_heart),
}

/** `summary` : ce qu'elle dit une fois repliée. */
internal class ProfilePart(val topic: ProfileTopic, val summary: String?, val content: @Composable ColumnScope.() -> Unit)

private val TWO_COLUMNS = 640.dp
private val THREE_COLUMNS = 900.dp
private val BANNER = 84.dp
private val FACE = 64.dp
private val KAI = 84.dp
private const val ACROSS = 4
internal const val LARGE_TEXT = 1.4f

/** AniList ne compte pas au-delà. */
private const val MOST = 5000
private const val FEW = ACROSS * 2

/** Marge du profil : plus large qu'une page ordinaire dès que ses rubriques tiennent côte à côte. */
@Composable
internal fun profileMargin(): Dp = sideMargin(if (paneWidth() >= TWO_COLUMNS) 1200.dp else 720.dp)

/**
 * Sur un téléphone, les rubriques se déplient l'une après l'autre dans une seule carte ; sur une tablette, chacune a la sienne,
 * toujours ouverte. `head` : la carte du compte et ce qui la suit ; `foot` : après les rubriques.
 */
@Composable
internal fun ProfileLayout(parts: List<ProfilePart>, foot: @Composable ColumnScope.() -> Unit = {}, head: @Composable ColumnScope.() -> Unit) {
    val width = paneWidth()
    // Le choix fait dans une rubrique la suit quand la tablette tourne et change le nombre de colonnes
    val kept = rememberSaveableStateHolder()
    if (width < TWO_COLUMNS) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            head()
            if (parts.isNotEmpty()) Folds(parts, kept)
            foot()
        }
        return
    }
    // MyAnimeList ne donne pas de quoi remplir trois colonnes
    val three = width >= THREE_COLUMNS && parts.any { it.topic == ProfileTopic.TASTES || it.topic == ProfileTopic.CREW }
    fun column(topic: ProfileTopic) = when (topic) {
        ProfileTopic.FAVOURITES -> 0
        ProfileTopic.ACTIVITY -> if (three) 1 else 0
        ProfileTopic.LISTS, ProfileTopic.SCORES -> 1
        ProfileTopic.TASTES, ProfileTopic.CREW -> if (three) 2 else 1
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        repeat(if (three) 3 else 2) { index ->
            Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) {
                if (index == 0) {
                    head()
                    foot()
                }
                parts.filter { column(it.topic) == index }.forEach { part ->
                    key(part.topic) {
                        Panel {
                            Text(stringResource(part.topic.title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                            kept.SaveableStateProvider(part.topic.name) { part.content(this) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Folds(parts: List<ProfilePart>, kept: SaveableStateHolder) {
    var open by rememberSaveable { mutableStateOf<ProfileTopic?>(null) }
    // Au retour sur l'écran, la page reste où elle était
    var tapped by remember { mutableStateOf<ProfileTopic?>(null) }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            parts.forEachIndexed { index, part ->
                key(part.topic) {
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val on = part.topic == open
                    val place = remember { BringIntoViewRequester() }
                    // Celle d'au-dessus se referme : la rubrique touchée ne doit pas partir hors de l'écran
                    LaunchedEffect(on) { if (on && tapped == part.topic) place.bringIntoView() }
                    val toggle = {
                        tapped = part.topic
                        open = if (on) null else part.topic
                    }
                    Column(Modifier.bringIntoViewRequester(place)) {
                        FoldTitle(part, on, toggle)
                        if (on) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(12.dp)) { kept.SaveableStateProvider(part.topic.name) { part.content(this) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun FoldTitle(part: ProfilePart, on: Boolean, toggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = toggle).semantics {
        heading()
        val change = { toggle(); true }
        if (on) collapse(action = change) else expand(action = change)
    }.padding(horizontal = 12.dp, vertical = 4.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    SmallIcon(part.topic.icon, null, 20.dp, MaterialTheme.colorScheme.secondary)
    Text(stringResource(part.topic.title), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1.3f))
    // En très grand texte, le titre a besoin de toute la ligne
    if (LocalDensity.current.fontScale < LARGE_TEXT) Text(if (on) "" else part.summary.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    Box(Modifier.rotate(if (on) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** Bannière, image, nom et les trois nombres. `spoken` : ce que dit le lien vers la page du service ; `circle` : qui suit la personne et qui elle suit ; `kai` : le Kai habillé, dans le coin. */
@Composable
internal fun ProfileHead(name: String, picture: String?, banner: String?, service: Tracker, spoken: String, stats: ProfileStats?, onPage: () -> Unit, circle: CircleActions? = null, kai: (@Composable () -> Unit)? = null) = Surface(
    Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column {
        Box {
            Enlargeable(banner, R.string.banner_open, name, Modifier.fillMaxWidth().height(BANNER)) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f))))) {
                    if (banner != null) AsyncImage(banner, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Row(Modifier.padding(start = 12.dp, end = 12.dp, top = BANNER - 20.dp, bottom = 8.dp), Arrangement.spacedBy(12.dp)) {
                Enlargeable(picture, R.string.image_open, name, Modifier.size(FACE).clip(CircleShape)) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant).border(2.dp, MaterialTheme.colorScheme.surface, CircleShape), Alignment.Center) {
                        // Reste visible quand l'image manque
                        SmallIcon(R.drawable.ic_user, null, 28.dp, MaterialTheme.colorScheme.onSurfaceVariant)
                        if (picture != null) AsyncImage(picture, null, Modifier.fillMaxSize().padding(2.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    }
                }
                Column(Modifier.weight(1f).padding(top = 24.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                    Row(
                        Modifier.heightIn(min = 40.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onPage).semantics { contentDescription = spoken },
                        Arrangement.spacedBy(8.dp),
                        Alignment.CenterVertically,
                    ) {
                        Text(service.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SmallIcon(R.drawable.ic_external, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (kai != null) Spacer(Modifier.width(KAI))
            }
            if (kai != null) Box(Modifier.align(Alignment.TopEnd).padding(top = BANNER - 40.dp, end = 12.dp).size(KAI)) { kai() }
        }
        if (stats != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.spacedBy(8.dp)) {
                listOf<Pair<Number, Int>>(stats.animes to R.string.profile_animes, stats.episodes to R.string.profile_episodes, stats.days to R.string.profile_days).forEach { (value, label) ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                        val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        Text(numberText(value), style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize))
                        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        if (circle != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CircleRow(circle)
        }
    }
}

/** `circle` : `null` tant qu'il n'est pas lu ; la ligne reste, elle mène aux listes. */
class CircleActions(val circle: Circle?, val onOpen: (Members) -> Unit)

/** « te suivent » et « que tu suis » : trois visages, le nombre, et la liste d'une touche. L'un sous l'autre en très grand texte. */
@Composable
private fun CircleRow(actions: CircleActions) {
    val halves: @Composable (Modifier) -> Unit = { half ->
        val followers = actions.circle?.followers
        val following = actions.circle?.following
        CrowdLink(followers, if (followers == null) stringResource(R.string.members_followers) else pluralStringResource(R.plurals.circle_followers, followers.total), half) { actions.onOpen(Members.FOLLOWERS) }
        CrowdLink(following, stringResource(if (following == null) R.string.feed_following else R.string.circle_following), half) { actions.onOpen(Members.FOLLOWED) }
    }
    if (LocalDensity.current.fontScale < LARGE_TEXT) Row(Modifier.fillMaxWidth()) { halves(Modifier.weight(1f)) } else Column { halves(Modifier.fillMaxWidth()) }
}

/** Visages qui se chevauchent. Décoratifs : les noms sont écrits à côté, ou dans la liste. */
@Composable
internal fun FaceStack(faces: List<PersonLink>) = Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
    faces.forEach { AsyncImage(it.picture, null, Modifier.size(32.dp).border(2.dp, MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant), contentScale = ContentScale.Crop) }
}

@Composable
private fun CrowdLink(crowd: Crowd?, label: String, modifier: Modifier, onClick: () -> Unit) = Row(
    modifier.heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    val faces = crowd?.members.orEmpty().take(3)
    if (faces.isEmpty()) SmallIcon(R.drawable.ic_user, null, 20.dp, MaterialTheme.colorScheme.onSurfaceVariant) else FaceStack(faces)
    Column(Modifier.weight(1f)) {
        if (crowd != null) Text(numberText(crowd.total.coerceAtMost(MOST)) + if (crowd.total >= MOST) "+" else "", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1)
        Text(label, style = if (crowd == null) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Les rubriques tirées des statistiques et des favoris. Une rubrique vide n'est pas affichée. */
@Composable
internal fun statsParts(stats: ProfileStats?, favourites: Person?, onAnime: (Int) -> Unit, onPerson: (PersonKind, Int) -> Unit): List<ProfilePart> = buildList {
    if (stats != null) {
        val statuses = stats.statuses.filterValues { it > 0 }
        if (statuses.isNotEmpty()) {
            val (status, count) = statuses.maxBy { it.value }
            add(ProfilePart(ProfileTopic.LISTS, stringResource(status.label) + " " + numberText(count)) { StatusBars(stats.statuses) })
        }
        val mean = stats.mean?.let { meanIn(stats.format, it) }?.let { "${numberText(it.value)} / ${it.max}" }
        if (mean != null || stats.scores.isNotEmpty() || (stats.rewatched ?: 0) > 0) add(ProfilePart(ProfileTopic.SCORES, mean) { Scores(stats, mean) })
        val tastes = tastes(stats)
        if (tastes.isNotEmpty()) add(ProfilePart(ProfileTopic.TASTES, stats.genres.firstOrNull()?.let { genreText(it.name) }) { Tabs(tastes) })
        val crew = listOf(R.string.profile_studios to stats.studios, R.string.profile_voices to stats.voices, R.string.page_staff to stats.staff).filter { it.second.isNotEmpty() }
        if (crew.isNotEmpty()) add(ProfilePart(ProfileTopic.CREW, crew.first().second.first().name) { Tabs(crew.map { (title, tallies) -> ProfileTab(title) { BarRows(tallies.linked(onPerson)) } }) })
    }
    if (favourites == null) return@buildList
    val tabs = listOfNotNull(
        favourites.works.takeIf { it.isNotEmpty() }?.let { works -> ProfileTab(R.string.profile_animes) { Covers(works.map { Cover(it.title, it.cover) { onAnime(it.anime) } }, 5f / 7, RoundedCornerShape(6.dp)) } },
        favourites.characters.takeIf { it.isNotEmpty() }?.let { people -> ProfileTab(R.string.page_characters) { Faces(people, onPerson) } },
        favourites.people.takeIf { it.isNotEmpty() }?.let { people -> ProfileTab(R.string.page_staff) { Faces(people, onPerson) } },
        favourites.studios.takeIf { it.isNotEmpty() }?.let { studios -> ProfileTab(R.string.profile_studios) { Column { studios.forEach { LinkRow(null, it) { onPerson(it.kind, it.id) } } } } },
    )
    val first = favourites.works.firstOrNull()?.title ?: (favourites.characters + favourites.people + favourites.studios).firstOrNull()?.name
    if (tabs.isNotEmpty()) add(ProfilePart(ProfileTopic.FAVOURITES, first) { Tabs(tabs) })
}

@Composable
private fun Scores(stats: ProfileStats, mean: String?) {
    val aside = listOfNotNull(
        stringResource(R.string.profile_mean).takeIf { mean != null },
        stats.deviation?.let { stringResource(R.string.profile_deviation, numberText(meanIn(stats.format, it).value)) },
    )
    if (mean != null) Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(mean, style = MaterialTheme.typography.headlineSmall)
        Text(aside.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (stats.scores.isNotEmpty()) BarColumns(stats.scores.columns(), if (stats.scores.size > MAX_LABELS) Caps.PEAK else Caps.ALL)
    // MyAnimeList ne donne pas la répartition des notes
    stats.rewatched?.let { Text(pluralStringResource(R.plurals.profile_rewatched, it, it), style = MaterialTheme.typography.labelLarge) }
}

/** `caption` : son nom entier, quand l'onglet l'abrège. */
private class ProfileTab(@get:StringRes val title: Int, @get:StringRes val caption: Int? = null, val content: @Composable () -> Unit)

private fun tastes(stats: ProfileStats): List<ProfileTab> = buildList {
    val rated: @Composable (Tally, String) -> Bar = { tally, name -> Bar(name, tally.count, mean = tally.mean?.let { numberText(meanIn(stats.format, it).value) }) }
    if (stats.genres.isNotEmpty()) add(ProfileTab(R.string.profile_genres) { BarRows(stats.genres.map { rated(it, genreText(it.name)) }) })
    if (stats.tags.isNotEmpty()) add(ProfileTab(R.string.page_tags) { BarRows(stats.tags.map { rated(it, tagText(it.name)) }) })
    if (stats.formats.isNotEmpty()) add(ProfileTab(R.string.profile_formats) { BarRows(stats.formats.map { Bar(formatText(it.name), it.count) }) })
    if (stats.lengths.isNotEmpty()) add(ProfileTab(R.string.profile_episodes, R.string.profile_lengths) { BarRows(stats.lengths.map { Bar(it.name.replace('-', '–'), it.count) }) })
    if (stats.countries.isNotEmpty()) add(ProfileTab(R.string.profile_countries) {
        val locale = LocalConfiguration.current.locales[0]
        BarRows(stats.countries.map { Bar(Locale.Builder().setRegion(it.name).build().getDisplayCountry(locale), it.count) })
    })
    if (stats.decades.isNotEmpty()) add(ProfileTab(R.string.profile_decades) { BarColumns(stats.decades.columns(), Caps.ALL) })
    if (stats.started.isNotEmpty()) add(ProfileTab(R.string.profile_years, R.string.profile_started) { BarColumns(stats.started.columns(), if (stats.started.size > MAX_LABELS) Caps.PEAK else Caps.ALL) })
}

/** Un choix en haut, son contenu dessous. Seul, le nom du choix reste écrit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tabs(tabs: List<ProfileTab>) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val at = chosen.coerceAtMost(tabs.lastIndex)
    if (tabs.size == 1) PanelTitle(tabs[0].title)
    else FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        tabs.forEachIndexed { index, tab -> ChoiceChip(stringResource(tab.title), index == at) { chosen = index } }
    }
    tabs[at].caption?.let { PanelTitle(it) }
    key(at) { tabs[at].content() }
}

private class Cover(val name: String, val picture: String?, val onClick: () -> Unit)

@Composable
private fun Faces(people: List<PersonLink>, onPerson: (PersonKind, Int) -> Unit) = Covers(people.map { Cover(it.name, it.picture) { onPerson(it.kind, it.id) } }, 1f, CircleShape)

/** Quatre par ligne, deux lignes puis « Voir tout ». */
@Composable
private fun Covers(covers: List<Cover>, ratio: Float, shape: Shape) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    var all by rememberSaveable { mutableStateOf(false) }
    (if (all) covers else covers.take(FEW)).chunked(ACROSS).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { cover ->
                Column(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = cover.onClick), Arrangement.spacedBy(4.dp)) {
                    // Décoratif : le nom est écrit dessous
                    AsyncImage(cover.picture, null, Modifier.fillMaxWidth().aspectRatio(ratio).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                    Text(cover.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            repeat(ACROSS - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    if (covers.size > FEW) PlainButton(onClick = { all = !all }) { Text(stringResource(if (all) R.string.page_less else R.string.page_show_all)) }
}

private fun List<Tally>.linked(onPerson: (PersonKind, Int) -> Unit) = map { tally -> Bar(tally.name, tally.count, onClick = tally.link?.let { { onPerson(it.kind, it.id) } }) }

@Composable
internal fun StatusBars(statuses: Map<ListStatus, Int>) = BarRows(statuses.map { (status, count) -> Bar(stringResource(status.label), count, status.color) })
