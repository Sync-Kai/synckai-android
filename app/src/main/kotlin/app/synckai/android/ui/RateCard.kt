package app.synckai.android.ui

import kotlin.math.abs
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.remember
import androidx.compose.material3.Slider
import app.synckai.android.core.list.choices
import app.synckai.android.core.list.ScoreFormat
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.service.ToRate
import app.synckai.android.ui.theme.Palette
import java.text.NumberFormat
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val STARS = 10
private const val HALVES = STARS * 2

private fun ScoreFormat.halves() = choices.map { (it * 2).roundToInt() }

/** Carte « À noter » : série terminée sans note. Rien n'est envoyé avant « Enregistrer la note ». */
@Composable
fun RateCard(series: ToRate, format: ScoreFormat, enabled: Boolean, onIgnore: () -> Unit, onOpen: () -> Unit = {}, onRate: (Double) -> Unit) = ActivityCard(Palette.Butter.copy(alpha = 0.3f)) {
    var halves by rememberSaveable { mutableIntStateOf(0) }
    val value = if (halves == 0) stringResource(R.string.series_not_rated) else stringResource(R.string.series_score_value, NumberFormat.getInstance().format(halves / 2.0))
    val mood = scoreMood(halves / 2.0)
    Box(Modifier.fillMaxWidth(), Alignment.Center) { ScoreKai(mood, 88.dp) }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        SmallCover(series.cover, anime = series.id, title = series.title)
        Column(Modifier.weight(1f)) {
            Text(series.title, style = MaterialTheme.typography.labelLarge)
            Text(scorePhrase(mood, R.string.rate_question), style = MaterialTheme.typography.bodySmall, color = Palette.Butter)
        }
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Stars(halves, stringResource(R.string.rate_label, series.title), value, format) { halves = it }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
        PlainButton(onClick = onIgnore) { Text(stringResource(R.string.review_ignore)) }
        PrimaryButton(enabled = enabled && halves > 0, onClick = { onRate(halves / 2.0) }) { Text(stringResource(R.string.series_score_save)) }
    }
}

/** Dix étoiles par demi-points, comme l'extension : la moitié gauche d'une étoile vaut un demi-point. Un `format` plus large s'arrête à la note suivante qu'il sait garder. */
@Composable
internal fun Stars(halves: Int, label: String, value: String, format: ScoreFormat, onChange: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .pointerInput(format) { detectTapGestures { at -> onChange(format.halves().first { it >= ceil(at.x / size.width * HALVES).toInt().coerceIn(1, HALVES) }) } }
        .clearAndSetSemantics {
            contentDescription = label
            stateDescription = value
            progressBarRangeInfo = ProgressBarRangeInfo(halves.toFloat(), 0f..HALVES.toFloat(), HALVES - 1)
            setProgress { wanted ->
                val half = wanted.roundToInt().coerceIn(1, HALVES)
                val known = format.halves()
                // Vers le bas aussi, sinon TalkBack resterait sur la même note
                onChange(if (half < halves) known.last { it <= maxOf(half, known.first()) } else known.first { it >= half })
                true
            }
        },
    verticalAlignment = Alignment.CenterVertically,
) {
    repeat(STARS) { index ->
        val filled = ((halves - index * 2) / 2f).coerceIn(0f, 1f)
        Box(Modifier.weight(1f), Alignment.Center) {
            Icon(painterResource(R.drawable.ic_star), contentDescription = null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(24.dp))
            if (filled > 0) {
                Icon(
                    painterResource(R.drawable.ic_star_full),
                    contentDescription = null,
                    tint = Palette.Butter,
                    modifier = Modifier.size(24.dp).drawWithContent { clipRect(right = size.width * filled) { this@drawWithContent.drawContent() } },
                )
            }
        }
    }
}

/** Tout à gauche : sans note. Un cran par note que le `format` sait garder. */
@Composable
internal fun ScoreSlider(score: Double?, format: ScoreFormat, label: String, modifier: Modifier = Modifier, onChange: (Double?) -> Unit) {
    val choices = remember(format) { format.choices }
    Slider(
        if (score == null) 0f else choices.indices.minBy { abs(choices[it] - score) } + 1f,
        onValueChange = { moved -> onChange(choices.getOrNull(moved.roundToInt() - 1)) },
        valueRange = 0f..choices.size.toFloat(),
        steps = choices.size - 1,
        colors = sliderColors(),
        modifier = modifier.semantics { contentDescription = label },
    )
}
