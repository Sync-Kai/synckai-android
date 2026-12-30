package app.synckai.android.ui

import app.synckai.android.ui.theme.DAY
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.ColorFilter
import app.synckai.android.ui.theme.NIGHT
import app.synckai.android.ui.theme.Palette
import android.content.Context
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import app.synckai.android.core.kai.Holiday
import app.synckai.android.core.kai.holidayOn
import java.time.LocalDate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

private val EYES = Color(0xFF7FE9FF)

/** Un œil (ou un détail du visage), et l'épaisseur de son trait. */
internal class Eye(data: String, val width: Float = 9.5f, val color: Color = EYES, val filled: Boolean = false) {
    val shape = path(data)
}

private val CHEEKS = Eye("M43,87H47M81,87H85", 6.5f, NIGHT.sakura)

/** Expressions du logo « casque » (kai-pause, kai-repos, kai-ravi, kai-synchro, kai-erreur, et le clin d'œil fait des deux dernières), puis ses humeurs, dans un carré de 128. `around` ne cligne pas. */
internal enum class KaiFace(vararg val eyes: Eye, val around: List<Eye> = emptyList()) {
    ASLEEP(Eye("M41,72H57"), Eye("M71,72H87")),
    AWAKE(Eye("M50,62V78", 12f), Eye("M78,62V78", 12f)),
    WINK(Eye("M50,62V78", 12f), Eye("M72,75Q80.5,54 89,75")),
    HAPPY(Eye("M39,75Q47.5,54 56,75"), Eye("M72,75Q80.5,54 89,75")),
    BUSY(Eye("M59,57V69", 12f), Eye("M86,57V69", 12f)),
    HURT(Eye("M43,60L55,70L43,80"), Eye("M85,60L73,70L85,80")),

    /** La loupe ne cligne pas. */
    SEARCHING(Eye("M50,62V78", 12f), around = listOf(Eye("M87,67A9,9 0,1 1,69 67A9,9 0,1 1,87 67ZM85,75L91,82", 6.5f))),

    /** Trois points de suspension, pris en plein saut l'un après l'autre : traduction, conseil en préparation. */
    THINKING(around = listOf(Eye("M43,77H43.01M64,69H64.01M85,60H85.01", 16f))),

    /** Endormi pour de bon : il est tard. */
    DREAMING(Eye("M41,72H57"), Eye("M71,72H87"), around = listOf(Eye("M99,41H107L99,51H107", 4f, NIGHT.lavender), Eye("M110,20H120L110,32H120", 4.5f, NIGHT.lavender))),

    /** À fond : plusieurs épisodes d'affilée. */
    DRIVEN(Eye("M50,72V80M78,72V80", 12f), Eye("M41,57L57,63M87,57L71,63", 7f)),
    SAD(Eye("M42,74L57,66M71,66L86,74")),
    GRUMPY(Eye("M42,65L57,73M86,65L71,73")),
    MEH(Eye("M42,71H57"), Eye("M78,62V78", 12f)),
    CONTENT(Eye("M50,60V75M78,60V75", 12f), around = listOf(CHEEKS)),
    PARTY(Eye("M39,75Q47.5,54 56,75"), Eye("M72,75Q80.5,54 89,75"), around = listOf(Eye("M12.0,16.0L18.6,18.4L15.5,26.9L8.9,24.5ZM110.0,104.0L116.1,107.5L111.6,115.3L105.5,111.8Z", 2f, NIGHT.butter, filled = true), Eye("M34.0,10.0L40.3,7.0L44.1,15.2L37.8,18.2ZM92.0,116.0L97.4,111.5L103.1,118.4L97.8,122.9Z", 2f, NIGHT.mint, filled = true), Eye("M105.0,14.0L110.7,18.0L105.6,25.4L99.8,21.4ZM10.0,106.0L16.8,104.2L19.1,112.9L12.3,114.7Z", 2f, NIGHT.sakura, filled = true), Eye("M114.0,38.0L120.9,39.2L119.3,48.1L112.4,46.9ZM30.0,116.0L36.8,117.8L34.4,126.5L27.7,124.7Z", 2f, NIGHT.lavender, filled = true))),
    CALM(Eye("M41,67Q49,79 57,67"), Eye("M71,67Q79,79 87,67")),
    STARS(Eye("M48,57Q50,68 60,70Q50,72 48,83Q46,72 36,70Q46,68 48,57ZM80,57Q82,68 92,70Q82,72 80,83Q78,72 68,70Q78,68 80,57Z", 3f, filled = true)),
    PUMPKIN(Eye("M37,78L49,59L60,78ZM68,78L79,59L91,78Z", 5f, Color(0xFFFF9A4D), filled = true)),
    LOVE(Eye("M48,80L39,70A5.5,5.5 0,0 1,48 63A5.5,5.5 0,0 1,57 70ZM80,80L71,70A5.5,5.5 0,0 1,80 63A5.5,5.5 0,0 1,89 70Z", 4f, filled = true)),
}

private const val VIEWPORT = 128f
private val HELMET = path("M106,62V70A36,36 0,0 1,70 106H58A36,36 0,0 1,22 70V66A36,36 0,0 1,58 30H74")
private val PLAY = path("M75,18L93,30L75,42Z")
private val GRADIENT = Brush.linearGradient(0f to Color(0xFFFFB38A), 0.5f to Color(0xFFF58AC4), 1f to Color(0xFF8E7BFF), start = Offset(24f, 26f), end = Offset(106f, 108f))

private val OUTLINE = listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)
private val EDGE = ColorFilter.tint(DAY.muted)

/** Hauteur des yeux : ils se ferment et s'ouvrent autour. */
private const val EYE_LINE = 70f

/** Kai rapetisse d'autant pour laisser la place à son costume. */
private const val ROOM = 0.14f // aussi dans kai_day_*.xml et kai_genre_*.xml

private fun stroke(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.inViewport(draw: DrawScope.() -> Unit) = scale(size.width / VIEWPORT, Offset.Zero, draw)

/** `open` : 1 les yeux ouverts, 0 fermés. `dressed` : 1 costume mis, 0 sans. */
private fun DrawScope.kai(face: KaiFace?, open: Float, costume: Painter?, dressed: Float, visor: Boolean) {
    fun head(draw: DrawScope.() -> Unit) = scale(1f - ROOM * dressed, Offset(size.width / 2, size.height)) { inViewport(draw) }
    head {
        // Sur un fond clair, une visière sombre : ses yeux restent visibles, avec ou sans costume
        if (visor) drawPath(HELMET, NIGHT.ground)
        drawPath(HELMET, GRADIENT, style = stroke(12f))
        drawPath(PLAY, GRADIENT)
        drawPath(PLAY, GRADIENT, style = stroke(5f))
    }
    // Déjà réduit dans son dessin : le chapeau dépasse de la tête, pas du cadre
    if (costume != null && dressed > 0f) with(costume) {
        val shown = dressed.coerceAtMost(1f)
        // Sur un fond clair, un liseré sombre : sans lui, une aile ou une toque blanche disparaît
        if (visor) OUTLINE.forEach { (x, y) -> translate(x * size.width / VIEWPORT, y * size.height / VIEWPORT) { draw(size, shown, EDGE) } }
        draw(size, shown)
    }
    if (face != null) head {
        fun draw(eye: Eye) {
            if (eye.filled) drawPath(eye.shape, eye.color)
            drawPath(eye.shape, eye.color, style = stroke(eye.width))
        }
        face.around.forEach(::draw)
        scale(1f, open, Offset(VIEWPORT / 2, EYE_LINE)) { face.eyes.forEach(::draw) }
    }
}

/** `face` : `null` quand le costume a la sienne. `night` : posé sur un fond sombre, même avec le thème clair. */
@Composable
internal fun Kai(face: KaiFace?, modifier: Modifier = Modifier, costume: Painter? = null, dressed: () -> Float = { if (costume == null) 0f else 1f }, night: Boolean = false, open: () -> Float = { 1f }) =
    Canvas(modifier) { kai(face, open(), costume, dressed(), Palette.light && !night) }

internal const val BLINK_MS = 90

/** Expressions à la suite, et le temps où chacune reste : deux secondes en tout. La première est celle de l'écran de démarrage d'Android. */
private val SCENES get() = listOf(KaiFace.ASLEEP to 250L, KaiFace.AWAKE to 350L, KaiFace.WINK to 400L, KaiFace.HAPPY to 350L)

/** Avec la tenue choisie dans la garde-robe : elle a sa propre expression. */
private val DRESSED = listOf(KaiFace.ASLEEP to 250L, KaiFace.AWAKE to 450L, null to 900L)

/** Un jour de fête, Kai s'habille en se réveillant et garde la pose un peu plus longtemps. */
private fun Holiday.scenes() = listOf(KaiFace.ASLEEP to 250L, KaiFace.AWAKE to 450L, face to 900L)

/**
 * Suite de l'écran de démarrage d'Android (`ic_splash`), au même endroit et à la même taille : Kai se réveille, fait un clin
 * d'œil et sourit pendant que l'application se charge dessous. Un appui passe à la suite. `outfit` : la tenue choisie, qui passe avant celle d'une fête.
 */
@Composable
fun SplashScreen(today: LocalDate = LocalDate.now(), @DrawableRes outfit: Int? = null, onDone: () -> Unit) {
    val holiday = remember { holidayOn(today) }
    val costume = (outfit ?: holiday?.outfit)?.let { painterResource(it) }
    // Les réglages arrivent un instant après l'ouverture, pendant que Kai dort encore
    val chosen by rememberUpdatedState(outfit)
    val dressed = remember { Animatable(0f) }
    val done by rememberUpdatedState(onDone)
    var face by remember { mutableStateOf<KaiFace?>(KaiFace.ASLEEP) }
    val open = remember { Animatable(1f) }
    val size = remember { Animatable(1f) }
    val shown = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay(SCENES.first().second)
        for ((next, duration) in (if (chosen != null) DRESSED else holiday?.scenes() ?: SCENES).drop(1)) {
            if (next != face) {
                open.animateTo(0.1f, tween(BLINK_MS))
                face = next
                if (holiday != null || next == null) launch { dressed.animateTo(1f, spring(Spring.DampingRatioMediumBouncy)) }
                launch {
                    size.animateTo(1.08f, tween(BLINK_MS))
                    size.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                }
                open.animateTo(1f, tween(BLINK_MS))
            }
            delay(duration)
        }
        shown.animateTo(0f, tween(200))
        done()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.background(NIGHT.ground).pointerInput(Unit) { detectTapGestures { done() } },
        Alignment.Center,
    ) {
        Kai(face, Modifier.size(160.dp).graphicsLayer {
            scaleX = size.value
            scaleY = size.value
        }, costume, { dressed.value }, night = true) { open.value }
    }
}

/** Animations coupées dans les réglages d'Android : pas d'écran de démarrage animé. */
fun Context.hasAnimations(): Boolean = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
