// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val COLOURS = listOf(0xFF2190A4, 0xFFF2B33D, 0xFFE4572E, 0xFF76B947, 0xFF8E5CD9, 0xFFEC6FA8).map { Color(it) }

/** One piece shot from a horn at the bottom: where it starts, how fast and in which direction it leaves, when it goes off. */
private class Piece(
    val originX: Float, val vx: Float, val vy: Float, val wobble: Float, val spin: Float,
    val size: Float, val colour: Color, val delay: Float,
)

private const val DURATION_MS = 4800
private const val SECONDS = DURATION_MS / 1000f

/**
 * Confetti shot up from three horns at the bottom edge when [trigger] goes past [played] (and the sound, if
 * [sound] is on); [onPlayed] records it, so that a rebuilt screen does not play it again. Skipped when animations are off.
 */
@Composable
fun Confetti(trigger: Int, played: Int, sound: Boolean = true, enabled: Boolean = true, small: Boolean = false, onPlayed: (Int) -> Unit) {
    if (trigger <= played) return
    val context = LocalContext.current
    if (!enabled) {
        LaunchedEffect(trigger) { if (sound) CelebrationSound.play(context); onPlayed(trigger) }
        return
    }
    // The keyboard would cover the lower half where the big confetti starts; the small one (a new code) leaves it, so that typing goes on.
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(trigger) { if (!small) { keyboard?.hide(); focus.clearFocus() } }
    val scale = remember(trigger) { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    if (scale == 0f) { LaunchedEffect(trigger) { onPlayed(trigger) }; return }
    val pieces = remember(trigger) {
        val horns = listOf(0.12f to 12f, 0.5f to 0f, 0.88f to -12f)
        List(if (small) 50 else 180) { i ->
            val (x, lean) = horns[i % 3]
            val angle = Math.toRadians((lean + (Random.nextFloat() * 2f - 1f) * 24f).toDouble())
            val speed = (if (small) 0.7f else 0.95f) + Random.nextFloat() * 0.75f
            // Two bursts: the horns fire, then once more a moment later.
            val delay = (if (small || i < 110) 0f else 0.9f) + Random.nextFloat() * 0.25f
            Piece(x, sin(angle).toFloat() * speed * 0.55f, cos(angle).toFloat() * speed, Random.nextFloat() * 2f - 1f, 0.5f + Random.nextFloat() * 2.5f, 9f + Random.nextFloat() * 10f, COLOURS.random(), delay)
        }
    }
    val time = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (sound) CelebrationSound.play(context)
        time.animateTo(SECONDS, tween(DURATION_MS, easing = LinearEasing))
        onPlayed(trigger)
    }
    if (time.value >= SECONDS) return
    Canvas(Modifier.fillMaxSize()) {
        val height = size.height
        val gravity = height * 1.35f
        pieces.forEach { p ->
            val t = time.value - p.delay
            if (t <= 0f) return@forEach
            // Thrown up with the start speed, pulled down by gravity, slowed sideways by the air; a flutter on top.
            val x = p.originX * size.width + p.vx * height * (1f - kotlin.math.exp(-1.6f * t)) / 1.6f + sin(t * 5f + p.wobble * 3f) * 14.dp.toPx() * p.wobble
            val y = height - p.vy * height * t + 0.5f * gravity * t * t
            val fade = (1f - ((time.value - (SECONDS - 1.2f)) / 1.2f)).coerceIn(0f, 1f)
            if (y > height + 60f || fade <= 0f) return@forEach
            rotate(p.spin * t * 360f, Offset(x, y)) {
                drawRect(p.colour.copy(alpha = fade), Offset(x - p.size / 2, y - p.size / 3), Size(p.size, p.size * 0.6f))
            }
        }
    }
}
