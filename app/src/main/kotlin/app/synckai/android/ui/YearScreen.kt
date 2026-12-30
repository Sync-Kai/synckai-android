package app.synckai.android.ui

import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.PI
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawBehind
import app.synckai.android.core.profile.voice
import app.synckai.android.core.profile.studio
import app.synckai.android.core.profile.YearVoice
import app.synckai.android.core.profile.YearStudio
import app.synckai.android.core.profile.MOST_CAST
import app.synckai.android.core.profile.AnimeCast
import androidx.annotation.PluralsRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.synckai.android.R
import app.synckai.android.core.kai.costumeOf
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.core.profile.YearReview
import app.synckai.android.core.profile.review
import app.synckai.android.core.profile.reviewYear
import app.synckai.android.core.tracking.Watched
import app.synckai.android.ui.theme.NIGHT
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** `load` : toute la liste AniList, `null` en cas d'échec ; `cast` : les voix et les studios de ces séries. `onShare` reçoit l'image de la dernière page. */
class YearActions(val load: suspend () -> List<YearEntry>?, val cast: suspend (List<Int>) -> List<AnimeCast>? = { null }, val onShare: (ImageBitmap) -> Unit)

/** Les ciels du site, du couchant au matin, et l'encre de chacun. */
private enum class Sky(val top: Color, val middle: Color, val bottom: Color, val ink: Color) {
    SUNSET(Color(0xFFFFE3B8), Color(0xFFFFC4A3), Color(0xFFF08FAB), Color(0xFF4A1836)),
    DUSK(Color(0xFFFFD0C4), Color(0xFFF3B0CF), Color(0xFFBFA2EC), Color(0xFF43174A)),
    NIGHT(Color(0xFFCDBDF6), Color(0xFF9CAAF0), Color(0xFF6488DA), Color(0xFF1D1A4D)),
    DAWN(Color(0xFFC9D6F7), Color(0xFFC4E4EE), Color(0xFFA5DCD0), Color(0xFF123A4A)),
    MORNING(Color(0xFFD6EEF0), Color(0xFFFBEECB), Color(0xFFFFD08F), Color(0xFF4A2F14)),
}

private class YearPage(val sky: Sky, val content: @Composable ColumnScope.() -> Unit)

private val WHITE = Color.White.copy(alpha = 0.55f)
private const val DAY = 24 * 60
private const val COVERS = 4
private const val ROLES = 6
private const val RAYS = 72

/** Les voix ne doivent pas faire attendre le bilan. */
private const val CAST_WAIT_MS = 10_000L

/** Entrée du bilan dans le profil. La liste n'est lue qu'à l'ouverture. */
@Composable
fun YearCard(today: LocalDate, history: List<Watched>, zone: ZoneId, actions: YearActions, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val year = reviewYear(today)
    val sky = Sky.SUNSET
    MemoryTile(stringResource(R.string.year_title), stringResource(R.string.year_open, year.toString()), Brush.horizontalGradient(listOf(sky.top, sky.middle, sky.bottom)), sky.ink, modifier) { open = true }
    if (open) YearDialog(year, history, zone, actions) { open = false }
}

/** Petite entrée colorée du profil. */
@Composable
internal fun MemoryTile(title: String, text: String, sky: Brush, ink: Color, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.clip(MaterialTheme.shapes.medium).background(sky).clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(12.dp),
    Arrangement.Center,
) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = ink)
    Text(text, style = MaterialTheme.typography.bodySmall, color = ink)
}

@Composable
private fun YearDialog(year: Int, history: List<Watched>, zone: ZoneId, actions: YearActions, onClose: () -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    // Le ciel est clair, quel que soit le thème
    PageBars(light = true)
    var attempt by remember { mutableIntStateOf(0) }
    var review by remember { mutableStateOf<YearReview?>(null) }
    var casts by remember { mutableStateOf<List<AnimeCast>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        failed = false
        val read = actions.load()?.review(year, history, zone)
        // Avant d'ouvrir : une page qui s'ajoute déplacerait celle qu'on lit
        read?.best?.take(MOST_CAST)?.map { it.id }?.takeIf { it.isNotEmpty() }?.let { ids -> casts = withTimeoutOrNull(CAST_WAIT_MS) { actions.cast(ids) }.orEmpty() }
        review = read
        failed = review == null
    }
    YearPages(year, review, failed, { attempt++ }, actions.onShare, casts, onClose)
}

/** Une page se feuillette du doigt ou avec les boutons. `review` : `null` pendant la lecture. */
@Composable
internal fun YearPages(year: Int, review: YearReview?, failed: Boolean, onRetry: () -> Unit, onShare: (ImageBitmap) -> Unit, casts: List<AnimeCast> = emptyList(), onClose: () -> Unit) {
    val voice = remember(review, casts) { review?.voice(casts) }
    val studio = remember(review, casts) { review?.studio(casts) }
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val pages = when {
        review == null -> listOf(YearPage(Sky.SUNSET) { Waiting(failed, onRetry) })
        review.series == 0 -> listOf(YearPage(Sky.SUNSET) { NoSeries(year) })
        else -> buildList {
            add(YearPage(Sky.SUNSET) { Count(review) })
            if (review.genres.isNotEmpty()) add(YearPage(Sky.DUSK) { Genres(review) })
            review.best.first().takeIf { it.score > 0 }?.let { add(YearPage(Sky.NIGHT) { Best(it) }) }
            voice?.let {
                add(YearPage(Sky.DAWN) { Voice(it, review.series) })
                if (it.roles.size > 1) add(YearPage(Sky.DAWN) { Roles(it) })
            }
            studio?.let { add(YearPage(Sky.MORNING) { Studio(it, review.series) }) }
            add(YearPage(Sky.MORNING) { Summary(review, voice, studio) })
        }
    }
    // Deux états : relu après une rotation, le bilan n'a d'abord qu'une page, qui ferait oublier celle où on était
    val pager = if (review == null) rememberPagerState { 1 } else rememberPagerState { pages.size }
    val sky = pages[pager.currentPage.coerceAtMost(pages.lastIndex)].sky
    val last = pager.currentPage >= pages.lastIndex
    Box(Modifier.fillMaxSize().background(sky.bottom)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { index ->
            val page = pages[index].sky
            // La dernière page est aussi l'image à partager, sans les boutons posés dessus
            val shared = if (index == pages.lastIndex) Modifier.drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            } else Modifier
            CompositionLocalProvider(LocalContentColor provides page.ink) {
                Box(Modifier.fillMaxSize().then(shared).background(Brush.verticalGradient(0f to page.top, 0.48f to page.middle, 1f to page.bottom)), Alignment.TopCenter) {
                    Column(
                        Modifier.widthIn(max = 480.dp).fillMaxWidth().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 72.dp, bottom = 96.dp),
                        Arrangement.spacedBy(20.dp),
                        content = pages[index].content,
                    )
                }
            }
        }
        Column(Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxWidth().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.End) {
            if (pages.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pages.indices.forEach { Spacer(Modifier.weight(1f).height(5.dp).background(sky.ink.copy(alpha = if (it <= pager.currentPage) 1f else 0.25f), CircleShape)) }
            }
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), Alignment.Center) { SmallIcon(R.drawable.ic_close, stringResource(R.string.page_close), 20.dp, sky.ink) }
        }
        if (pages.size > 1) Row(Modifier.align(Alignment.BottomCenter).widthIn(max = 480.dp).fillMaxWidth().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(12.dp)) {
            if (pager.currentPage > 0) SkyButton(stringResource(R.string.year_back), WHITE, sky.ink) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }
            Spacer(Modifier.weight(1f))
            if (last) SkyButton(stringResource(R.string.year_share), sky.ink, Color.White) { scope.launch { onShare(layer.toImageBitmap()) } }
            else SkyButton(stringResource(R.string.year_next), sky.ink, Color.White) { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
        }
    }
}

@Composable
private fun SkyButton(text: String, background: Color, ink: Color, onClick: () -> Unit) =
    Button(onClick, Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = ink)) { Text(text, style = MaterialTheme.typography.labelLarge) }

@Composable
private fun big(size: Int): TextStyle = MaterialTheme.typography.headlineSmall.copy(fontSize = size.sp, lineHeight = (size * 1.1f).sp)

@Composable
private fun Title(text: String) = Text(text, style = big(34), modifier = Modifier.semantics { heading() })

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

@Composable
private fun ColumnScope.Waiting(failed: Boolean, onRetry: () -> Unit) {
    Title(stringResource(R.string.year_title))
    val label = stringResource(R.string.profile_loading)
    BlinkingKai(if (failed) KaiFace.HURT else KaiFace.BUSY, Modifier.align(Alignment.CenterHorizontally).padding(top = 48.dp).size(160.dp).dark().semantics { if (!failed) contentDescription = label })
    if (failed) {
        Body(stringResource(R.string.profile_failed, Tracker.ANILIST.label))
        RetryAfterBreather(onRetry)
        SkyButton(stringResource(R.string.action_retry), Sky.SUNSET.ink, Color.White, onRetry)
    }
}

@Composable
private fun ColumnScope.NoSeries(year: Int) {
    Title(stringResource(R.string.year_title))
    BlinkingKai(KaiFace.MEH, Modifier.align(Alignment.CenterHorizontally).padding(top = 48.dp).size(160.dp).dark())
    Body(stringResource(R.string.year_empty, year.toString()))
}

/** Les yeux de Kai sont faits pour un fond sombre. */
private fun Modifier.dark() = background(NIGHT.ground, RoundedCornerShape(36.dp)).padding(20.dp)

@Composable
private fun ColumnScope.Count(review: YearReview) {
    Text("${stringResource(R.string.year_title)} · ${review.year}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    val (count, label) = figure(review.series, R.plurals.year_series)
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(count, style = big(120), maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 40.sp, maxFontSize = 120.sp))
        Text(label, style = big(40))
    }
    if (review.minutes > 0) Body(stringResource(R.string.year_time, pluralStringResource(R.plurals.entry_episodes, review.episodes, review.episodes), spentText(review.minutes)))
    review.bigDay?.let { Body(stringResource(R.string.year_big_day, pluralStringResource(R.plurals.entry_episodes, it.episodes, it.episodes), it.date.format(dateFormatter("EEEEdMMMM")))) }
    BlinkingKai(KaiFace.HAPPY, Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp).size(148.dp).dark())
}

@Composable
private fun ColumnScope.Genres(review: YearReview) {
    val top = review.genres.first()
    Title(stringResource(R.string.year_genre, genreText(top.genre)))
    costumeOf(listOf(top.genre))?.let { DressedKai(it, Modifier.align(Alignment.CenterHorizontally).size(180.dp).dark()) }
    review.genres.forEach {
        Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                Text(genreText(it.genre), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(pluralStringResource(R.plurals.year_genre_count, it.series, it.series), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.fillMaxWidth(it.series / top.series.toFloat()).height(18.dp).background(LocalContentColor.current, CircleShape))
        }
    }
}

@Composable
private fun ColumnScope.Best(anime: YearEntry) {
    Title(stringResource(R.string.year_best))
    AsyncImage(fadingIn(anime.cover), null, Modifier.align(Alignment.CenterHorizontally).width(220.dp).aspectRatio(0.7f).clip(RoundedCornerShape(16.dp)).background(WHITE), contentScale = ContentScale.Crop)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(anime.title, style = MaterialTheme.typography.titleLarge)
        Body(stringResource(R.string.year_score, numberText(anime.score)))
    }
}

/** « 6 / 42 » en grand, et ce que ça compte. */
@Composable
private fun Share(count: Int, total: Int, label: String) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Text("${numberText(count)} / ${numberText(total)}", style = big(56), maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 56.sp))
    Text(label, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun ColumnScope.Voice(voice: YearVoice, series: Int) {
    Title(stringResource(R.string.year_voice, voice.name))
    val ink = LocalContentColor.current
    Box(Modifier.align(Alignment.CenterHorizontally).size(260.dp).drawBehind {
        // L'onde de la voix, tout autour du portrait
        repeat(RAYS) { ray ->
            val angle = 2 * PI * ray / RAYS
            val from = size.minDimension * 0.38f
            val to = from + size.minDimension * (0.03f + 0.085f * abs(sin(ray * 0.61) * cos(ray * 0.23 + 0.6)).toFloat())
            val way = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            drawLine(ink, center + way * from, center + way * to, 4.dp.toPx(), StrokeCap.Round)
        }
    }, Alignment.Center) {
        AsyncImage(fadingIn(voice.picture), null, Modifier.size(180.dp).clip(CircleShape).background(WHITE), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
    }
    Share(voice.series, series, stringResource(R.string.year_voice_series))
    val (tied, behind) = voice.next.partition { it.second == voice.series }
    if (tied.isNotEmpty()) Body(stringResource(R.string.year_voice_tie, tied.joinToString(" · ") { it.first }))
    if (behind.isNotEmpty()) Body(stringResource(R.string.year_voice_next, behind.map { (name, count) -> "$name, " + pluralStringResource(R.plurals.year_genre_count, count, count) }.joinToString(" · ")))
}

@Composable
private fun ColumnScope.Roles(voice: YearVoice) {
    Title(stringResource(R.string.year_roles))
    voice.roles.take(ROLES).chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { role ->
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(2.dp)) {
                    AsyncImage(fadingIn(role.picture), null, Modifier.fillMaxWidth().aspectRatio(0.7f).clip(RoundedCornerShape(12.dp)).background(WHITE), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
                    Text(role.character, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    Text(role.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ColumnScope.Studio(studio: YearStudio, series: Int) {
    Title(stringResource(R.string.year_studio, studio.name))
    Row(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 12.dp), Arrangement.spacedBy((-24).dp)) {
        val shown = studio.series.take(COVERS)
        shown.forEachIndexed { index, anime ->
            AsyncImage(fadingIn(anime.cover), anime.title, Modifier.weight(1f, fill = false).widthIn(max = 124.dp).rotate((index - (shown.size - 1) / 2f) * 5).aspectRatio(0.7f).clip(RoundedCornerShape(12.dp)).background(WHITE), contentScale = ContentScale.Crop)
        }
    }
    Share(studio.series.size, series, stringResource(R.string.year_studio_series))
    val mine = studio.mean
    val others = studio.others
    if (mine != null && others != null) listOf(stringResource(R.string.year_studio_mean, studio.name) to mine, stringResource(R.string.year_studio_others) to others).forEach { (label, mean) ->
        Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(numberText(Math.round(mean * 10) / 10.0), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.fillMaxWidth((mean / 10).toFloat().coerceIn(0f, 1f)).height(18.dp).background(LocalContentColor.current, CircleShape))
        }
    }
}

@Composable
private fun ColumnScope.Summary(review: YearReview, voice: YearVoice?, studio: YearStudio?) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Kai(KaiFace.HAPPY, Modifier.size(40.dp).background(NIGHT.ground, RoundedCornerShape(10.dp)).padding(5.dp), night = true)
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        Text(review.year.toString(), style = big(28))
    }
    Title(stringResource(R.string.year_mine))
    val figures = listOfNotNull(
        figure(review.series, R.plurals.year_series),
        review.episodes.takeIf { it > 0 }?.let { figure(it, R.plurals.entry_episodes) },
        review.minutes.takeIf { it > 0 }?.let { spentText(it) to stringResource(R.string.year_watching) },
        review.mean?.let { numberText(Math.round(it * 10) / 10.0) to stringResource(R.string.profile_mean) },
    )
    figures.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { (value, label) ->
                Column(Modifier.weight(1f).background(WHITE, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 14.dp).semantics(mergeDescendants = true) {}) {
                    Text(value, style = big(28), maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 28.sp))
                    Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    val stars = listOfNotNull(voice?.let { R.string.year_my_voice to it.name }, studio?.let { R.string.year_my_studio to it.name })
    if (stars.isNotEmpty()) Column(Modifier.fillMaxWidth().background(WHITE, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(8.dp)) {
        stars.forEach { (label, name) ->
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        review.best.take(COVERS).forEach { AsyncImage(fadingIn(it.cover), it.title, Modifier.weight(1f, fill = false).widthIn(max = 110.dp).aspectRatio(0.7f).clip(RoundedCornerShape(10.dp)).background(WHITE), contentScale = ContentScale.Crop) }
    }
}

/** « 43 » et « séries terminées » : le nombre s'écrit en grand. Il ouvre la phrase dans toutes les langues. */
@Composable
private fun figure(count: Int, @PluralsRes plural: Int): Pair<String, String> = numberText(count) to pluralStringResource(plural, count, count).removePrefix("$count").trim()

/** « 8 j 3 h » à partir de deux jours. */
@Composable
private fun spentText(minutes: Int): String =
    if (minutes < 2 * DAY) timeText(minutes) else stringResource(R.string.delay_days, minutes / DAY) + " " + stringResource(R.string.time_hours, (minutes % DAY / 60).toString())
