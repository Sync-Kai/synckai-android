package app.synckai.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import app.synckai.android.R

/** Humeur de Kai pour une note sur 10, et ce qu'il en dit. */
internal enum class ScoreMood(val face: KaiFace, val phrase: Int) {
    SAD(KaiFace.SAD, R.string.kai_score_sad),
    GRUMPY(KaiFace.GRUMPY, R.string.kai_score_grumpy),
    MEH(KaiFace.MEH, R.string.kai_score_meh),
    CONTENT(KaiFace.CONTENT, R.string.kai_score_content),
    PARTY(KaiFace.PARTY, R.string.kai_score_party),
    LOVE(KaiFace.LOVE, R.string.kai_score_love),
}

/** `null` : pas encore de note. */
internal fun scoreMood(score: Double): ScoreMood? = when {
    score <= 0 -> null
    score < 3 -> ScoreMood.SAD
    score < 5 -> ScoreMood.GRUMPY
    score < 7 -> ScoreMood.MEH
    score < 9 -> ScoreMood.CONTENT
    score < 10 -> ScoreMood.PARTY
    else -> ScoreMood.LOVE
}

/** Kai réagit à la note qu'on choisit : il change de tête avec un petit rebond. */
@Composable
internal fun ScoreKai(mood: ScoreMood?, size: Dp) {
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(mood) {
        if (mood == null) return@LaunchedEffect
        bounce.animateTo(1.1f, tween(BLINK_MS))
        bounce.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
    }
    BlinkingKai(mood?.face ?: KaiFace.AWAKE, Modifier.size(size).graphicsLayer {
        scaleX = bounce.value
        scaleY = bounce.value
    })
}

/** Ce que Kai en pense, ou `none` sans note. */
@Composable
internal fun scorePhrase(mood: ScoreMood?, none: Int): String = stringResource(mood?.phrase ?: none)
