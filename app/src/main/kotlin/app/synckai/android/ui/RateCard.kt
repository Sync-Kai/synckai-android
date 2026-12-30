package app.synckai.android.ui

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

/** Carte « À noter » : série terminée sans note. Rien n'est envoyé avant « Enregistrer la note ». */
@Composable
fun RateCard(series: ToRate, enabled: Boolean, onIgnore: () -> Unit, onOpen: () -> Unit = {}, onRate: (Double) -> Unit) = ActivityCard(Palette.Butter.copy(alpha = 0.3f)) {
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
    Stars(halves, stringResource(R.string.rate_label, series.title), value) { halves = it }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically) {
        PlainButton(onClick = onIgnore) { Text(stringResource(R.string.review_ignore)) }
        PrimaryButton(enabled = enabled && halves > 0, onClick = { onRate(halves / 2.0) }) { Text(stringResource(R.string.series_score_save)) }
    }
}

/** Dix étoiles par demi-points, comme l'extension : la moitié gauche d'une étoile vaut un demi-point. */
@Composable
internal fun Stars(halves: Int, label: String, value: String, onChange: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .pointerInput(Unit) { detectTapGestures { onChange(ceil(it.x / size.width * HALVES).toInt().coerceIn(1, HALVES)) } }
        .clearAndSetSemantics {
            contentDescription = label
            stateDescription = value
            progressBarRangeInfo = ProgressBarRangeInfo(halves.toFloat(), 0f..HALVES.toFloat(), HALVES - 1)
            setProgress { wanted -> onChange(wanted.roundToInt().coerceIn(1, HALVES)); true }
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
