package app.synckai.android.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.foundation.text.TextAutoSize
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.alpha
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.synckai.android.R
import app.synckai.android.core.model.Platform
import app.synckai.android.core.tracking.Confidence
import app.synckai.android.ui.theme.Palette

/** Ouvre les réglages depuis le haut de chaque section. */
val LocalOpenSettings = staticCompositionLocalOf<(() -> Unit)?> { null }

/** La cloche, dans le haut de chaque section. `unread` : notifications pas encore lues. */
class BellButton(val unread: Int, val onOpen: () -> Unit)

val LocalBell = staticCompositionLocalOf<BellButton?> { null }

/** Une version vient d'arriver, et sa page « Nouveautés » n'a pas été ouverte. */
val LocalFreshNews = staticCompositionLocalOf { false }

/** Dessin de la tenue choisie dans la garde-robe, portée par Kai dans le menu. */
val LocalOutfit = staticCompositionLocalOf<Int?> { null }

/** Plateforme ouverte en premier, choisie dans les réglages. */
val LocalPreferred = staticCompositionLocalOf<Platform?> { null }

private const val MAX_BADGE = 9

/** Nom de l'écran, avec ses actions à droite, puis les réglages. */
@Composable
fun ScreenTitle(text: String, actions: @Composable RowScope.() -> Unit = {}) = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    val refresh = LocalRefresh.current
    val label = stringResource(R.string.series_refresh)
    val style = MaterialTheme.typography.headlineSmall
    Text(text, style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = style.fontSize), modifier = Modifier.weight(1f).padding(end = 4.dp).semantics {
        heading()
        if (refresh != null) customActions = listOf(CustomAccessibilityAction(label) { refresh(); true })
    })
    actions()
    LocalBell.current?.let { bell ->
        val label = stringResource(R.string.bell_title)
        val spoken = if (bell.unread == 0) label else stringResource(R.string.bell_unread, bell.unread)
        Box(contentAlignment = Alignment.TopEnd) {
            RowButton(R.drawable.ic_bell, spoken, true, 48.dp, onClick = bell.onOpen)
            // Le nombre est déjà dans le nom du bouton
            if (bell.unread > 0) Text(
                if (bell.unread > MAX_BADGE) "$MAX_BADGE+" else bell.unread.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(4.dp).clearAndSetSemantics {}.widthIn(min = 16.dp).background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 4.dp),
            )
        }
    }
    LocalOpenSettings.current?.let { open ->
        val settings = stringResource(R.string.settings_title)
        if (LocalFreshNews.current) Box(contentAlignment = Alignment.TopEnd) {
            RowButton(R.drawable.ic_gear, settings + ", " + stringResource(R.string.news_title), true, 48.dp, onClick = open)
            // Discret : rien ne s'ouvre tout seul après une mise à jour
            Box(Modifier.padding(10.dp).size(8.dp).background(Palette.Sakura, CircleShape))
        } else RowButton(R.drawable.ic_gear, settings, true, 48.dp, onClick = open)
    }
}

/** Retour à `parent`, le titre de la page au milieu. */
@Composable
fun BackLine(parent: String, title: String, onBack: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
    val label = stringResource(R.string.settings_back, parent)
    // Le titre d'abord, au milieu ; le retour prend la place qui reste à gauche
    Box(Modifier.weight(1f)) { Row(
        Modifier.heightIn(min = 40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack).clearAndSetSemantics { contentDescription = label }.padding(end = 12.dp),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp).rotate(90f))
        Text(parent, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    } }
    Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 16.sp, lineHeight = 22.sp), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 200.dp).semantics { heading() })
    Spacer(Modifier.weight(1f))
}

/** L'action principale, une seule par écran, avec l'ombre « autocollant » de la charte. */
@Composable
fun PrimaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) = Button(
    onClick = onClick,
    modifier = if (enabled) modifier.drawBehind {
        // Le bouton occupe 40 dp, centrés dans la zone que le doigt peut toucher
        val height = if (size.height > 48.dp.toPx()) size.height else ButtonDefaults.MinHeight.toPx()
        val shift = 2.dp.toPx()
        drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(shift, (size.height - height) / 2 + shift), Size(size.width, height), CornerRadius(height / 2))
    } else modifier,
    enabled = enabled,
    content = content,
)

/** Action secondaire : une seule action pleine (sakura) par écran, les autres sont bordées ou en texte. */
@Composable
fun SecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) = OutlinedButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
    border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    contentPadding = PaddingValues(horizontal = 16.dp),
    content = content,
)

/** Petit bouton d'une ligne : 32 dp, davantage avec de grands textes. */
@Composable
fun SmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    // Sinon Material réserve 48 dp dans la ligne ; Compose étend déjà la zone que le doigt peut toucher
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        SecondaryButton(onClick, modifier.heightIn(min = 32.dp), enabled) { Text(text, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.labelMedium) }
    }

@Composable
fun PlainButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) = TextButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    content = content,
)

/** Les réglages actifs sont lavande : le sakura est réservé à l'action principale. */
@Composable
fun sliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.secondary,
    activeTrackColor = MaterialTheme.colorScheme.secondary,
    activeTickColor = MaterialTheme.colorScheme.onSecondary,
    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
    inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) = Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.titleSmall,
    color = color,
    modifier = modifier.padding(top = 4.dp).semantics { heading() },
)

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** Sans surbrillance, un contour montre où en est un clavier. */
@Composable
internal fun focusBorder(source: InteractionSource): Color {
    val focused by source.collectIsFocusedAsState()
    return if (focused) MaterialTheme.colorScheme.secondary else Color.Transparent
}

/** Le bord avant de la bulle part plus vite que l'arrière : elle s'étire, puis se referme. */
private val AHEAD = tween<Float>(170, easing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f))
private val BEHIND = tween<Float>(380, easing = CubicBezierEasing(0.3f, 0.1f, 0.2f, 1f))

/**
 * Bulle posée sur l'option choisie d'un `Segmented`. À garder au-dessus des écrans quand chacun affiche ses propres onglets :
 * sinon elle naît à sa nouvelle place au lieu d'y glisser.
 */
@Stable
class Bubble(index: Int) {
    private val left = Animatable(index.toFloat())
    private val right = Animatable(index.toFloat())

    /** D'un bord à l'autre, en options. */
    internal val span get() = left.value..right.value

    internal suspend fun slideTo(index: Int) = coroutineScope {
        val onward = index > (left.value + right.value) / 2
        launch { left.animateTo(index.toFloat(), if (onward) BEHIND else AHEAD) }
        launch { right.animateTo(index.toFloat(), if (onward) AHEAD else BEHIND) }
    }

    internal fun DrawScope.draw(count: Int, fill: Color, line: Color) {
        val width = size.width / count
        val border = 1.dp.toPx()
        val at = Offset(left.value * width + border / 2, border / 2)
        val room = Size((right.value - left.value + 1) * width - border, size.height - border)
        drawRoundRect(fill, at, room, CornerRadius(size.height / 2))
        drawRoundRect(line, at, room, CornerRadius(size.height / 2), Stroke(border))
    }
}

/** Choix segmenté : options de même largeur, sélection neutre qui glisse de l'une à l'autre, sans surbrillance au toucher. */
@Composable
fun Segmented(options: List<String>, selected: Int, enabled: Boolean = true, bubble: Bubble = remember { Bubble(selected) }, onSelect: (Int) -> Unit) {
    val fill = MaterialTheme.colorScheme.surfaceVariant
    val line = MaterialTheme.colorScheme.outline
    LaunchedEffect(bubble, selected) { bubble.slideTo(selected) }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background, CircleShape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(2.dp).alpha(if (enabled) 1f else 0.5f)
            .drawBehind { with(bubble) { draw(options.size, fill, line) } }.selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            val on = index == selected
            val source = remember { MutableInteractionSource() }
            val color by animateColorAsState(if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, label = "onglet")
            Box(
                Modifier.weight(1f).heightIn(min = 32.dp).clip(CircleShape).border(1.dp, focusBorder(source), CircleShape)
                    .selectable(on, source, null, enabled, Role.RadioButton) { onSelect(index) },
                Alignment.Center,
            ) { Text(option, style = MaterialTheme.typography.labelMedium, color = color) }
        }
    }
}

/** Un choix parmi d'autres, sélection neutre. `role` : `Checkbox` quand plusieurs vont ensemble. */
@Composable
fun ChoiceChip(text: String, on: Boolean, role: Role = Role.RadioButton, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 36.dp).clip(CircleShape)
        .background(if (on) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
        .border(1.dp, if (on) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant, CircleShape)
        .selectable(on, role = role, onClick = onClick).padding(horizontal = 12.dp),
    Alignment.Center,
) { Text(text, style = MaterialTheme.typography.labelMedium, color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) }

@Composable
fun Pill(text: String, modifier: Modifier = Modifier) = Text(
    text,
    style = MaterialTheme.typography.labelSmall,
    maxLines = 1,
    modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
)

/** Champ d'une ligne, à la hauteur des boutons. */
@Composable
fun CompactField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isError: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    action: ImeAction = ImeAction.Done,
    @DrawableRes icon: Int? = null,
    onDone: (() -> Unit)? = null,
) = BasicTextField(
    value,
    onChange,
    modifier.heightIn(min = 40.dp),
    textStyle = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurface),
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = action),
    // Sans action propre, la touche ferme le clavier
    keyboardActions = KeyboardActions { if (onDone != null) onDone() else defaultKeyboardAction(action) },
    cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
) { field ->
    Box(
        Modifier.background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.small)
            .border(1.dp, if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small).padding(horizontal = 12.dp),
        Alignment.CenterStart,
    ) {
        if (icon != null) SmallIcon(icon, null, 16.dp, MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.padding(start = if (icon == null) 0.dp else 24.dp)) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            field()
        }
    }
}

/** Rien à montrer, ou l'échec d'une lecture (`onRetry`), relancée après une pause d'AniList. */
@Composable
fun StateCard(text: String, onRetry: (() -> Unit)? = null) = Panel {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        if (onRetry == null) SmallIcon(R.drawable.ic_calendar, null, 20.dp, MaterialTheme.colorScheme.secondary) else SmallIcon(R.drawable.ic_alert, null, 20.dp, MaterialTheme.colorScheme.error)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (onRetry != null) {
            RetryAfterBreather(onRetry)
            SecondaryButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
    }
}

/** Décoratif : le nom de la plateforme est toujours écrit à côté. */
@Composable
fun PlatformLogo(platform: Platform, size: Dp = 32.dp) = Image(
    painter = painterResource(
        when (platform) {
            Platform.CRUNCHYROLL -> R.drawable.brand_crunchyroll
            Platform.ADN -> R.drawable.brand_adn
            Platform.NETFLIX -> R.drawable.brand_netflix
            Platform.DISNEY -> R.drawable.brand_disney
            Platform.PRIME -> R.drawable.brand_prime
        },
    ),
    contentDescription = null,
    modifier = Modifier.size(size).clip(RoundedCornerShape(6.dp)),
)

/** L'état est porté par la pastille et le mot, jamais par la couleur seule. */
@Composable
fun ConfidenceBadge(confidence: Confidence) {
    val (label, color) = when (confidence) {
        Confidence.SURE -> R.string.confidence_sure to Palette.Mint
        Confidence.TO_CONFIRM -> R.string.confidence_to_confirm to Palette.Butter
        Confidence.UNKNOWN -> R.string.confidence_unknown to Palette.Butter
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PermissionCard(title: String, text: String, allowed: Boolean, primary: Boolean, onOpen: () -> Unit, onAllow: () -> Unit = onOpen) = Panel {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (allowed) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(Palette.Mint, CircleShape))
            Text(stringResource(R.string.permission_allowed), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            // Pour la retirer ou la vérifier ; deux cartes, deux noms pour un lecteur d'écran
            val open = stringResource(R.string.permission_open)
            SecondaryButton(onClick = onOpen, modifier = Modifier.semantics { contentDescription = "$open, $title" }) { Text(open) }
        }
    } else {
        // Un seul bouton plein par écran : la prochaine autorisation à donner
        val label: @Composable RowScope.() -> Unit = { Text(stringResource(R.string.permission_allow)) }
        if (primary) PrimaryButton(onClick = onAllow, content = label) else SecondaryButton(onClick = onAllow, content = label)
    }
}

/** Boutons d'une rangée qui ouvre une fiche : un appui entre deux, ou sur un bouton grisé, ne l'ouvre pas. */
@Composable
fun RowActions(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Row(modifier.pointerInput(Unit) { detectTapGestures {} }, verticalAlignment = Alignment.CenterVertically, content = content)
