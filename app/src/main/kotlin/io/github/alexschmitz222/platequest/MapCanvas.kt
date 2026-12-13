// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.MapScene
import io.github.alexschmitz222.platequest.core.SceneShape
import io.github.alexschmitz222.platequest.core.ShapeRole

/**
 * Draws a [MapScene] with plain vector paths, no tiles and no network. Another front end (for
 * example one with a tile base map below) can draw the same scene.
 */
@Composable
fun MapCanvas(scene: MapScene, description: String, modifier: Modifier = Modifier, borders: Boolean = true, onTap: ((SceneShape) -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val fill = mapOf(
        ShapeRole.HIGHLIGHT to colors.primary,
        ShapeRole.FOUND to colors.primary,
        ShapeRole.CONTEXT to colors.surfaceContainerHighest,
    )
    // Paths in scene units, built once per scene and scaled when drawn.
    val paths = remember(scene) {
        scene.shapes.map { shape ->
            shape.role to Path().apply {
                fillType = PathFillType.EvenOdd
                for (ring in shape.rings) {
                    if (ring.size < 6) continue
                    moveTo(ring[0], ring[1])
                    for (i in 1 until ring.size / 2) lineTo(ring[2 * i], ring[2 * i + 1])
                    close()
                }
            }
        }
    }
    val marker = scene.marker
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f / scene.aspect)
            .clipToBounds()
            .then(if (onTap == null) Modifier else Modifier.pointerInput(scene) {
                detectTapGestures { p -> scene.hit(p.x / size.width, p.y / size.width)?.let(onTap) }
            })
            .semantics { contentDescription = description },
    ) {
        val w = size.width
        scale(w, w, pivot = Offset.Zero) {
            for ((role, path) in paths) {
                drawPath(path, fill.getValue(role))
                // Without borders the strokes take the fill colour, so only the outer contour is left.
                drawPath(path, if (borders) colors.outline.copy(alpha = 0.6f) else fill.getValue(role), style = Stroke(width = 0.8.dp.toPx() / w))
            }
        }
        if (marker != null) {
            val center = Offset(marker[0] * w, marker[1] * w)
            drawCircle(Color.White, radius = 7.dp.toPx(), center = center)
            drawCircle(colors.error, radius = 5.dp.toPx(), center = center)
        }
    }
}
