// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.MapScene
import io.github.alexschmitz222.platequest.core.SceneCamera
import io.github.alexschmitz222.platequest.core.SceneShape
import kotlin.math.log2
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.map.MapUiOptions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.spatialk.geojson.Position

private const val MAX_ZOOM = 32f

/**
 * A [MapScene] that can be zoomed and moved, with a VersaTiles base map below it when [camera] is
 * given (the scene is then in web mercator). Two fingers zoom, a finger moves once zoomed in; a
 * single finger on the unzoomed map still scrolls the page. The buttons do the same without
 * gestures. The base map follows the very same view, so shapes and map stay on top of each other.
 */
@Composable
fun ZoomableMap(
    scene: MapScene, camera: SceneCamera?, description: String, modifier: Modifier = Modifier,
    onTap: ((SceneShape) -> Unit)? = null,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(1f / scene.aspect).clipToBounds()) {
        val width = constraints.maxWidth.toFloat()
        val height = width * scene.aspect

        // Zooms by [factor] around [focus] and moves by [shift] (pixels); the map never leaves the frame.
        fun transform(factor: Float, focus: Offset, shift: Offset) {
            val next = (zoom * factor).coerceIn(1f, MAX_ZOOM)
            val moved = focus - (focus - pan) * (next / zoom) + shift
            pan = Offset(moved.x.coerceIn(width - width * next, 0f), moved.y.coerceIn(height - height * next, 0f))
            zoom = next
        }

        var shownZoom = zoom
        var shownPan = pan
        if (camera != null) {
            val style = rememberBaseStyle()
            val state = rememberMapState(
                baseStyle = style,
                initialCameraPosition = CameraPosition(center = Position(camera.centerLon, camera.centerLat), zoom = 4.0),
            )
            val widthDp = with(LocalDensity.current) { width.toDp().value }
            LaunchedEffect(camera, zoom, pan, width) {
                val (lon, lat) = camera.at(
                    ((width / 2 - pan.x) / (width * zoom)).toDouble(), ((height / 2 - pan.y) / (width * zoom)).toDouble(), scene.aspect.toDouble(),
                )
                // MapLibre draws the world 512 dp wide at zoom 0 and doubles it per zoom level.
                state.setCameraPosition(CameraPosition(center = Position(lon, lat), zoom = log2(widthDp / (512.0 * camera.worldWidth)) + log2(zoom.toDouble())))
            }
            MaplibreMap(Modifier.fillMaxSize(), state, interactions = MapInteractions.None, uiOptions = MapUiOptions.None) {}
            // The shapes follow the camera the map has really drawn, not the one asked for, so the two
            // never show different areas while the map is still catching up.
            state.viewport?.cameraPosition?.let { drawn ->
                val (sx, sy) = camera.sceneOf(drawn.center.longitude, drawn.center.latitude, scene.aspect.toDouble())
                shownZoom = Math.pow(2.0, drawn.zoom - log2(widthDp / (512.0 * camera.worldWidth))).toFloat().coerceAtLeast(1f)
                shownPan = Offset(width / 2 - sx.toFloat() * width * shownZoom, height / 2 - sy.toFloat() * width * shownZoom)
            }
        }
        MapCanvas(
            scene, description,
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        // One finger on the unzoomed map is left to the page, which scrolls with it.
                        if (event.changes.count { it.pressed } > 1 || zoom > 1f) {
                            val factor = event.calculateZoom()
                            val shift = event.calculatePan()
                            if (factor != 1f || shift != Offset.Zero) {
                                transform(factor, event.calculateCentroid(), shift)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
            overBasemap = camera != null, zoom = shownZoom, pan = shownPan, onTap = onTap,
        )
        Column(Modifier.align(Alignment.BottomEnd).padding(8.dp)) {
            val centre = Offset(width / 2, height / 2)
            FilledTonalIconButton({ transform(1.6f, centre, Offset.Zero) }, enabled = zoom < MAX_ZOOM) {
                SymbolIcon(R.drawable.ic_plus, stringResource(R.string.zoom_in))
            }
            FilledTonalIconButton({ transform(1 / 1.6f, centre, Offset.Zero) }, enabled = zoom > 1f) {
                SymbolIcon(R.drawable.ic_minus, stringResource(R.string.zoom_out))
            }
        }
    }
}
