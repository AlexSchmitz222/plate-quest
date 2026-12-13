// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/** Position on the Web Mercator tile grid: whole tile numbers plus the fraction inside the tile. */
data class TilePoint(val zoom: Int, val x: Double, val y: Double) {
    val tileX: Int get() = floor(x).toInt()
    val tileY: Int get() = floor(y).toInt()
}

object TileMath {
    /** Tile coordinates of a place at [zoom] (OpenStreetMap "slippy map" scheme). */
    fun tileOf(latitude: Double, longitude: Double, zoom: Int): TilePoint {
        val n = (1 shl zoom).toDouble()
        val lat = Math.toRadians(latitude.coerceIn(-85.0511, 85.0511))
        val x = (longitude + 180.0) / 360.0 * n
        val y = (1.0 - ln(tan(lat) + 1.0 / kotlin.math.cos(lat)) / PI) / 2.0 * n
        return TilePoint(zoom, x, y)
    }

    /** Tile numbers wrap around the globe horizontally. */
    fun wrapX(x: Int, zoom: Int): Int = Math.floorMod(x, 1 shl zoom)
}
