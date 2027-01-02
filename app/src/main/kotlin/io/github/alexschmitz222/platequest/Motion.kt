// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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
import androidx.compose.material3.LinearProgressIndicator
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
 * The motion values of the whole app: every animation takes its durations and springs from here (a fade in, a shorter
 * fade out, a delay that lets the outgoing content leave first, one soft spring for sizes and positions).
 */
object Motion {
    const val FADE_IN = 220
    const val FADE_OUT = 110
    const val DELAY = 40
    /** The delay of a content swap (tab, page, settings group), a little longer so the old content has left. */
    const val SWAP_DELAY = 70
    const val SLIDE_OUT = 200
    /** The guide [HowTo]: time to look, the way of the finger, its tap, and how long the result stays. Slow enough to follow. */
    const val GUIDE_LOOK = 900L
    const val GUIDE_REACH = 900
    const val GUIDE_TAP = 200
    const val GUIDE_HOLD = 1_600L
    fun <T> spatial() = spring<T>(stiffness = Spring.StiffnessMediumLow)
    fun <T> spatialFast() = spring<T>(stiffness = Spring.StiffnessMedium)
    /** Something appears (unfolds) or goes away (folds): bars, search field, results. */
    fun revealIn(): EnterTransition = fadeIn(tween(FADE_IN, DELAY)) + androidx.compose.animation.expandVertically(spatial())
    /** The same sideways, for a control that slips out of a row and leaves its neighbours wider (list tools next to the list/map switch). */
    fun slideAwayIn(): EnterTransition = fadeIn(tween(FADE_IN, DELAY)) + androidx.compose.animation.expandHorizontally(spatial())
    fun slideAwayOut(): ExitTransition = fadeOut(tween(FADE_OUT)) + androidx.compose.animation.shrinkHorizontally(spatialFast())
    fun revealOut(): ExitTransition = fadeOut(tween(FADE_OUT)) + androidx.compose.animation.shrinkVertically(spatialFast())
}

/**
 * A short slide of a tenth of the width with a fade, towards the side the new content lies on ([order] says
 * where each state sits). Calm on purpose: it only tells where the user went.
 */
fun <T> slideTransition(motion: Boolean, order: (T) -> Int): AnimatedContentTransitionScope<T>.() -> ContentTransform = {
    if (!motion) EnterTransition.None togetherWith ExitTransition.None
    else {
        val dir = if (order(targetState) >= order(initialState)) 1 else -1
        (fadeIn(tween(Motion.FADE_IN, delayMillis = Motion.SWAP_DELAY)) + slideInHorizontally(Motion.spatial()) { dir * it / 10 }) togetherWith
            (fadeOut(tween(Motion.FADE_OUT)) + slideOutHorizontally(tween(Motion.SLIDE_OUT)) { -dir * it / 10 })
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
 * The one progress bar of the app: the Material 3 Expressive wavy bar while something is under way, flat at 0 and 100 %.
 * The wave stands still (waveSpeed 0); only the fill animates, and not at all when animations are off.
 */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val shown = animatedFraction(fraction)
    // Every bar stands next to its numbers; by itself it would be one more stop for a screen reader inside a card.
    val silent = modifier.clearAndSetSemantics {}
    if (rememberMotion() && shown > 0.001f && shown < 0.999f) {
        androidx.compose.material3.LinearWavyProgressIndicator(progress = { shown }, modifier = silent.fillMaxWidth(), waveSpeed = 0.dp)
    } else {
        LinearProgressIndicator(progress = { shown }, silent.fillMaxWidth().height(6.dp), gapSize = 0.dp, drawStopIndicator = {})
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
        enter = if (rememberMotion()) Motion.revealIn() else EnterTransition.None,
        exit = if (rememberMotion()) Motion.revealOut() else ExitTransition.None,
    ) { content() }
}

/** A container that glides to its new size when something in it appears or disappears. */
fun Modifier.softSize(): Modifier = this.animateContentSize(Motion.spatial())

/** Title of a rank (index into [io.github.alexschmitz222.platequest.core.Ranks.thresholds]). */
/** Whether names that have a feminine form (the ranks) use it; a snapshot state, so that screens reading it follow a change. */
object Forms { var feminine by androidx.compose.runtime.mutableStateOf(false) }

/** The feminine variant of a text when the setting is on (only German has one; the other languages repeat the original). */
fun formRes(masculine: Int, feminine: Int): Int = if (Forms.feminine) feminine else masculine

fun rankRes(rank: Int): Int = (if (Forms.feminine) intArrayOf(R.string.rank_0_f, R.string.rank_1_f, R.string.rank_2_f, R.string.rank_3_f, R.string.rank_4_f, R.string.rank_5_f, R.string.rank_6_f)
else intArrayOf(R.string.rank_0, R.string.rank_1, R.string.rank_2, R.string.rank_3, R.string.rank_4, R.string.rank_5, R.string.rank_6))[rank]

fun io.github.alexschmitz222.platequest.core.Badge.nameRes(): Int = when (this) {
    io.github.alexschmitz222.platequest.core.Badge.POET -> formRes(R.string.badge_poet, R.string.badge_poet_f)
    io.github.alexschmitz222.platequest.core.Badge.RALLY -> R.string.badge_rally
    io.github.alexschmitz222.platequest.core.Badge.COMPLETE -> R.string.badge_complete
    io.github.alexschmitz222.platequest.core.Badge.NIGHT -> R.string.badge_night
    io.github.alexschmitz222.platequest.core.Badge.EARLY -> formRes(R.string.badge_early, R.string.badge_early_f)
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
