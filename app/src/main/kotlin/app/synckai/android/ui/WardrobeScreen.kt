package app.synckai.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.synckai.android.R
import app.synckai.android.core.kai.Costume
import app.synckai.android.core.list.PartialDate
import app.synckai.android.core.profile.Achievement
import app.synckai.android.core.profile.COLLECTION
import app.synckai.android.core.profile.YearEntry
import app.synckai.android.core.profile.wardrobe
import app.synckai.android.ui.theme.Palette

/** `load` : toute la liste AniList, `null` en cas d'échec. `worn` : tenue portée au démarrage ; `seen` : tenues déjà montrées, `null` avant la première visite. */
class WardrobeActions(val load: suspend () -> List<YearEntry>?, val worn: String?, val seen: Set<String>?, val onWear: (String?) -> Unit, val onSeen: (Set<String>) -> Unit)

@get:DrawableRes
private val Achievement.outfit: Int
    get() = when (this) {
        Achievement.SERIES_1 -> R.drawable.kai_fun_blushing
        Achievement.SERIES_10 -> R.drawable.kai_fun_cheeky
        Achievement.SERIES_50 -> R.drawable.kai_fun_cool
        Achievement.SERIES_200 -> R.drawable.kai_fun_fiery
        Achievement.EPISODES_100 -> R.drawable.kai_fun_hungry
        Achievement.EPISODES_1000 -> R.drawable.kai_fun_wired
        Achievement.EPISODES_5000 -> R.drawable.kai_fun_dizzy
        Achievement.LONG -> R.drawable.kai_fun_evil
        Achievement.HORROR_5 -> R.drawable.kai_fun_scared
        Achievement.COMEDY_20 -> R.drawable.kai_fun_laughing
        Achievement.RATED -> R.drawable.kai_fun_nerdy
        Achievement.HARSH -> R.drawable.kai_fun_suspicious
    }

@Composable
private fun Achievement.label() = stringResource(
    when (this) {
        Achievement.SERIES_1 -> R.string.feat_series_1
        Achievement.SERIES_10 -> R.string.feat_series_10
        Achievement.SERIES_50 -> R.string.feat_series_50
        Achievement.SERIES_200 -> R.string.feat_series_200
        Achievement.EPISODES_100 -> R.string.feat_episodes_100
        Achievement.EPISODES_1000 -> R.string.feat_episodes_1000
        Achievement.EPISODES_5000 -> R.string.feat_episodes_5000
        Achievement.LONG -> R.string.feat_long
        Achievement.HORROR_5 -> R.string.feat_horror
        Achievement.COMEDY_20 -> R.string.feat_comedy
        Achievement.RATED -> R.string.feat_rated
        Achievement.HARSH -> R.string.feat_harsh
    },
)

@Composable
private fun Achievement.text() = when (this) {
    Achievement.SERIES_1 -> stringResource(R.string.feat_first_text)
    Achievement.SERIES_10, Achievement.SERIES_50, Achievement.SERIES_200 -> stringResource(R.string.feat_series_text, numberText(goal))
    Achievement.EPISODES_100, Achievement.EPISODES_1000, Achievement.EPISODES_5000 -> stringResource(R.string.feat_episodes_text, numberText(goal))
    Achievement.LONG -> stringResource(R.string.feat_long_text)
    Achievement.HORROR_5 -> stringResource(R.string.feat_horror_text, numberText(goal))
    Achievement.COMEDY_20 -> stringResource(R.string.feat_comedy_text, numberText(goal))
    Achievement.RATED -> stringResource(R.string.feat_rated_text, numberText(goal))
    Achievement.HARSH -> stringResource(R.string.feat_harsh_text)
}

/** Dessin d'une tenue gardée par son nom. `null` : aucune, ou plus connue. */
@DrawableRes
internal fun outfitNamed(name: String?): Int? = Costume.entries.find { it.name == name }?.outfit ?: Achievement.entries.find { it.name == name }?.outfit

/** Une case. `state` : « Gagné le… », « À trouver » ou « 7 sur 10 » ; `text` : comment la gagner, ou la série qui l'a donnée. */
private class Outfit(val name: String, @param:DrawableRes val image: Int, val won: Boolean, val label: @Composable () -> String, val state: @Composable () -> String, val text: @Composable () -> String)

@Composable
private fun wonOn(date: PartialDate?): String {
    val month = date?.month
    val day = date?.day
    return if (month == null || day == null) stringResource(R.string.wardrobe_won) else stringResource(R.string.wardrobe_won_on, LocalResources.current.dateText(date))
}

/** Les costumes gagnés d'abord : les autres sont des ombres à trouver. */
private fun costumes(list: List<YearEntry>): List<Outfit> {
    val won = list.wardrobe()
    return (won.keys + COLLECTION).map { costume ->
        val series = won[costume]
        Outfit(
            costume.name, costume.outfit, series != null, { costume.label() },
            { if (series != null) wonOn(series.finished) else stringResource(R.string.wardrobe_locked) },
            { if (series != null) stringResource(R.string.wardrobe_by, series.title) else stringResource(R.string.wardrobe_hint) },
        )
    }
}

private fun achievements(list: List<YearEntry>): List<Outfit> = Achievement.entries.map { achievement ->
    val progress = achievement.progress(list)
    val won = progress == achievement.goal
    Outfit(achievement.name, achievement.outfit, won, { achievement.label() }, { if (won) stringResource(R.string.wardrobe_won) else stringResource(R.string.wardrobe_count, numberText(progress), numberText(achievement.goal)) }, { achievement.text() })
}

/** Entrée de la garde-robe dans le profil. La liste n'est lue qu'à l'ouverture. */
@Composable
fun WardrobeCard(actions: WardrobeActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    // Ce qui était déjà montré à l'ouverture : les nouveautés restent marquées jusqu'à la fermeture, même si l'écran tourne
    val seen by rememberSaveable(open) { mutableStateOf<List<String>?>(actions.seen?.toList()) }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium).clickable(role = Role.Button) { open = true }.padding(12.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        val worn = outfitNamed(actions.worn)
        Kai(if (worn == null) KaiFace.HAPPY else null, Modifier.size(48.dp), worn?.let { painterResource(it) })
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.wardrobe_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.wardrobe_open), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) WardrobeDialog(actions, seen?.toSet()) { open = false }
}

@Composable
private fun WardrobeDialog(actions: WardrobeActions, seen: Set<String>?, onClose: () -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    PageBars()
    var attempt by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf<List<YearEntry>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        failed = false
        list = actions.load()
        failed = list == null
        list?.let { read -> actions.onSeen((costumes(read) + achievements(read)).filter { it.won }.map { it.name }.toSet()) }
    }
    Wardrobe(list, failed, actions.worn, seen, { attempt++ }, actions.onWear, onClose)
}

/** `list` : `null` pendant la lecture. */
@Composable
internal fun Wardrobe(list: List<YearEntry>?, failed: Boolean, worn: String?, seen: Set<String>?, onRetry: () -> Unit, onWear: (String?) -> Unit, onClose: () -> Unit) = Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    BoxWithConstraints(Modifier.safeDrawingPadding(), Alignment.TopCenter) {
        // Côte à côte dès que la largeur le permet : couché, un téléphone n'a pas la hauteur des deux
        val beside = maxWidth >= 600.dp
        Column(Modifier.fillMaxSize().padding(horizontal = sideMargin(if (beside) 960.dp else 480.dp, menu = false)).padding(top = 16.dp), Arrangement.spacedBy(12.dp)) {
            BackLine(stringResource(R.string.nav_profile), stringResource(R.string.wardrobe_title), onClose)
            if (list == null) {
                if (failed) StateCard(stringResource(R.string.profile_failed, Tracker.ANILIST.label), onRetry) else KaiLoading(stringResource(R.string.wardrobe_loading), KaiFace.SEARCHING)
            } else {
                val shelves = remember(list) { listOf(costumes(list), achievements(list)) }
                var tab by rememberSaveable { mutableIntStateOf(0) }
                var chosen by rememberSaveable(tab) { mutableStateOf<String?>(null) }
                val shelf = shelves[tab]
                val shown = shelf.find { it.name == chosen } ?: shelf.first()
                val head = @Composable {
                    Segmented(listOf(stringResource(R.string.wardrobe_costumes), stringResource(R.string.wardrobe_achievements)), tab) { tab = it }
                    Count(shelf)
                    Shown(shown, worn == shown.name, isNew = shown.won && seen != null && shown.name !in seen, onWear)
                }
                if (beside) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.width(296.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) { head() }
                    Grid(shelf, shown, seen, Modifier.weight(1f)) { chosen = it }
                } else {
                    head()
                    Grid(shelf, shown, seen, Modifier.weight(1f)) { chosen = it }
                }
            }
        }
    }
}

@Composable
private fun Count(shelf: List<Outfit>) = Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp)) {
    val won = shelf.count { it.won }
    Text(stringResource(R.string.wardrobe_count, numberText(won), numberText(shelf.size)), style = MaterialTheme.typography.labelLarge)
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant)) {
        Box(Modifier.fillMaxWidth(won.toFloat() / shelf.size).height(6.dp).background(Palette.Butter, CircleShape))
    }
}

/** La tenue choisie, en grand. */
@Composable
private fun Shown(outfit: Outfit, worn: Boolean, isNew: Boolean, onWear: (String?) -> Unit) = Panel {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Kai(null, Modifier.size(96.dp).then(if (outfit.won) Modifier else Modifier.shadow(MaterialTheme.colorScheme.outline)), painterResource(outfit.image))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(4.dp)) {
            val state = outfit.state()
            Text(if (isNew) stringResource(R.string.wardrobe_new) + " · " + state else state, style = MaterialTheme.typography.labelMedium, color = if (outfit.won) Palette.Butter else MaterialTheme.colorScheme.onSurfaceVariant)
            Text(outfit.label(), style = MaterialTheme.typography.titleMedium)
            Text(outfit.text(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    // Toujours là : la grille ne bouge pas d'une case à l'autre
    if (worn) SecondaryButton({ onWear(null) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.wardrobe_remove)) }
    else PrimaryButton({ onWear(outfit.name) }, Modifier.fillMaxWidth(), enabled = outfit.won) { Text(stringResource(R.string.wardrobe_wear)) }
}

@Composable
private fun Grid(shelf: List<Outfit>, shown: Outfit, seen: Set<String>?, modifier: Modifier, onChoose: (String) -> Unit) =
    LazyVerticalGrid(GridCells.Adaptive(76.dp), modifier, contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(shelf, { it.name }) { outfit -> Tile(outfit, outfit == shown, isNew = outfit.won && seen != null && outfit.name !in seen) { onChoose(outfit.name) } }
    }

@Composable
private fun Tile(outfit: Outfit, chosen: Boolean, isNew: Boolean, onChoose: () -> Unit) {
    val label = outfit.label()
    val state = if (isNew) stringResource(R.string.wardrobe_new) else outfit.state()
    val shape = MaterialTheme.shapes.medium
    Box(
        Modifier.aspectRatio(1f).clip(shape).background(if (outfit.won) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
            .border(if (chosen) 2.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, shape)
            .selectable(chosen, role = Role.RadioButton, onClick = onChoose).semantics {
                contentDescription = label
                stateDescription = state
            },
        Alignment.Center,
    ) {
        Kai(null, Modifier.fillMaxSize().padding(8.dp).then(if (outfit.won) Modifier else Modifier.shadow(MaterialTheme.colorScheme.outlineVariant)), painterResource(outfit.image))
        if (isNew) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(10.dp).background(Palette.Butter, CircleShape))
    }
}

/** Le dessin en une seule couleur : on devine la forme. */
private fun Modifier.shadow(color: Color) = drawWithContent {
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { colorFilter = ColorFilter.tint(color) })
        drawContent()
        canvas.restore()
    }
}
