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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import kotlin.math.sin
import kotlin.random.Random

private val COLOURS = listOf(0xFF2190A4, 0xFFF2B33D, 0xFFE4572E, 0xFF76B947, 0xFF8E5CD9).map { Color(it) }

private class Piece(val x: Float, val speed: Float, val drift: Float, val spin: Float, val size: Float, val colour: Color, val delay: Float)

/**
 * A short burst of confetti over the whole screen when [trigger] goes past [played]; [onPlayed] records it,
 * so that a rebuilt screen does not play it again. Skipped when animations are off.
 */
@Composable
fun Confetti(trigger: Int, played: Int, onPlayed: (Int) -> Unit) {
    if (trigger <= played) return
    val context = LocalContext.current
    val scale = remember(trigger) { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    if (scale == 0f) { LaunchedEffect(trigger) { onPlayed(trigger) }; return }
    val pieces = remember(trigger) {
        List(90) { Piece(Random.nextFloat(), 0.6f + Random.nextFloat() * 0.8f, Random.nextFloat() * 2f - 1f, Random.nextFloat() * 6f, 8f + Random.nextFloat() * 10f, COLOURS.random(), Random.nextFloat() * 0.3f) }
    }
    val time = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) { time.animateTo(1f, tween(2600, easing = LinearEasing)); onPlayed(trigger) }
    if (time.value >= 1f) return
    Canvas(Modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val t = ((time.value - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEach
            val x = p.x * size.width + sin(t * 6f + p.drift * 3f) * 40f * p.drift
            val y = -40f + t * (size.height + 80f) * p.speed
            rotate(p.spin * t * 360f, Offset(x, y)) {
                drawRect(p.colour.copy(alpha = 1f - t * t), Offset(x - p.size / 2, y - p.size / 3), Size(p.size, p.size * 0.6f))
            }
        }
    }
}
