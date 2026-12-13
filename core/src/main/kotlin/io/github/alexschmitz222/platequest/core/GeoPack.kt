// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** A closed ring of a district outline, in degrees (longitude [lon], latitude [lat]). */
class Ring(val lon: DoubleArray, val lat: DoubleArray) {
    val size: Int get() = lon.size
}

/** Bounding box in degrees. */
data class Bounds(val minLon: Double, val minLat: Double, val maxLon: Double, val maxLat: Double) {
    fun union(other: Bounds) = Bounds(
        minOf(minLon, other.minLon), minOf(minLat, other.minLat),
        maxOf(maxLon, other.maxLon), maxOf(maxLat, other.maxLat),
    )

    fun intersects(other: Bounds) =
        minLon <= other.maxLon && maxLon >= other.minLon && minLat <= other.maxLat && maxLat >= other.minLat
}

/** The outline of one district: polygons, each with an outer ring followed by its holes. */
class DistrictShape(val id: String, val name: String, val polygons: List<List<Ring>>) {
    val bounds: Bounds by lazy {
        var b: Bounds? = null
        for (ring in polygons.flatten()) {
            val r = Bounds(ring.lon.min(), ring.lat.min(), ring.lon.max(), ring.lat.max())
            b = b?.union(r) ?: r
        }
        b ?: Bounds(0.0, 0.0, 0.0, 0.0)
    }
}

/**
 * Offline map data of one country, as written by `tools/packs/build_geo_*.py`: simplified district
 * outlines, which districts a plate code stands for, and the marker position of its origin town.
 * Pure geometry: how it is drawn (and on which base map) is up to the front end.
 */
class GeoPack(
    val country: String,
    val attribution: String,
    val districts: Map<String, DistrictShape>,
    /** Plate code -> ids of its districts. */
    val codes: Map<String, List<String>>,
    /** Plate code -> (longitude, latitude) of the origin town. */
    val points: Map<String, Pair<Double, Double>>,
) {
    /** The districts a plate code stands for. */
    fun districtsOf(code: String): List<DistrictShape> = codes[code].orEmpty().mapNotNull { districts[it] }

    private val codesByDistrict: Map<String, List<String>> by lazy {
        codes.entries.flatMap { (code, ids) -> ids.map { it to code } }.groupBy({ it.first }, { it.second })
    }

    /** The plate codes that stand for a district (usually one; special codes may share it). */
    fun codesOf(districtId: String): List<String> = codesByDistrict[districtId].orEmpty()

    companion object {
        fun parse(text: String): GeoPack {
            val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("geo pack must be an object")
            if ((root["version"] as? Double)?.toInt() != 1) throw JsonException("unsupported geo pack version")
            val scale = (root["scale"] as? Double) ?: throw JsonException("missing scale")
            fun ring(flat: List<*>): Ring {
                val n = flat.size / 2
                val lon = DoubleArray(n)
                val lat = DoubleArray(n)
                var x = 0.0
                var y = 0.0
                for (i in 0 until n) {
                    x += flat[2 * i] as Double
                    y += flat[2 * i + 1] as Double
                    lon[i] = x / scale
                    lat[i] = y / scale
                }
                return Ring(lon, lat)
            }
            val districts = (root["districts"] as? List<*> ?: throw JsonException("missing districts")).map {
                val d = it as? Map<*, *> ?: throw JsonException("district must be an object")
                DistrictShape(
                    d["id"] as? String ?: throw JsonException("missing id"),
                    d["name"] as? String ?: "",
                    (d["polygons"] as? List<*> ?: throw JsonException("missing polygons")).map { polygon ->
                        (polygon as List<*>).map { ring(it as List<*>) }
                    },
                )
            }.associateBy { it.id }
            val codes = (root["codes"] as? Map<*, *> ?: emptyMap<Any, Any>()).entries.associate { (k, v) ->
                k as String to (v as List<*>).map { it as String }
            }
            val points = (root["points"] as? Map<*, *> ?: emptyMap<Any, Any>()).entries.associate { (k, v) ->
                val p = v as List<*>
                k as String to ((p[0] as Double) / scale to (p[1] as Double) / scale)
            }
            return GeoPack(root["country"] as? String ?: "", root["attribution"] as? String ?: "", districts, codes, points)
        }
    }
}
