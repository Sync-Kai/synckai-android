package app.synckai.android.ui

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Sky
import app.synckai.android.core.list.SkyCard
import app.synckai.android.core.list.SkyTime
import app.synckai.android.core.list.WidgetPlan
import app.synckai.android.core.list.skyCards
import app.synckai.android.core.list.skyPlace
import app.synckai.android.core.list.spread
import app.synckai.android.ui.theme.NIGHT
import app.synckai.android.ui.theme.nunito
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val HOUR_MS = 3_600_000L
private const val MINUTE_MS = 60_000L

/** Au-dessous, la scène est l'aperçu des réglages : sans les heures. */
private const val FULL_HEIGHT = 300

/** Dans le noir, une encre pâle éblouirait. */
private val NIGHT_INK = Color(0xFF8F7FAE)
private val DAWN_INK = Color(0xFF1A0F1C)
private val DAY_SKY = Brush.verticalGradient(0f to Color(0xFF1D2A52), 0.52f to Color(0xFF3C4A86), 0.84f to Color(0xFF7A6FAE))
private val DAWN_SKY = Brush.verticalGradient(0f to Color(0xFFC79BE6), 0.4f to Color(0xFFFF9FB0), 0.7f to Color(0xFFFFC58F), 0.85f to Color(0xFFFFE9B8))
private val DAWN_GROUND = Color(0xFF2A1730)

/** À partir de là, le ciel est assez clair pour une encre sombre. */
private const val CLEAR = 0.6f

/** Ce que l'écran de veille montre à un instant donné. `place` : celle de Kai sur l'arc ; `icon` : devant `caption`. */
internal class Bedside(val sky: Sky, val place: Float, val cards: List<SkyCard>, val clock: String, val caption: String, @param:DrawableRes val icon: Int? = null)

/** `half` : avec « PM », sur un téléphone réglé sur 12 heures. */
private fun Context.clock(at: Long, zone: ZoneId, half: Boolean = false): String {
    val pattern = if (DateFormat.is24HourFormat(this)) "H:mm" else if (half) "h:mm a" else "h:mm"
    return Instant.ofEpochMilli(at).atZone(zone).format(DateTimeFormatter.ofPattern(pattern, resources.configuration.locales[0]))
}

/** « 2 h 50 min » : arrondi à la minute, au moins une. */
private fun Context.waitText(ms: Long): String {
    val minutes = (ms / MINUTE_MS).coerceAtLeast(1)
    val rest = getString(R.string.delay_minutes, minutes % 60)
    return if (minutes < 60) rest else listOfNotNull(getString(R.string.delay_hours, minutes / 60), rest.takeIf { minutes % 60 > 0 }).joinToString(" ")
}

/** `plan` : `null` tant que rien n'a été lu ; `alarm` : le prochain réveil du téléphone. */
internal fun Context.bedside(sky: Sky, plan: WidgetPlan?, connected: Boolean, alarm: Long?, now: Long, zone: ZoneId): Bedside {
    val cards = plan?.skyCards(now, zone).orEmpty()
    val next = plan?.next
    val wake = alarm?.takeIf { it - now in 0 until 24 * HOUR_MS }
    val (caption, icon) = when {
        sky.time != SkyTime.DAY -> wake?.let { DateFormat.getTimeFormat(this).format(Date(it)) }.orEmpty() to R.drawable.ic_clock.takeIf { wake != null }
        !connected -> getString(R.string.widget_connect) to null
        plan == null -> "" to null
        next != null && cards.any { it.card == next } -> getString(R.string.bedside_next, next.series.title, next.episode, waitText(next.at - now)) to null
        else -> nextText(this, next, now, zone) to null
    }
    return Bedside(sky, skyPlace(now, zone), cards, clock(now, zone), caption, icon)
}

/** L'heure au milieu, les épisodes du jour sur l'arc du ciel, et Kai qui y fait le soleil ; la nuit, il dort dans le noir. `shift` : déplace le dessin de quelques points, pour ménager l'écran. */
@Composable
internal fun BedsideScene(shown: Bedside, zone: ZoneId, modifier: Modifier = Modifier, shift: Offset = Offset.Zero) = BoxWithConstraints(modifier.background(Color.Black)) {
    val (w, h) = maxWidth.value to maxHeight.value
    val full = h >= FULL_HEIGHT
    val night = shown.sky.time == SkyTime.NIGHT
    val dawn = shown.sky.time == SkyTime.DAWN
    val light by animateFloatAsState(shown.sky.light, tween(2_000), label = "light")
    val base = h * if (w > h) 0.846f else 0.66f
    val rx = w * 0.39f
    val ry = minOf(base * 0.745f, rx * 1.1f)
    val cover = maxOf(rx * 0.18f, if (full) 40f else 26f)
    val kai = cover * 1.5f
    fun arc(place: Float) = Offset(w / 2 - rx * cos(PI.toFloat() * place), base - ry * sin(PI.toFloat() * place))
    fun Modifier.at(x: Float, y: Float) = offset((x + shift.x).dp, (y + shift.y).dp)
    val dark = !dawn || shown.sky.light < CLEAR
    val ink = if (night) NIGHT_INK else if (dark) NIGHT.ink else DAWN_INK

    if (!night) Box(Modifier.fillMaxSize().alpha(light)) {
        Box(Modifier.fillMaxSize().background(if (dawn) DAWN_SKY else DAY_SKY))
        val sun = if (dawn) 0f else shown.place
        Canvas(Modifier.fillMaxSize()) {
            fun line(from: Float, to: Float) = Path().apply {
                for (i in 0..STEPS) arc(from + (to - from) * i / STEPS).let { if (i == 0) moveTo(it.x.dp.toPx(), it.y.dp.toPx()) else lineTo(it.x.dp.toPx(), it.y.dp.toPx()) }
            }
            translate(shift.x.dp.toPx(), shift.y.dp.toPx()) {
                drawPath(line(sun, 1f), ink.copy(alpha = 0.45f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 8.dp.toPx()))))
                if (sun > 0) drawPath(line(0f, sun), NIGHT.butter, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        val places = shown.cards.map { it.place }.spread((cover + 6) / (PI.toFloat() * (rx + ry) / 2), 1f)
        shown.cards.forEachIndexed { i, (card) ->
            val spot = arc(places[i])
            val tall = cover * 1.45f
            val shape = RoundedCornerShape((cover / 5).dp)
            // Ce qui est sorti s'allume
            AsyncImage(
                card.series.cover, null,
                Modifier.at(spot.x - cover / 2, spot.y - tall / 2).size(cover.dp, tall.dp).border(2.dp, if (card.out) NIGHT.butter else Color.Transparent, shape).padding(if (card.out) 2.dp else 0.dp).clip(shape).background(NIGHT.raised).alpha(if (card.out) 1f else 0.5f),
                contentScale = ContentScale.Crop,
            )
            // Sans leurs heures, trop d'affiches se toucheraient
            if (full && shown.cards.size <= FEW) Box(Modifier.at(spot.x - HOUR_WIDTH / 2, spot.y - tall / 2 - 24).size(HOUR_WIDTH.dp, 22.dp), Alignment.BottomCenter) { SkyText(LocalContext.current.clock(card.at, zone, half = true), 15.dp, ink) }
        }
    }
    val spot = when {
        night -> Offset(w * 0.87f, base - kai * 0.38f)
        dawn -> Offset(w * 0.5f - rx, base - kai * 0.3f)
        else -> arc(shown.place)
    }
    Box(Modifier.at(spot.x - kai / 2, spot.y - kai / 2).size(kai.dp).alpha(if (night) 0.6f else 1f).then(if (night || dawn && dark) Modifier else Modifier.border(2.dp, NIGHT.butter, CircleShape).background(Color(0xFF1B1534), CircleShape)), Alignment.Center) {
        Kai(if (night) KaiFace.DREAMING else if (!dawn) KaiFace.CONTENT else if (dark) KaiFace.ASLEEP else KaiFace.WINK, Modifier.size((kai * 0.86f).dp), night = true)
    }
    // Le sol passe devant ce qui se lève
    Box(Modifier.offset(y = base.dp).fillMaxWidth().height((h - base).dp).background(if (dawn) DAWN_GROUND.copy(alpha = light) else if (night) Color.Black else NIGHT.ground))
    val clock = minOf(rx * 0.4f, ry * 0.5f)
    Box(Modifier.at(0f, base - ry * 0.42f - clock * 0.75f).fillMaxWidth().height((clock * 1.5f).dp), Alignment.Center) { SkyText(shown.clock, clock.dp, ink) }
    Row(
        Modifier.at(0f, base).fillMaxWidth().height(if (w > h) (h - base).dp else 96.dp).padding(horizontal = 16.dp),
        Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        val color = if (night) NIGHT_INK else NIGHT.ink
        shown.icon?.let { SmallIcon(it, null, if (full) 20.dp else 14.dp, color) }
        SkyText(shown.caption, if (full) 18.dp else 12.dp, color, if (w > h && !full) 1 else 2)
    }
}

private const val STEPS = 32
private const val FEW = 5
private const val HOUR_WIDTH = 72f

/** La taille ne suit pas celle des textes du téléphone : l'heure est déjà aussi grande que l'écran le permet. */
@Composable
private fun SkyText(text: String, size: Dp, color: Color, lines: Int = 1) {
    val height = with(LocalDensity.current) { size.toSp() }
    Text(text, color = color, maxLines = lines, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFamily = nunito, fontWeight = FontWeight.ExtraBold, fontSize = height, lineHeight = height * 1.2f, fontFeatureSettings = "tnum", textAlign = TextAlign.Center))
}
