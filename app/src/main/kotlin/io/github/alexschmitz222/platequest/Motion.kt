// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import android.provider.Settings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** False when the system turned animations off ("remove animations" or the animator scale 0): then nothing moves. */
@Composable
fun rememberMotion(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
}

/**
 * A short slide of a tenth of the width with a fade, towards the side the new content lies on ([order] says
 * where each state sits). Calm on purpose: it only tells where the user went.
 */
fun <T> slideTransition(motion: Boolean, order: (T) -> Int): AnimatedContentTransitionScope<T>.() -> ContentTransform = {
    if (!motion) EnterTransition.None togetherWith ExitTransition.None
    else {
        val dir = if (order(targetState) >= order(initialState)) 1 else -1
        (fadeIn(tween(220, delayMillis = 70)) + slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { dir * it / 10 }) togetherWith
            (fadeOut(tween(110)) + slideOutHorizontally(tween(200)) { -dir * it / 10 })
    }
}

/** A value that eases to [target] with a soft spring and starts from 0 when it first appears. */
@Composable
fun animatedFraction(target: Float): Float {
    val motion = rememberMotion()
    var goal by remember { mutableFloatStateOf(if (motion) 0f else target) }
    LaunchedEffect(target) { goal = target }
    val shown by animateFloatAsState(goal, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow), label = "fraction")
    return shown
}

/**
 * The progress bar of the app: wavy (Material 3 Expressive) while something is under way, flat when it is
 * empty or complete. The wave builds up once as the bar fills and then stands still; both kinds have the same
 * stroke and height, so an empty bar is not thicker than a started one and nothing jumps.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val shown = animatedFraction(fraction)
    val bar = modifier.height(16.dp)
    val stroke = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.ui.graphics.drawscope.Stroke(6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
    if (shown > 0.02f && shown < 0.98f) {
        LinearWavyProgressIndicator(
            progress = { shown }, modifier = bar, stroke = stroke, trackStroke = stroke,
            amplitude = { p -> 0.65f * (p / 0.06f).coerceIn(0f, 1f) }, wavelength = 28.dp, waveSpeed = 0.dp,
        )
    } else androidx.compose.foundation.layout.Box(bar, contentAlignment = androidx.compose.ui.Alignment.Center) {
        LinearProgressIndicator(progress = { shown }, Modifier.fillMaxWidth().height(6.dp), gapSize = 0.dp, drawStopIndicator = {})
    }
}

/** The chevron of a foldable row turns instead of jumping. */
@Composable
fun animatedRotation(open: Boolean): Float =
    animateFloatAsState(if (open) 90f else 0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium), label = "chevron").value

/** Shows [content] with a fade and a soft unfolding, and takes it away the same way, instead of popping in or out. */
@Composable
fun Reveal(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.animation.AnimatedVisibility(
        visible, modifier,
        enter = fadeIn(tween(220, delayMillis = 40)) + androidx.compose.animation.expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(120)) + androidx.compose.animation.shrinkVertically(spring(stiffness = Spring.StiffnessMedium)),
    ) { content() }
}

/** A container that glides to its new size when something in it appears or disappears. */
fun Modifier.softSize(): Modifier = this.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))

/** Title of a rank (index into [io.github.alexschmitz222.platequest.core.Ranks.thresholds]). */
fun rankRes(rank: Int): Int = intArrayOf(R.string.rank_0, R.string.rank_1, R.string.rank_2, R.string.rank_3, R.string.rank_4, R.string.rank_5, R.string.rank_6)[rank]

fun io.github.alexschmitz222.platequest.core.Badge.nameRes(): Int = when (this) {
    io.github.alexschmitz222.platequest.core.Badge.POET -> R.string.badge_poet
    io.github.alexschmitz222.platequest.core.Badge.RALLY -> R.string.badge_rally
    io.github.alexschmitz222.platequest.core.Badge.COMPLETE -> R.string.badge_complete
    io.github.alexschmitz222.platequest.core.Badge.NIGHT -> R.string.badge_night
    io.github.alexschmitz222.platequest.core.Badge.EARLY -> R.string.badge_early
}

fun io.github.alexschmitz222.platequest.core.Badge.textRes(): Int = when (this) {
    io.github.alexschmitz222.platequest.core.Badge.POET -> R.string.badge_poet_text
    io.github.alexschmitz222.platequest.core.Badge.RALLY -> R.string.badge_rally_text
    io.github.alexschmitz222.platequest.core.Badge.COMPLETE -> R.string.badge_complete_text
    io.github.alexschmitz222.platequest.core.Badge.NIGHT -> R.string.badge_night_text
    io.github.alexschmitz222.platequest.core.Badge.EARLY -> R.string.badge_early_text
}

fun io.github.alexschmitz222.platequest.core.Badge.emoji(): String = when (this) {
    io.github.alexschmitz222.platequest.core.Badge.POET -> "✍️"
    io.github.alexschmitz222.platequest.core.Badge.RALLY -> "🏁"
    io.github.alexschmitz222.platequest.core.Badge.COMPLETE -> "🎮"
    io.github.alexschmitz222.platequest.core.Badge.NIGHT -> "🦉"
    io.github.alexschmitz222.platequest.core.Badge.EARLY -> "🌅"
}

fun quipRes(index: Int): Int = intArrayOf(R.string.quip_0, R.string.quip_1, R.string.quip_2, R.string.quip_3, R.string.quip_4, R.string.quip_5, R.string.quip_6, R.string.quip_7, R.string.quip_8)[index]

/**
 * Watches the swipes made on the content (without consuming anything) and calls [onCode] after up, up, down, down,
 * left, right, left, right.
 */
fun Modifier.swipeCode(onCode: () -> Unit): Modifier = this.pointerInput(Unit) {
    val code = "UUDDLRLR"
    var seen = ""
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
        var last = down.position
        do {
            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            event.changes.firstOrNull()?.let { last = it.position }
        } while (event.changes.any { it.pressed })
        val d = last - down.position
        val minimum = 80.dp.toPx()
        val letter = when {
            kotlin.math.abs(d.x) < minimum && kotlin.math.abs(d.y) < minimum -> null
            kotlin.math.abs(d.y) >= kotlin.math.abs(d.x) -> if (d.y < 0) 'U' else 'D'
            else -> if (d.x < 0) 'L' else 'R'
        }
        if (letter != null) {
            seen = (seen + letter).takeLast(code.length)
            if (seen == code) { seen = ""; onCode() }
        }
    }
}
