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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.MapScene
import io.github.alexschmitz222.platequest.core.SceneShape
import io.github.alexschmitz222.platequest.core.ShapeRole

/** Cuts a polygon (`[x0, y0, x1, y1, ...]`) to a rectangle, edge by edge (Sutherland-Hodgman). */
internal fun clipToRect(points: FloatArray, left: Float, top: Float, right: Float, bottom: Float): FloatArray {
    var input = points
    for (edge in 0..3) {
        val n = input.size / 2
        if (n == 0) return input
        fun inside(x: Float, y: Float) = when (edge) { 0 -> x >= left; 1 -> x <= right; 2 -> y >= top; else -> y <= bottom }
        // Where the segment crosses the edge's line.
        fun cross(ax: Float, ay: Float, bx: Float, by: Float): Pair<Float, Float> = when (edge) {
            0, 1 -> { val x = if (edge == 0) left else right; val t = (x - ax) / (bx - ax); x to ay + t * (by - ay) }
            else -> { val y = if (edge == 2) top else bottom; val t = (y - ay) / (by - ay); ax + t * (bx - ax) to y }
        }
        val out = ArrayList<Float>(input.size + 8)
        var px = input[2 * (n - 1)]
        var py = input[2 * (n - 1) + 1]
        for (i in 0 until n) {
            val cx = input[2 * i]
            val cy = input[2 * i + 1]
            if (inside(cx, cy)) {
                if (!inside(px, py)) cross(px, py, cx, cy).let { out.add(it.first); out.add(it.second) }
                out.add(cx); out.add(cy)
            } else if (inside(px, py)) {
                cross(px, py, cx, cy).let { out.add(it.first); out.add(it.second) }
            }
            px = cx; py = cy
        }
        input = out.toFloatArray()
    }
    return input
}

private val HATCH_GAP = 6.dp

/** Diagonal lines [gap] apart inside [path], limited to the box (left, top, right, bottom): "partly collected". */
private fun DrawScope.hatch(path: Path, left: Float, top: Float, right: Float, bottom: Float, gap: Float, width: Float, color: Color) {
    if (right <= left || bottom <= top) return
    clipPath(path) {
        var c = Math.floor(((left + top) / gap).toDouble()).toFloat() * gap
        while (c <= right + bottom) {
            drawLine(color, Offset(c - top, top), Offset(c - bottom, bottom), strokeWidth = width)
            c += gap
        }
    }
}

/** Above this zoom the shapes are drawn in screen pixels instead of scene units. */
private const val DEVICE_SPACE_ZOOM = 2.5f

/**
 * Draws a [MapScene] with plain vector paths, no tiles and no network. Another front end (for
 * example one with a tile base map below) can draw the same scene.
 */
@Composable
fun MapCanvas(scene: MapScene, description: String, modifier: Modifier = Modifier, borders: Boolean = true, overBasemap: Boolean = false,
    zoom: Float = 1f, pan: Offset = Offset.Zero, onTap: ((SceneShape) -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    // Over a base map the district only tints it and the neighbours are just outlined, so streets and rivers stay readable.
    val fill = if (overBasemap) mapOf(
        ShapeRole.HIGHLIGHT to colors.primary.copy(alpha = 0.35f),
        ShapeRole.FOUND to colors.primary.copy(alpha = 0.35f),
        ShapeRole.PARTIAL to colors.primary.copy(alpha = 0.12f),
        ShapeRole.CONTEXT to Color.Transparent,
    ) else mapOf(
        ShapeRole.HIGHLIGHT to colors.primary,
        ShapeRole.FOUND to colors.primary,
        ShapeRole.PARTIAL to colors.primary.copy(alpha = 0.15f),
        // Without borders (thumbnails) the neighbours are only outlined.
        ShapeRole.CONTEXT to if (borders) colors.surfaceContainerHighest else Color.Transparent,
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
    // Bounding box (minX, minY, maxX, maxY) of every shape in scene units, to skip those out of view.
    val bounds = remember(scene) {
        scene.shapes.map { shape ->
            val box = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
            for (ring in shape.rings) for (n in 0 until ring.size / 2) {
                box[0] = minOf(box[0], ring[2 * n]); box[2] = maxOf(box[2], ring[2 * n])
                box[1] = minOf(box[1], ring[2 * n + 1]); box[3] = maxOf(box[3], ring[2 * n + 1])
            }
            box
        }
    }
    val marker = scene.marker
    // Taps are read with the zoom and pan of the moment they happen, whichever the pointer input was started with.
    val view = rememberUpdatedState(zoom to pan)
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f / scene.aspect)
            .clipToBounds()
            .then(if (onTap == null) Modifier else Modifier.pointerInput(scene) {
                detectTapGestures { p ->
                    val (z, o) = view.value
                    scene.hit((p.x - o.x) / (size.width * z), (p.y - o.y) / (size.width * z))?.let(onTap)
                }
            })
            .semantics { contentDescription = description },
    ) {
        val w = size.width
        val k = w * zoom
        fun lineOf(role: ShapeRole) = when {
            overBasemap && role != ShapeRole.CONTEXT -> colors.primary
            // Faint when the whole country is in view, stronger the closer one looks.
            overBasemap -> androidx.compose.ui.graphics.lerp(colors.outline.copy(alpha = 0.3f), colors.onSurface.copy(alpha = 0.7f), ((zoom - 1f) / 3f).coerceIn(0f, 1f))
            borders -> colors.outline.copy(alpha = 0.6f)
            // Without borders only the outline of the district stays; neighbours get a faint line to tell them apart.
            role == ShapeRole.CONTEXT -> colors.outline.copy(alpha = 0.6f)
            else -> fill.getValue(role)
        }
        fun widthOf(role: ShapeRole) = if (overBasemap && role != ShapeRole.CONTEXT) 2.dp else 0.8.dp
        if (zoom <= DEVICE_SPACE_ZOOM) {
            translate(pan.x, pan.y) { scale(k, k, pivot = Offset.Zero) {
                for ((role, path) in paths) {
                    drawPath(path, fill.getValue(role))
                    if (role == ShapeRole.PARTIAL) {
                        val b = path.getBounds()
                        hatch(path, maxOf(b.left, -pan.x / k), maxOf(b.top, -pan.y / k), minOf(b.right, (size.width - pan.x) / k),
                            minOf(b.bottom, (size.height - pan.y) / k), HATCH_GAP.toPx() / k, 1.2.dp.toPx() / k, colors.primary)
                    }
                    drawPath(path, lineOf(role), style = Stroke(width = widthOf(role).toPx() / k))
                }
            } }
        } else {
            // Zoomed far in the coordinates get huge, and paths that big are not drawn at all: cut every
            // ring to the frame (plus a margin that the clip hides) and draw in screen pixels.
            val margin = 16f
            for ((index, shape) in scene.shapes.withIndex()) {
                val b = bounds[index]
                if (b[2] * k + pan.x < -margin || b[0] * k + pan.x > size.width + margin || b[3] * k + pan.y < -margin || b[1] * k + pan.y > size.height + margin) continue
                val moved = Path().apply {
                    fillType = PathFillType.EvenOdd
                    for (ring in shape.rings) {
                        val device = FloatArray(ring.size) { if (it % 2 == 0) ring[it] * k + pan.x else ring[it] * k + pan.y }
                        val clipped = clipToRect(device, -margin, -margin, size.width + margin, size.height + margin)
                        if (clipped.size < 6) continue
                        moveTo(clipped[0], clipped[1])
                        for (n in 1 until clipped.size / 2) lineTo(clipped[2 * n], clipped[2 * n + 1])
                        close()
                    }
                }
                drawPath(moved, fill.getValue(shape.role))
                if (shape.role == ShapeRole.PARTIAL) {
                    val m = moved.getBounds()
                    hatch(moved, maxOf(m.left, 0f), maxOf(m.top, 0f), minOf(m.right, size.width), minOf(m.bottom, size.height),
                        HATCH_GAP.toPx(), 1.2.dp.toPx(), colors.primary)
                }
                drawPath(moved, lineOf(shape.role), style = Stroke(width = widthOf(shape.role).toPx()))
            }
        }
        if (marker != null) {
            val center = Offset(marker[0] * k + pan.x, marker[1] * k + pan.y)
            drawCircle(Color.White, radius = 7.dp.toPx(), center = center)
            drawCircle(colors.error, radius = 5.dp.toPx(), center = center)
        }
    }
}
