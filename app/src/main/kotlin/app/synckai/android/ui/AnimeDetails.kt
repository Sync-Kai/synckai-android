package app.synckai.android.ui

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.collapse
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.selection.toggleable
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.service.OriginState
import app.synckai.android.service.Heart
import app.synckai.android.core.list.Origin
import app.synckai.android.core.list.Like
import app.synckai.android.core.list.AiringStatus
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.core.list.AnimeCharacter
import app.synckai.android.core.list.AnimeDetails
import app.synckai.android.core.list.AnimePage
import app.synckai.android.core.list.AnimeTag
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.Ranking
import app.synckai.android.core.list.RelatedAnime
import app.synckai.android.core.list.Relation
import app.synckai.android.core.list.MediaReview
import app.synckai.android.core.list.StaffMember
import app.synckai.android.R
import app.synckai.android.ui.theme.Palette
import coil3.compose.AsyncImage

private const val FEW_TAGS = 8
private const val FEW_RELATED = 3
private const val FEW_STAFF = 5
internal val PORTRAIT = Modifier.padding(bottom = 8.dp).size(88.dp, 124.dp)

/** Largeur minimale d'une case de la grille, au-delà de trois colonnes. */
private val CELL = 104.dp
private val CELL_PORTRAIT = Modifier.padding(bottom = 8.dp).fillMaxWidth().aspectRatio(88f / 124f)

/** Note, popularité et favoris sur une ligne, puis les classements. */
@Composable
internal fun Figures(page: AnimePage, heart: Heart?, onLove: ((Like) -> Unit)?) {
    val details = page.details
    val tiles = listOfNotNull(
        page.score?.let { "★ ${numberText(it / 10.0)}" to R.string.profile_mean },
        details.popularity?.let { numberText(it) to R.string.page_popularity },
        details.favourites?.takeIf { onLove == null }?.let { numberText(it) to R.string.page_favourites },
    )
    if (tiles.isNotEmpty() || onLove != null) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        tiles.forEach { (value, label) -> Tile(value, stringResource(label), Modifier.weight(1f)) }
        if (onLove != null) HeartTile(heart?.like ?: Like(details.favourites ?: 0, details.loved), heart?.busy == true, Modifier.weight(1f), onLove)
        // Une case seule garde sa largeur ; à deux, elles se partagent la ligne
        if (tiles.size + (if (onLove != null) 1 else 0) == 1) Spacer(Modifier.weight(2f))
    }
    if (heart?.failed == true) Text(stringResource(R.string.entry_search_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    if (details.rankings.isNotEmpty()) Column { details.rankings.forEach { Text(rankingText(it), style = MaterialTheme.typography.labelMedium, color = Palette.Butter) } }
}

/** Le même nombre, et l'appui ajoute aux favoris d'AniList, ou en retire. */
@Composable
private fun HeartTile(like: Like, busy: Boolean, modifier: Modifier, onLove: (Like) -> Unit) = Column(
    modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant).toggleable(like.mine, enabled = !busy, role = Role.Switch) { onLove(like) }.padding(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val style = MaterialTheme.typography.headlineSmall
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        HeartIcon(like.mine, 18.dp)
        Text(numberText(like.count), style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize))
    }
    Text(stringResource(R.string.page_favourites), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
internal fun HeartIcon(mine: Boolean, size: Dp) = SmallIcon(if (mine) R.drawable.ic_heart_full else R.drawable.ic_heart, null, size, if (mine) Palette.Sakura else MaterialTheme.colorScheme.onSurfaceVariant)

/** Le manga ou le roman d'origine, replié. `onPlan` : `null` sans compte AniList. */
@Composable
internal fun OriginCard(origin: Origin, state: OriginState?, onPlan: ((Int) -> Unit)?, onDrop: (Int) -> Unit, onOpen: (String) -> Unit) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    var open by rememberSaveable { mutableStateOf(false) }
    val listed = if (state == null || state.busy && state.entry == null) origin.listed else state.listed
    val small = MaterialTheme.typography.bodySmall
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open }.semantics { if (open) collapse { open = false; true } else expand { open = true; true } }.padding(12.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Portrait(origin.cover, Modifier.size(44.dp, 62.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.origin_title), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Text(origin.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val format = when (origin.format) {
                    "MANGA" -> stringResource(R.string.source_manga)
                    "NOVEL" -> stringResource(R.string.source_light_novel)
                    "ONE_SHOT" -> "one-shot"
                    else -> null
                }
                Text(listOfNotNull(format?.replaceFirstChar { it.titlecase() }, origin.status?.let { stringResource(it.published) }).joinToString(" · "), style = small, color = muted)
            }
            Box(Modifier.rotate(if (open) 180f else 0f)) { SmallIcon(R.drawable.ic_chevron_down, null, 16.dp, muted) }
        }
        if (open) Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            val years = listOfNotNull(origin.start, origin.end).distinct().joinToString(" – ").ifEmpty { null }
            val facts = listOfNotNull(origin.chapters?.let { pluralStringResource(R.plurals.origin_chapters, it, it) }, origin.volumes?.let { pluralStringResource(R.plurals.origin_volumes, it, it) }, years)
            if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.origin_unknown), style = small, color = muted)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                val half = Modifier.weight(1f)
                val planned = stringResource(R.string.origin_planned)
                if (listed != null) Row(half, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                    SmallIcon(R.drawable.ic_check, null, 16.dp, Palette.Mint)
                    Text(if (listed == ListStatus.PLANNING) planned else stringResource(listed.label), style = MaterialTheme.typography.labelLarge)
                    if (state?.entry != null) PlainButton(onClick = { onDrop(origin.id) }, enabled = !state.busy) { Text(stringResource(R.string.series_remove_confirm)) }
                } else if (onPlan != null) SecondaryButton(onClick = { onPlan(origin.id) }, half, enabled = state?.busy != true) { Text("+ $planned") }
                val label = stringResource(R.string.series_open_title_on, origin.title, Tracker.ANILIST.label)
                SecondaryButton(onClick = { onOpen("https://anilist.co/manga/${origin.id}") }, half.semantics { contentDescription = label }) {
                    Text(Tracker.ANILIST.label, Modifier.padding(end = 8.dp))
                    SmallIcon(R.drawable.ic_external, null, 14.dp, muted)
                }
            }
            if (state?.failed == true) Text(stringResource(R.string.entry_search_failed), style = small, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** D'un livre, pas d'une diffusion. */
private val AiringStatus.published
    get() = when (this) {
        AiringStatus.RELEASING -> R.string.origin_releasing
        AiringStatus.FINISHED -> R.string.origin_finished
        AiringStatus.NOT_YET_RELEASED -> R.string.origin_upcoming
        AiringStatus.HIATUS -> R.string.origin_hiatus
        AiringStatus.CANCELLED -> R.string.origin_cancelled
    }

/** « N° 3 des plus populaires · Automne 2026 ». */
@Composable
private fun rankingText(ranking: Ranking): String {
    val period = if (ranking.year == null) stringResource(R.string.page_all_time) else periodText(ranking.season, ranking.year)
    return stringResource(if (ranking.popular) R.string.page_rank_popular else R.string.page_rank_rated, ranking.rank) + " · " + period
}

/** Où le regarder, et sa bande-annonce. */
@Composable
fun Watch(page: AnimePage, onOpen: (String) -> Unit) {
    Panel { Where(page.links, onOpen, page.details.trailer) }
}

/** Les blocs sous le synopsis. Un bloc sans donnée n'est pas affiché. */
@Composable
internal fun Details(details: AnimeDetails, parts: PageParts, actions: AnimeActions) {
    if (details.tags.isNotEmpty()) parts.Part(PagePart.TAGS) { Tags(details.tags, actions.onTag) }
    if (details.characters.isNotEmpty()) parts.Part(PagePart.CHARACTERS) { PortraitGrid(R.string.page_characters, details.characters) { character, modifier -> Character(character, modifier, actions.onPerson) } }
    if (details.related.isNotEmpty()) parts.Part(PagePart.RELATED) {
        // Deux ou trois affiches laisseraient la grille presque vide
        if (details.related.size <= FEW_RELATED) Titled(R.string.page_related) { details.related.forEach { RelatedRow(it) { actions.onAnime(it.id) } } }
        else PortraitGrid(R.string.page_related, details.related) { anime, modifier -> Related(anime, modifier) { actions.onAnime(anime.id) } }
    }
    if (details.staff.isNotEmpty()) parts.Part(PagePart.STAFF) { Staff(details.staff, actions.onPerson) }
    if (details.scores.isNotEmpty() || details.statuses.isNotEmpty()) parts.Part(if (details.scores.isNotEmpty()) PagePart.SCORES else PagePart.STATUSES) {
        if (details.scores.isNotEmpty()) Titled(R.string.profile_scores) {
            BarColumns(details.scores.map { (score, count) -> BarColumn(score.toString(), count, "${stringResource(R.string.series_score_value, score.toString())} · ${numberText(count)}") }, Caps.PEAK)
            details.mean?.let { Info(R.string.page_mean, stringResource(R.string.percent, it)) }
        }
        if (details.statuses.isNotEmpty()) Titled(R.string.page_statuses) { StatusBars(details.statuses) }
    }
    if (details.reviews.isNotEmpty()) parts.Part(PagePart.REVIEWS) { Titled(R.string.page_reviews) { details.reviews.forEach { ReviewRow(it) { actions.onOpen("https://anilist.co/review/${it.id}") } } } }
}

/** Studios, production et titres. */
@Composable
internal fun Facts(details: AnimeDetails, actions: AnimeActions) {
    if (details.native != null || details.otherTitles.isNotEmpty() || details.studios.isNotEmpty() || details.producers.isNotEmpty()) Titled(R.string.page_info) {
        details.studios.forEach { LinkRow(R.string.person_studio, it) { actions.onPerson(it.kind, it.id) } }
        details.producers.forEach { LinkRow(R.string.page_producers, it) { actions.onPerson(it.kind, it.id) } }
        details.native?.let { Info(R.string.page_native, it) }
        if (details.otherTitles.isNotEmpty()) Info(R.string.page_other_titles, details.otherTitles.joinToString("\n"))
    }
}

@Composable
fun PanelTitle(@StringRes title: Int, modifier: Modifier = Modifier) =
    Text(stringResource(title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.semantics { heading() })

/** Le titre est dans la carte : la fiche a beaucoup de blocs. */
@Composable
fun Titled(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) = Panel {
    PanelTitle(title)
    content()
}

/** Liste repliée : « Voir tout » est à côté du titre, pour ne pas prendre une ligne. */
@Composable
fun <T> Folded(@StringRes title: Int, items: List<T>, few: Int, content: @Composable (List<T>) -> Unit) {
    if (items.size <= few) return Titled(title) { content(items) }
    var all by rememberSaveable { mutableStateOf(false) }
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PanelTitle(title, Modifier.weight(1f))
                PlainButton(onClick = { all = !all }, Modifier.offset(x = 12.dp)) { Text(stringResource(if (all) R.string.page_less else R.string.page_show_all)) }
            }
            content(if (all) items else items.take(few))
        }
    }
}

/** Portraits en grille, deux rangées puis « Voir tout ». Trois colonnes, plus si la largeur le permet. */
@Composable
private fun <T> PortraitGrid(@StringRes title: Int, items: List<T>, cell: @Composable (T, Modifier) -> Unit) = BoxWithConstraints {
    // Les marges de la carte, moins l'écart qui suit la dernière colonne
    val columns = maxOf(3, ((maxWidth - 12.dp) / (CELL + 12.dp)).toInt())
    Folded(title, items, columns * 2) { shown ->
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            shown.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { cell(it, Modifier.weight(1f)) }
                    if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
                }
            }
        }
    }
}

@Composable
private fun Character(character: AnimeCharacter, modifier: Modifier, onPerson: (PersonKind, Int) -> Unit) = Column(modifier.clip(MaterialTheme.shapes.small).opens(character.id) { onPerson(PersonKind.CHARACTER, it) }) {
    Portrait(character.image, CELL_PORTRAIT)
    val small = MaterialTheme.typography.labelSmall
    Text(stringResource(if (character.main) R.string.page_role_main else R.string.page_role_supporting), style = small, color = if (character.main) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
    Text(character.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    character.voice?.let { Text(stringResource(R.string.page_voice, it), style = small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun Related(anime: RelatedAnime, modifier: Modifier, onClick: () -> Unit) = Column(modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick)) {
    Portrait(anime.cover, CELL_PORTRAIT)
    Text(stringResource(anime.relation.label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
    Text(anime.title, style = MaterialTheme.typography.labelMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun RelatedRow(anime: RelatedAnime, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Portrait(anime.cover, Modifier.size(40.dp, 56.dp))
    Column(Modifier.weight(1f)) {
        Text(stringResource(anime.relation.label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Décoratif : le nom est écrit à côté. */
@Composable
fun Portrait(url: String?, modifier: Modifier) = AsyncImage(url, null, modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)

/** Écrits en anglais par AniList. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tags(tags: List<AnimeTag>, onTag: (String) -> Unit) = Folded(R.string.page_tags, tags, FEW_TAGS) { shown ->
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { ChipShape("${tagText(it.name)} · ${stringResource(R.string.percent, it.percent)}", true, null, Role.Button, stringResource(R.string.tag_show)) { onTag(it.name) } }
    }
}

/** Les rôles principaux d'abord. */
@Composable
private fun Staff(staff: List<StaffMember>, onPerson: (PersonKind, Int) -> Unit) {
    val sorted = remember(staff) { staff.sortedBy { member -> ROLES.keys.indexOf(member.role.substringBefore(" (")).let { if (it < 0) ROLES.size else it } } }
    Folded(R.string.page_staff, sorted, FEW_STAFF) { shown -> Column { shown.forEach { Member(it, onPerson) } } }
}

@Composable
private fun Member(member: StaffMember, onPerson: (PersonKind, Int) -> Unit) = Row(Modifier.fillMaxWidth().opens(member.id) { onPerson(PersonKind.STAFF, it) }.heightIn(min = 36.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Text(member.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
    Text(roleText(member.role), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
}

/** Ligne ou carte qui ouvre une fiche, quand AniList dit laquelle. Lue d'un bloc par TalkBack. */
private fun Modifier.opens(id: Int?, onOpen: (Int) -> Unit) =
    if (id == null) semantics(mergeDescendants = true) {} else clickable(role = Role.Button) { onOpen(id) }

/** Le résumé de la critique ; le texte entier est sur AniList. */
@Composable
private fun ReviewRow(review: MediaReview, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        Text(review.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(review.member.ifEmpty { null }, review.score?.let { stringResource(R.string.percent, it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SmallIcon(R.drawable.ic_external, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun LinkRow(@StringRes label: Int?, link: PersonLink, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 36.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    if (label != null) Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    Text(link.name, style = MaterialTheme.typography.labelLarge, textAlign = if (label == null) TextAlign.Start else TextAlign.End, modifier = Modifier.weight(2f))
    Box(Modifier.rotate(-90f)) { SmallIcon(R.drawable.ic_chevron_down, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
fun Info(@StringRes label: Int, value: String) = Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp)) {
    Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    Text(value, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(2f))
}

private val Relation.label
    get() = when (this) {
        Relation.PREQUEL -> R.string.relation_prequel
        Relation.SEQUEL -> R.string.relation_sequel
        Relation.PARENT -> R.string.relation_parent
        Relation.SIDE_STORY -> R.string.relation_side_story
        Relation.SPIN_OFF -> R.string.relation_spin_off
        Relation.ALTERNATIVE -> R.string.relation_alternative
        Relation.SUMMARY -> R.string.relation_summary
    }

/** `null` : œuvre d'origine inconnue, ou trop rare pour être nommée. */
@Composable
fun sourceText(source: String?): String? = when (source) {
    "ORIGINAL" -> R.string.source_original
    "MANGA" -> R.string.source_manga
    "LIGHT_NOVEL" -> R.string.source_light_novel
    "NOVEL" -> R.string.source_novel
    "WEB_NOVEL" -> R.string.source_web_novel
    "VISUAL_NOVEL" -> R.string.source_visual_novel
    "VIDEO_GAME", "GAME" -> R.string.source_game
    else -> null
}?.let { stringResource(it) }

/** Les rôles courants. Les autres restent en anglais, comme AniList les écrit, avec leur précision : « (OP) ». */
@Composable
fun roleText(role: String): String {
    val name = role.substringBefore(" (")
    return stringResource(ROLES[name] ?: return role) + role.removePrefix(name)
}

/** Métiers d'AniList, dans l'ordre où ils sont montrés. Les plus rares restent en anglais. */
private val ROLES = mapOf(
    "Original Creator" to R.string.staff_creator,
    "Original Story" to R.string.staff_creator,
    "Director" to R.string.staff_director,
    "Series Composition" to R.string.staff_composition,
    "Character Design" to R.string.staff_character_design,
    "Music" to R.string.staff_music,
    "Composer" to R.string.staff_music,
    "Character Designer" to R.string.staff_character_design,
    "Voice Actor" to R.string.staff_voice,
    "Chief Director" to R.string.staff_chief_director,
    "Assistant Director" to R.string.staff_assistant_director,
    "Episode Director" to R.string.staff_episode_director,
    "Unit Director" to R.string.staff_episode_director,
    "Storyboard" to R.string.staff_storyboard,
    "Script" to R.string.staff_script,
    "Screenplay" to R.string.staff_script,
    "Screenwriter" to R.string.staff_script,
    "Scriptwriter" to R.string.staff_script,
    "Original Character Design" to R.string.staff_original_design,
    "Mechanical Design" to R.string.staff_mechanical_design,
    "Mecha Design" to R.string.staff_mechanical_design,
    "Prop Design" to R.string.staff_prop_design,
    "Chief Animation Director" to R.string.staff_chief_animation,
    "Animation Director" to R.string.staff_animation_director,
    "Action Animation Director" to R.string.staff_action_animation,
    "Action Director" to R.string.staff_action_animation,
    "Assistant Animation Director" to R.string.staff_assistant_animation,
    "Main Animator" to R.string.staff_main_animator,
    "Key Animation" to R.string.staff_key_animation,
    "Key Animator" to R.string.staff_key_animation,
    "2nd Key Animation" to R.string.staff_second_key,
    "In-Between Animation" to R.string.staff_in_between,
    "Animator" to R.string.staff_animator,
    "Art Director" to R.string.staff_art_director,
    "Art Design" to R.string.staff_art_design,
    "Background Art" to R.string.staff_background_art,
    "Color Design" to R.string.staff_color_design,
    "Color Setting" to R.string.staff_color_design,
    "Director of Photography" to R.string.staff_photography,
    "CG Director" to R.string.staff_cg_director,
    "3D Director" to R.string.staff_cg_director,
    "3DCG Director" to R.string.staff_cg_director,
    "Special Effects" to R.string.staff_special_effects,
    "Editing" to R.string.staff_editing,
    "Sound Director" to R.string.staff_sound_director,
    "Sound Effects" to R.string.staff_sound_effects,
    "Theme Song Performance" to R.string.staff_theme_performance,
    "Theme Song Composition" to R.string.staff_theme_composition,
    "Theme Song Lyrics" to R.string.staff_theme_lyrics,
    "Theme Song Arrangement" to R.string.staff_theme_arrangement,
    "Executive Producer" to R.string.staff_executive_producer,
    "Animation Producer" to R.string.staff_animation_producer,
    "Producer" to R.string.staff_producer,
    "Planning" to R.string.staff_planning,
    "Mangaka" to R.string.staff_mangaka,
    "Writer" to R.string.staff_writer,
    "Author" to R.string.staff_writer,
    "Novelist" to R.string.staff_writer,
    "Illustration" to R.string.staff_illustration,
    "Illustrator" to R.string.staff_illustration,
    "Sub Character Design" to R.string.staff_sub_design,
    "Title Logo Design" to R.string.staff_logo,
    "Layout Design" to R.string.staff_layout,
    "Costume Design" to R.string.staff_costume,
    "Assistant Director of Photography" to R.string.staff_assistant_photography,
    "CG Producer" to R.string.staff_cg_producer,
    "Music Producer" to R.string.staff_music_producer,
    "Production Desk" to R.string.staff_production_desk,
    "Supervisor" to R.string.staff_supervisor,
    "Assistance" to R.string.staff_assistance,
    "Accessory Design" to R.string.staff_prop_design,
    "Animation" to R.string.staff_animator,
)
