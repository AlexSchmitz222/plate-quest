// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlin.math.round

/**
 * The optional place of a find. Only the last position the system already knows is read (no new
 * fix, no tracking, no network from this app), and it is rounded to two decimals, about a
 * kilometre, before it is stored.
 */
object LocationHelper {
    private const val MAX_AGE_MILLIS = 6 * 60 * 60 * 1000L

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Rounded (latitude, longitude) of the newest known position, or null if there is none. */
    @Suppress("MissingPermission")
    fun lastKnown(context: Context): Pair<Double, Double>? {
        if (!hasPermission(context)) return null
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val now = System.currentTimeMillis()
        val best = runCatching {
            manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }
                .filter { now - it.time < MAX_AGE_MILLIS }.maxByOrNull { it.time }
        }.getOrNull() ?: return null
        return round2(best.latitude) to round2(best.longitude)
    }

    private fun round2(v: Double) = round(v * 100) / 100
}
