// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
 * gestures. [viewKey] names what is shown (a country, a state): when it changes, the whole map is shown again. The base map follows the very same view, so shapes and map stay on top of each other.
 * The base map is only used when the user turned on online maps: the tile server then learns which area is looked at (and the
 * device's address).
 */
@Composable
fun ZoomableMap(
    scene: MapScene, camera: SceneCamera?, description: String, modifier: Modifier = Modifier,
    viewKey: Any? = null, onTap: ((SceneShape) -> Unit)? = null,
    controls: @Composable androidx.compose.foundation.layout.BoxScope.(ZoomControls) -> Unit = {},
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var width by remember { mutableFloatStateOf(1f) }
    // Another picture starts unzoomed. The states are kept and set back: the gesture handler holds on to the first ones.
    LaunchedEffect(viewKey) { zoom = 1f; pan = Offset.Zero }
    val aspect by rememberUpdatedState(scene.aspect)
    val height = width * scene.aspect
    // Zooms by [factor] around [focus] and moves by [shift] (pixels); the map never leaves the frame.
    // The gesture handler keeps the first composition's copy of this function, so it reads only state.
    fun transform(factor: Float, focus: Offset, shift: Offset) {
        val height = width * aspect
        val next = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        val moved = focus - (focus - pan) * (next / zoom) + shift
        pan = Offset(moved.x.coerceIn(width - width * next, 0f), moved.y.coerceIn(height - height * next, 0f))
        zoom = next
    }
    val centre = Offset(width / 2, height / 2)
    // The controls lie over the map, so they take no room of their own and the map can use the whole height.
    val zoomControls = ZoomControls(canZoomIn = zoom < MAX_ZOOM, canZoomOut = zoom > 1f, zoomIn = { transform(1.6f, centre, Offset.Zero) }, zoomOut = { transform(1 / 1.6f, centre, Offset.Zero) })
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(1f / scene.aspect).clipToBounds()) {
        // The measured size is used right here; the state copy is only for the buttons above the map.
        val boxWidth = constraints.maxWidth.toFloat()
        val boxHeight = boxWidth * scene.aspect
        SideEffect { width = boxWidth }

        var shownZoom = zoom
        var shownPan = pan
        if (camera != null) {
            val style = rememberBaseStyle()
            val state = rememberMapState(
                baseStyle = style,
                initialCameraPosition = CameraPosition(center = Position(camera.centerLon, camera.centerLat), zoom = 4.0),
            )
            val widthDp = with(LocalDensity.current) { boxWidth.toDp().value }
            LaunchedEffect(camera, zoom, pan, boxWidth) {
                val (lon, lat) = camera.at(
                    ((boxWidth / 2 - pan.x) / (boxWidth * zoom)).toDouble(), ((boxHeight / 2 - pan.y) / (boxWidth * zoom)).toDouble(), scene.aspect.toDouble(),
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
                shownPan = Offset(boxWidth / 2 - sx.toFloat() * boxWidth * shownZoom, boxHeight / 2 - sy.toFloat() * boxWidth * shownZoom)
            }
        }
        MapCanvas(
            scene, description,
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // A tap must stay unconsumed: only a drag beyond the touch slop (or two fingers) moves the map.
                    var moved = false
                    var travelled = Offset.Zero
                    do {
                        val event = awaitPointerEvent()
                        val multi = event.changes.count { it.pressed } > 1
                        // One finger on the unzoomed map is left to the page, which scrolls with it.
                        if (multi || zoom > 1f) {
                            val factor = event.calculateZoom()
                            val shift = event.calculatePan()
                            travelled += shift
                            if (!moved && (multi || travelled.getDistance() > viewConfiguration.touchSlop)) moved = true
                            if (moved && (factor != 1f || shift != Offset.Zero)) {
                                transform(factor, event.calculateCentroid(), shift)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
            overBasemap = camera != null, zoom = shownZoom, pan = shownPan, onTap = onTap,
        )
        controls(zoomControls)
    }
}

/** What a screen needs to put zoom buttons next to a [ZoomableMap]: whether each works, and what it does. */
class ZoomControls(val canZoomIn: Boolean, val canZoomOut: Boolean, val zoomIn: () -> Unit, val zoomOut: () -> Unit)

/** The plus and minus buttons: the way to zoom without a two finger gesture. */
@Composable
fun ZoomButtons(controls: ZoomControls, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.tiny)) {
        ToolButton(R.drawable.ic_plus, stringResource(R.string.zoom_in), controls.zoomIn, enabled = controls.canZoomIn)
        ToolButton(R.drawable.ic_minus, stringResource(R.string.zoom_out), controls.zoomOut, enabled = controls.canZoomOut)
    }
}
