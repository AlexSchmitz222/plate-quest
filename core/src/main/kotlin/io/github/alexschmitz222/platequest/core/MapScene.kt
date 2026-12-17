// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sinh
import kotlin.math.tan

/** Maps degrees to a flat plane. */
interface MapProjection {
    fun x(lon: Double, lat: Double): Double
    fun y(lon: Double, lat: Double): Double
}

/** Plain longitude/latitude, with longitude shortened by the cosine of the centre latitude. */
class EquirectangularProjection(centerLat: Double) : MapProjection {
    private val k = cos(Math.toRadians(centerLat))
    override fun x(lon: Double, lat: Double) = lon * k
    override fun y(lon: Double, lat: Double) = -lat
}

/**
 * Web mercator with the whole world 1 wide and 1 high, x to the east and y to the south, so a
 * scene in this projection lines up with a tile based base map.
 */
object WebMercatorProjection : MapProjection {
    override fun x(lon: Double, lat: Double) = (lon + 180.0) / 360.0
    override fun y(lon: Double, lat: Double) = (1.0 - asinh(tan(Math.toRadians(lat.coerceIn(-85.0, 85.0)))) / PI) / 2.0
    fun lon(x: Double) = x * 360.0 - 180.0
    fun lat(y: Double) = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y))))
}

/**
 * Where a base map has to look so that it lines up with a scene drawn in web mercator: the centre
 * of the scene and how much of the world, as a fraction of its width, the scene is wide.
 */
class SceneCamera(val centerLon: Double, val centerLat: Double, val worldWidth: Double) {
    /** Longitude and latitude of a point of a scene [aspect] high, in scene units (the scene's own centre is the camera centre). */
    fun at(sceneX: Double, sceneY: Double, aspect: Double): Pair<Double, Double> {
        val x = WebMercatorProjection.x(centerLon, centerLat) + (sceneX - 0.5) * worldWidth
        val y = WebMercatorProjection.y(centerLon, centerLat) + (sceneY - aspect / 2) * worldWidth
        return WebMercatorProjection.lon(x) to WebMercatorProjection.lat(y)
    }

    /** The scene position (scene units) of a point given in longitude and latitude; the inverse of [at]. */
    fun sceneOf(lon: Double, lat: Double, aspect: Double): Pair<Double, Double> {
        val x = (WebMercatorProjection.x(lon, lat) - WebMercatorProjection.x(centerLon, centerLat)) / worldWidth + 0.5
        val y = (WebMercatorProjection.y(lon, lat) - WebMercatorProjection.y(centerLon, centerLat)) / worldWidth + aspect / 2
        return x to y
    }
}

enum class ShapeRole {
    /** The district(s) the plate code stands for. */
    HIGHLIGHT,

    /** A collected district, in the atlas. */
    FOUND,

    /** A district with several plate codes of which only some are collected (drawn hatched). */
    PARTIAL,

    /** Neighbours and not yet collected districts. */
    CONTEXT,
}

/** One district to draw: rings as flat `[x0, y0, x1, y1, ...]` in scene units. */
class SceneShape(val id: String, val role: ShapeRole, val rings: List<FloatArray>)

/**
 * What to draw, independent of any graphics library: coordinates are scene units, the scene is
 * 1 wide and [aspect] (height / width) high; shapes may reach beyond it, so clip when drawing.
 */
class MapScene(val aspect: Float, val shapes: List<SceneShape>, val marker: FloatArray?, val camera: SceneCamera? = null) {
    /** The shape at a point in scene units (what a tap hits), the topmost one if several overlap. */
    fun hit(x: Float, y: Float): SceneShape? = shapes.lastOrNull { shape ->
        var inside = false
        for (ring in shape.rings) if (contains(ring, x, y)) inside = !inside
        inside
    }

    private fun contains(ring: FloatArray, x: Float, y: Float): Boolean {
        var inside = false
        val n = ring.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = ring[2 * i]; val yi = ring[2 * i + 1]
            val xj = ring[2 * j]; val yj = ring[2 * j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }
}

object MapScenes {
    private const val MIN_SPAN_DEGREES = 0.6

    /**
     * The map of one plate code: its districts highlighted, the neighbours around in grey. With
     * [mercator] the scene is in web mercator and carries the [MapScene.camera] for a tile base
     * map below it. [place] (longitude, latitude) is drawn as the marker instead of the code's own point.
     */
    fun forRegion(
        geo: GeoPack, code: String, aspect: Double = 3.0 / 4.0,
        mercator: Boolean = false, place: Pair<Double, Double>? = null,
    ): MapScene? {
        val own = geo.districtsOf(code)
        if (own.isEmpty()) return null
        val bounds = own.map { it.bounds }.reduce(Bounds::union)
        val projection: MapProjection = if (mercator) WebMercatorProjection else EquirectangularProjection((bounds.minLat + bounds.maxLat) / 2)
        val view = view(bounds, projection, aspect, minSpan = if (mercator) MIN_SPAN_DEGREES / 360.0 else MIN_SPAN_DEGREES)
        val highlighted = own.map { it.id }.toSet()
        val shapes = geo.districts.values
            .filter { it.id in highlighted || view.touches(it.bounds, projection) }
            .map { SceneShape(it.id, if (it.id in highlighted) ShapeRole.HIGHLIGHT else ShapeRole.CONTEXT, view.rings(it, projection)) }
            .sortedBy { it.role == ShapeRole.HIGHLIGHT }
        val marker = (place ?: geo.points[code])?.let { (lon, lat) -> view.point(lon, lat, projection) }
        return MapScene(view.aspect.toFloat(), shapes, marker, if (mercator) camera(view) else null)
    }

    /**
     * Only the shape of a plate code, filling the frame, without neighbours or marker (for small
     * thumbnails). The whole country if [code] is null; null if the code has no shape. With
     * [neighbours] the districts around that reach into the frame are drawn too, cut off by it; the
     * frame is not widened for them.
     */
    fun outline(geo: GeoPack, code: String?, aspect: Double = 1.0, neighbours: Boolean = false): MapScene? {
        val own = if (code == null) geo.districts.values.toList() else geo.districtsOf(code)
        if (own.isEmpty()) return null
        val bounds = own.map { it.bounds }.reduce(Bounds::union)
        val projection = EquirectangularProjection((bounds.minLat + bounds.maxLat) / 2)
        val view = view(bounds, projection, aspect, margin = 0.06, minSpan = 0.0)
        val shapes = own.map { SceneShape(it.id, ShapeRole.HIGHLIGHT, view.rings(it, projection)) }
        if (!neighbours || code == null) return MapScene(view.aspect.toFloat(), shapes, null)
        val ownIds = own.map { it.id }.toSet()
        val around = geo.districts.values.filter { it.id !in ownIds && view.touches(it.bounds, projection) }
            .map { SceneShape(it.id, ShapeRole.CONTEXT, view.rings(it, projection)) }
        return MapScene(view.aspect.toFloat(), around + shapes, null)
    }

    /**
     * Only the shapes of several plate codes together (all regular codes of one state), filling the frame;
     * null if none of the codes has a shape.
     */
    fun outline(geo: GeoPack, codes: Set<String>, aspect: Double = 1.0): MapScene? {
        val own = codes.flatMap { geo.districtsOf(it) }.distinctBy { it.id }
        if (own.isEmpty()) return null
        val bounds = own.map { it.bounds }.reduce(Bounds::union)
        val projection = EquirectangularProjection((bounds.minLat + bounds.maxLat) / 2)
        val view = view(bounds, projection, aspect, margin = 0.06, minSpan = 0.0)
        return MapScene(view.aspect.toFloat(), own.map { SceneShape(it.id, ShapeRole.HIGHLIGHT, view.rings(it, projection)) }, null)
    }

    /**
     * The whole country. A district is found when all its plate codes are collected, partial when only
     * some are. Only [countedCodes] count (the regular codes; special and retired ones never make a
     * district incomplete), all codes if null; a district with none of them uses all its codes.
     */
    fun atlas(
        geo: GeoPack, foundCodes: Set<String>, aspect: Double? = null, mercator: Boolean = false,
        countedCodes: Set<String>? = null, focusCodes: Set<String>? = null,
    ): MapScene {
        val all = geo.districts.values
        // With [focusCodes] (the codes of one state) the map shows only that state's districts, fitted to the view; they
        // are drawn by the usual rule (outline: nothing found, hatched: some, filled: all).
        val focus = focusCodes?.flatMap { c -> geo.districtsOf(c).map { it.id } }?.toSet()?.takeIf { it.isNotEmpty() }
        val bounds = all.filter { focus == null || it.id in focus }.map { it.bounds }.reduce(Bounds::union)
        val projection: MapProjection = if (mercator) WebMercatorProjection else EquirectangularProjection((bounds.minLat + bounds.maxLat) / 2)
        val view = view(bounds, projection, aspect, margin = if (focus == null) 0.02 else 0.08, minSpan = 0.0)
        val shapes = all.filter { focus == null || it.id in focus }.map {
            val all = geo.codesOf(it.id)
            val counted = all.filter { c -> countedCodes == null || c in countedCodes }.ifEmpty { all }
            val have = counted.count { c -> c in foundCodes }
            val role = when {
                have == 0 -> ShapeRole.CONTEXT
                have == counted.size -> ShapeRole.FOUND
                else -> ShapeRole.PARTIAL
            }
            SceneShape(it.id, role, view.rings(it, projection))
        }
        return MapScene(view.aspect.toFloat(), shapes, null, if (mercator) camera(view) else null)
    }

    private fun camera(view: View) = SceneCamera(
        WebMercatorProjection.lon(view.x0 + view.width / 2), WebMercatorProjection.lat(view.y0 + view.height / 2), view.width,
    )

    private class View(val x0: Double, val y0: Double, val width: Double, val height: Double) {
        val aspect: Double get() = height / width

        fun touches(b: Bounds, p: MapProjection): Boolean {
            val ax = p.x(b.minLon, b.minLat)
            val bx = p.x(b.maxLon, b.minLat)
            val ay = p.y(b.minLon, b.minLat)
            val by = p.y(b.minLon, b.maxLat)
            return maxOf(ax, bx) >= x0 && minOf(ax, bx) <= x0 + width && maxOf(ay, by) >= y0 && minOf(ay, by) <= y0 + height
        }

        fun point(lon: Double, lat: Double, p: MapProjection) =
            floatArrayOf(((p.x(lon, lat) - x0) / width).toFloat(), ((p.y(lon, lat) - y0) / width).toFloat())

        fun rings(shape: DistrictShape, p: MapProjection): List<FloatArray> = shape.polygons.flatten().map { ring ->
            FloatArray(ring.size * 2).also { out ->
                for (i in 0 until ring.size) {
                    out[2 * i] = ((p.x(ring.lon[i], ring.lat[i]) - x0) / width).toFloat()
                    out[2 * i + 1] = ((p.y(ring.lon[i], ring.lat[i]) - y0) / width).toFloat()
                }
            }
        }
    }

    /** A view around [bounds] with the given proportions (height / width); the atlas keeps its own if null. */
    private fun view(bounds: Bounds, p: MapProjection, aspect: Double?, margin: Double = 0.35, minSpan: Double = MIN_SPAN_DEGREES): View {
        val minX = p.x(bounds.minLon, bounds.minLat)
        val maxX = p.x(bounds.maxLon, bounds.minLat)
        val minY = p.y(bounds.minLon, bounds.maxLat)
        val maxY = p.y(bounds.minLon, bounds.minLat)
        var w = maxOf(maxX - minX, minSpan * if (aspect == null) 0.0 else 1.0)
        var h = maxOf(maxY - minY, minSpan * if (aspect == null) 0.0 else 1.0)
        val cx = (minX + maxX) / 2
        val cy = (minY + maxY) / 2
        w *= 1 + 2 * margin
        h *= 1 + 2 * margin
        if (aspect != null) {
            if (h / w < aspect) h = w * aspect else w = h / aspect
        }
        return View(cx - w / 2, cy - h / 2, w, h)
    }
}
