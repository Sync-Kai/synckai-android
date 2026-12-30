package app.synckai.android.ui

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import app.synckai.android.core.profile.Tally
import app.synckai.android.core.list.PersonKind
import java.util.Locale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.sync.onMal
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import app.synckai.android.core.list.ScoreFormat
import app.synckai.android.core.profile.HistoryPeriod
import app.synckai.android.core.profile.ProfileStats
import app.synckai.android.core.profile.meanIn
import app.synckai.android.core.profile.syncHistory
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.tracking.Watched
import app.synckai.android.ui.theme.Palette
import kotlin.math.roundToInt
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId

/** Écran « Stats » de l'extension, avec le compte au-dessus. `remaining` : minutes à rattraper de chaque série en cours. */
@Composable
fun ProfileScreen(profiles: List<ServiceProfile>, history: List<Watched>, remaining: List<Int>, today: LocalDate, zone: ZoneId, default: Tracker = Tracker.ANILIST, onAnime: (Int) -> Unit = {}, onPerson: (PersonKind, Int) -> Unit = { _, _ -> }, year: YearActions? = null, wardrobe: WardrobeActions? = null, guess: GuessActions? = null) = Column(
    modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = sideMargin(), vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    val open = profiles.filter { it.account.connected }
    // Le compte choisi dans les réglages à chaque ouverture ; le seul connecté sinon
    var chosen by remember(default) { mutableStateOf(default) }
    val shown = open.find { it.service == chosen } ?: open.firstOrNull()
    ScreenTitle(stringResource(R.string.nav_profile)) {
        if (open.size > 1) Box(Modifier.width(160.dp)) { Segmented(open.map { it.service.short }, open.indexOf(shown)) { chosen = open[it].service } }
    }
    // Le bandeau suit le choix du haut ; sans compte connecté, les deux se proposent
    (shown?.let(::listOf) ?: profiles).forEach { AccountCard(it, signOut = false) }
    if (shown != null) {
        // Compté sur la liste AniList
        if (year != null && shown.service == Tracker.ANILIST) YearCard(today, history, zone, year)
        if (wardrobe != null && shown.service == Tracker.ANILIST) WardrobeCard(wardrobe)
        if (guess != null && shown.service == Tracker.ANILIST) GuessCard(today, guess)
        if (year != null && shown.service == Tracker.ANILIST) SkyCard(year, onAnime)
        HistoryBlock(if (shown.service == Tracker.MAL) history.map { it.onMal() } else history, today, zone)
        // Le temps à rattraper vient de « Mes séries », la liste du compte par défaut
        val left = if (shown == (open.find { it.service == default } ?: open.first())) remaining.filter { it > 0 } else emptyList()
        if (left.isNotEmpty()) Block(R.string.nav_watching) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallIcon(R.drawable.ic_list, null, 16.dp, MaterialTheme.colorScheme.secondary)
                Text(pluralStringResource(R.plurals.series_time_left, left.size, timeText(left.sum()), left.size), style = MaterialTheme.typography.labelLarge)
            }
        }
        shown.state.profile?.let {
            AllTimeDivider(shown.service)
            Tiles(it.stats)
            Blocks(it.stats, onPerson)
            it.favourites?.let { person -> Favourites(person, onAnime, onPerson) }
        }
    }
}

/** « Activité de SyncKai » : ce que l'application a ajouté à la liste. */
@Composable
private fun HistoryBlock(history: List<Watched>, today: LocalDate, zone: ZoneId) = Block(R.string.stats_activity) {
    // 30 jours à chaque ouverture, comme l'extension
    var period by remember { mutableStateOf(HistoryPeriod.MONTH) }
    val shown = remember(history, period, today, zone) { history.syncHistory(period, today, zone) }
    Segmented(listOf(R.string.stats_week, R.string.stats_month, R.string.stats_year, R.string.stats_all).map { stringResource(it) }, period.ordinal) { period = HistoryPeriod.entries[it] }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(pluralStringResource(R.plurals.entry_episodes, shown.episodes, shown.episodes), style = MaterialTheme.typography.headlineSmall)
        if (shown.minutes >= 1) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallIcon(R.drawable.ic_clock, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.series_about, timeText(shown.minutes.roundToInt())), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        shown.since?.let {
            Text(stringResource(R.string.stats_since, it.format(dateFormatter("dMMM"))), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
    }
    if (shown.episodes == 0) {
        Column(
            Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small).padding(12.dp),
            Arrangement.spacedBy(4.dp),
            Alignment.CenterHorizontally,
        ) {
            SmallIcon(R.drawable.ic_chart, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    } else {
        val label = formatter(if (period == HistoryPeriod.WEEK) "EEE" else if (shown.byDay) "d MMM" else if (shown.bars.size > MAX_LABELS) "MMM yy" else "MMM")
        val spoken = formatter(if (shown.byDay) "d MMMM" else "LLLL yyyy")
        BarColumns(shown.bars.map { bar -> BarColumn(bar.start.format(label), bar.episodes, bar.start.format(spoken) + ", " + pluralStringResource(R.plurals.entry_episodes, bar.episodes, bar.episodes)) }, Caps.PEAK)
    }
}

/** « ── Depuis le début · AniList ── ». */
@Composable
private fun AllTimeDivider(service: Tracker) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    TrackerLogo(service, 16.dp)
    Text(stringResource(R.string.stats_all_time) + " · ${service.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.semantics { heading() })
    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun Tiles(stats: ProfileStats) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
    val tiles = listOf<Pair<Number, Int>>(stats.animes to R.string.profile_animes, stats.episodes to R.string.profile_episodes, stats.days to R.string.profile_days)
    tiles.forEach { (value, label) ->
        Tile(numberText(value), stringResource(label), Modifier.weight(1f))
    }
}

@Composable
fun Tile(value: String, label: String, modifier: Modifier) = Column(
    modifier.background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small).padding(8.dp).semantics(mergeDescendants = true) {},
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    val style = MaterialTheme.typography.headlineSmall
    // « 1 012 302 » ne tient pas dans un tiers de l'écran d'un téléphone
    Text(value, style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize))
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

/** Les blocs de l'extension, dans son ordre, puis ceux qu'AniList compte de plus. Un bloc vide n'est pas affiché. */
@Composable
internal fun Blocks(stats: ProfileStats, onPerson: (PersonKind, Int) -> Unit) {
    if (stats.statuses.isNotEmpty()) Block(R.string.profile_statuses) { StatusBars(stats.statuses) }
    // MyAnimeList ne donne ni la répartition des notes ni les autres blocs
    val rewatched = stats.rewatched
    if (rewatched != null) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
        val tile = Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small).padding(12.dp)
        stats.mean?.let { Box(tile, Alignment.CenterStart) { MeanScore(it, stats.format) } }
        Box(tile, Alignment.CenterStart) { Text(pluralStringResource(R.plurals.profile_rewatched, rewatched, rewatched), style = MaterialTheme.typography.titleMedium) }
    } else if (stats.mean != null || stats.scores.isNotEmpty()) Block(R.string.profile_scores) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            stats.mean?.let { MeanScore(it, stats.format) }
            if (stats.scores.isNotEmpty()) Box(Modifier.weight(1f)) { BarColumns(stats.scores.columns(), Caps.NONE) }
        }
        stats.deviation?.let { Text(stringResource(R.string.profile_deviation, numberText(meanIn(stats.format, it).value)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    val rated: @Composable (Tally, String) -> Bar = { tally, name -> Bar(name, tally.count, mean = tally.mean?.let { numberText(meanIn(stats.format, it).value) }) }
    if (stats.genres.isNotEmpty()) Block(R.string.profile_genres) { BarRows(stats.genres.map { rated(it, genreText(it.name)) }) }
    if (stats.tags.isNotEmpty()) Block(R.string.page_tags) { BarRows(stats.tags.map { rated(it, tagText(it.name)) }) }
    if (stats.formats.isNotEmpty()) Block(R.string.profile_formats) {
        BarRows(stats.formats.map { Bar(formatText(it.name), it.count) })
    }
    if (stats.studios.isNotEmpty()) Block(R.string.profile_studios) { BarRows(stats.studios.linked(onPerson)) }
    if (stats.voices.isNotEmpty()) Block(R.string.profile_voices) { BarRows(stats.voices.linked(onPerson)) }
    if (stats.staff.isNotEmpty()) Block(R.string.page_staff) { BarRows(stats.staff.linked(onPerson)) }
    if (stats.lengths.isNotEmpty()) Block(R.string.profile_lengths) { BarRows(stats.lengths.map { Bar(it.name.replace('-', '–'), it.count) }) }
    if (stats.countries.isNotEmpty()) Block(R.string.profile_countries) {
        val locale = LocalConfiguration.current.locales[0]
        BarRows(stats.countries.map { Bar(Locale.Builder().setRegion(it.name).build().getDisplayCountry(locale), it.count) })
    }
    if (stats.decades.isNotEmpty()) Block(R.string.profile_decades) { BarColumns(stats.decades.columns(), Caps.ALL) }
    if (stats.started.isNotEmpty()) Block(R.string.profile_started) { BarColumns(stats.started.columns(), if (stats.started.size > MAX_LABELS) Caps.PEAK else Caps.ALL) }
}

private fun List<Tally>.linked(onPerson: (PersonKind, Int) -> Unit) = map { tally -> Bar(tally.name, tally.count, onClick = tally.link?.let { { onPerson(it.kind, it.id) } }) }

@Composable
internal fun StatusBars(statuses: Map<ListStatus, Int>) = BarRows(statuses.map { (status, count) -> Bar(stringResource(status.label), count, status.color) })

@Composable
private fun Block(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    SectionTitle(stringResource(title))
    Panel(content = content)
}

@Composable
private fun MeanScore(mean: Double, format: ScoreFormat) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    val shown = meanIn(format, mean)
    Text("${numberText(shown.value)} / ${shown.max}", style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.profile_mean), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** `color` : ton d'un statut, rappelé par un point devant son nom. `mean` : note moyenne déjà écrite ; `onClick` : ouvre sa fiche. */
private class Bar(val label: String, val count: Int, val color: Color? = null, val mean: String? = null, val onClick: (() -> Unit)? = null)

/** Les colonnes gardent la même largeur d'une ligne à l'autre : les barres se comparent. TalkBack lit le nom et le nombre. */
@Composable
private fun BarRows(bars: List<Bar>) = Column(verticalArrangement = Arrangement.spacedBy(if (bars.any { it.onClick != null }) 0.dp else 8.dp)) {
    // Les lignes à toucher ont déjà la hauteur du doigt
    val max = bars.maxOf { it.count }.coerceAtLeast(1)
    val rated = bars.any { it.mean != null }
    bars.forEach { bar ->
        val press = bar.onClick?.let { Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = it).heightIn(min = 40.dp) } ?: Modifier.semantics(mergeDescendants = true) {}
        Row(Modifier.fillMaxWidth().then(press), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(0.38f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                bar.color?.let { Box(Modifier.size(8.dp).background(it, CircleShape)) }
                Text(bar.label, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.weight(0.38f)) {
                Box(Modifier.fillMaxWidth((bar.count.toFloat() / max).coerceIn(0.02f, 1f)).height(8.dp).background(bar.color ?: MaterialTheme.colorScheme.secondary, CircleShape))
            }
            Text(numberText(bar.count), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.weight(0.14f))
            if (rated) Row(Modifier.weight(0.16f), Arrangement.spacedBy(2.dp, Alignment.End), Alignment.CenterVertically) {
                if (bar.mean != null) {
                    Icon(painterResource(R.drawable.ic_star), contentDescription = stringResource(R.string.profile_mean), tint = Palette.Butter, modifier = Modifier.size(10.dp))
                    Text(bar.mean, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

/** Nombre écrit au-dessus : toutes les colonnes, la plus haute, ou aucune. */
enum class Caps { NONE, PEAK, ALL }

/** `spoken` : ce que TalkBack lit. */
class BarColumn(val label: String, val count: Int, val spoken: String)

/** Au-delà, seules les deux extrémités ont leur libellé. */
private const val MAX_LABELS = 12

@Composable
private fun Map<Int, Int>.columns(): List<BarColumn> = map { (value, count) -> BarColumn(value.toString(), count, pluralStringResource(R.plurals.profile_anime_count, count, value.toString(), count)) }

/** Note, décennie, jour ou mois. TalkBack saute les colonnes vides. */
@Composable
fun BarColumns(bars: List<BarColumn>, caps: Caps) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp)) {
    val max = bars.maxOf { it.count }.coerceAtLeast(1)
    val peak = bars.indexOfFirst { it.count == max }
    val style = MaterialTheme.typography.labelSmall
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(2.dp), Alignment.Bottom) {
        bars.forEachIndexed { index, bar ->
            Column(
                Modifier.weight(1f).clearAndSetSemantics { if (bar.count > 0) contentDescription = bar.spoken },
                Arrangement.spacedBy(2.dp),
                Alignment.CenterHorizontally,
            ) {
                val color = if (bar.count > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                // Le nombre peut dépasser d'une colonne étroite
                if (bar.count > 0 && (caps == Caps.ALL || (caps == Caps.PEAK && index == peak))) {
                    Text(numberText(bar.count), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true))
                }
                Box(
                    Modifier.widthIn(max = 28.dp).fillMaxWidth().height(if (bar.count > 0) (40.dp * (bar.count.toFloat() / max)).coerceAtLeast(3.dp) else 2.dp)
                        .background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                )
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, if (bars.size > MAX_LABELS) Arrangement.SpaceBetween else Arrangement.spacedBy(2.dp)) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        if (bars.size > MAX_LABELS) listOf(bars.first(), bars.last()).forEach { Text(it.label, style = style, color = muted) }
        else bars.forEach { Text(it.label, style = style, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
    }
}

fun numberText(value: Number): String = NumberFormat.getInstance().format(value)

val ListStatus.label
    get() = when (this) {
        ListStatus.CURRENT -> R.string.nav_watching
        ListStatus.COMPLETED -> R.string.status_completed
        ListStatus.PAUSED -> R.string.status_paused
        ListStatus.DROPPED -> R.string.status_dropped
        ListStatus.PLANNING -> R.string.status_planning
        ListStatus.REPEATING -> R.string.status_repeating
    }

private val ListStatus.color
    get() = when (this) {
        ListStatus.CURRENT, ListStatus.REPEATING -> Palette.Lavender
        ListStatus.COMPLETED -> Palette.Mint
        ListStatus.PAUSED -> Palette.Butter
        ListStatus.DROPPED -> Palette.Danger
        ListStatus.PLANNING -> Palette.Muted
    }

/** Les autres formats (TV, OVA, ONA…) restent tels qu'AniList les nomme, comme dans l'extension. */
@Composable
fun formatText(format: String): String = when (format) {
    "MOVIE" -> stringResource(R.string.format_movie)
    "SPECIAL" -> stringResource(R.string.format_special)
    "TV_SHORT" -> stringResource(R.string.format_tv_short)
    "MUSIC" -> stringResource(R.string.genre_music)
    else -> format
}

/** Les genres absents d'ici (Action, Fantasy, Romance…) s'écrivent pareil en français. */
@Composable
fun genreText(genre: String): String = when (genre) {
    "Action" -> stringResource(R.string.genre_action)
    "Ecchi" -> stringResource(R.string.genre_ecchi)
    "Fantasy" -> stringResource(R.string.genre_fantasy)
    "Mahou Shoujo" -> stringResource(R.string.genre_mahou_shoujo)
    "Mecha" -> stringResource(R.string.genre_mecha)
    "Romance" -> stringResource(R.string.genre_romance)
    "Thriller" -> stringResource(R.string.genre_thriller)
    "Adventure" -> stringResource(R.string.genre_adventure)
    "Comedy" -> stringResource(R.string.genre_comedy)
    "Drama" -> stringResource(R.string.genre_drama)
    "Horror" -> stringResource(R.string.genre_horror)
    "Music" -> stringResource(R.string.genre_music)
    "Mystery" -> stringResource(R.string.genre_mystery)
    "Psychological" -> stringResource(R.string.genre_psychological)
    "Sci-Fi" -> stringResource(R.string.genre_sci_fi)
    "Slice of Life" -> stringResource(R.string.genre_slice_of_life)
    "Sports" -> stringResource(R.string.genre_sports)
    "Supernatural" -> stringResource(R.string.genre_supernatural)
    else -> genre
}
