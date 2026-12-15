// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.math.pow

/** The inner gear changes of the sports car and the motorbike as parts of their ride (the throttle is lifted around them). */
fun gearEdges(bike: Boolean) = if (bike) floatArrayOf(0f, 0.3f, 0.62f, 1f) else floatArrayOf(0f, 0.45f, 1f)

/** Seconds on each side of a gear change in which the vehicle does not accelerate. */
const val SHIFT_PAUSE = 0.1f

private const val STEPS = 2000

/**
 * The way along the line (0 to 1) of the accelerating vehicles at [STEPS] equal steps of their ride: the speed starts at
 * 30 % of the final one, rises (more in each gear than in the one before) and drops a little while the driver shifts.
 */
private val accelerating: Map<Vehicle, FloatArray> = listOf(Vehicle.SPORTS, Vehicle.MOTORBIKE).associateWith { v ->
    val ride = rideSeconds(v)
    val shifts = gearEdges(v == Vehicle.MOTORBIKE).let { e -> (1 until e.size - 1).map { e[it] } }
    // Seen from above the vehicle should look as if it keeps getting faster, so each gear pulls harder than the one before
    // (with the usual weaker pull in the high gears it looked as if it were slowing down).
    val pull = if (v == Vehicle.MOTORBIKE) floatArrayOf(1.4f, 2.4f, 4.0f) else floatArrayOf(1.6f, 3.6f)
    var speed = 0.3f
    var pos = 0f
    val table = FloatArray(STEPS + 1)
    for (i in 1..STEPS) {
        val tau = i.toFloat() / STEPS
        // While shifting the vehicle does not accelerate and loses a little speed.
        if (shifts.none { kotlin.math.abs(tau - it) * ride < SHIFT_PAUSE }) speed += 1f / STEPS * pull[shifts.count { it < tau }] else speed *= kotlin.math.exp(-1.0f * ride / STEPS)
        pos += speed / STEPS
        table[i] = pos
    }
    FloatArray(STEPS + 1) { table[it] / pos }
}

/** How far along the road a vehicle is after [tau] of its ride (0 to 1): the fast ones accelerate, the bicycle slows down. */
fun rideProgress(v: Vehicle, tau: Float): Float {
    val table = accelerating[v]
    return when {
        table != null -> {
            val x = tau.coerceIn(0f, 1f) * STEPS
            val i = minOf(x.toInt(), STEPS - 1)
            table[i] + (table[i + 1] - table[i]) * (x - i)
        }
        v == Vehicle.BICYCLE -> 1f - (1f - tau).pow(1.5f)
        else -> tau
    }
}

/** The inverse of [rideProgress]: after which part of its ride a vehicle has reached [pos]. */
fun rideReached(v: Vehicle, pos: Float): Float {
    val table = accelerating[v]
    return when {
        table != null -> {
            var lo = 0
            var hi = STEPS
            while (hi - lo > 1) { val mid = (lo + hi) / 2; if (table[mid] <= pos) lo = mid else hi = mid }
            val span = table[hi] - table[lo]
            (lo + if (span > 0f) (pos - table[lo]) / span else 0f) / STEPS
        }
        v == Vehicle.BICYCLE -> 1f - (1f - pos).pow(1f / 1.5f)
        else -> pos
    }
}

/**
 * Half the length of the line a vehicle drives along: a line through ([cx], [cy]) in the direction ([dx], [dy]) in a screen of
 * [w] x [h], long enough that both ends lie just outside the screen ([margin] beyond the edge).
 */
fun rideHalfLength(w: Float, h: Float, cx: Float, cy: Float, dx: Float, dy: Float, margin: Float): Float {
    fun toEdge(sx: Float, sy: Float): Float {
        val tx = if (sx > 1e-4f) (w - cx) / sx else if (sx < -1e-4f) cx / -sx else Float.MAX_VALUE
        val ty = if (sy > 1e-4f) (h - cy) / sy else if (sy < -1e-4f) cy / -sy else Float.MAX_VALUE
        return minOf(tx, ty)
    }
    return maxOf(toEdge(dx, dy), toEdge(-dx, -dy)) + margin
}

/**
 * The phase of the swinging legs after [t] seconds: the walker's legs swing steadily; with [coast] the cyclist pedals for the
 * first two seconds, slower and slower, and then lets the bicycle roll (the sound is a freewheel).
 */
fun legPhase(v: Vehicle, t: Float, coast: Boolean = false): Float =
    if (v == Vehicle.BICYCLE && coast) 9f * (minOf(t, 2f) - minOf(t, 2f) * minOf(t, 2f) / 4f) else 9f * t

/** The sides of the line on which a vehicle leaves a tyre stripe: one for the single-track vehicles, two for the others. */
fun tyreSides(v: Vehicle): List<Float> = if (v == Vehicle.MOTORBIKE || v == Vehicle.BICYCLE) listOf(0f) else listOf(-1f, 1f)

/** The time (seconds) at which the walker puts down a foot for the [k]-th time: whenever the swing of the legs is at its end. */
fun footstepTime(k: Int): Float = (k + 0.5f) * Math.PI.toFloat() / 9f

/** The side of the foot of the [k]-th step (the sides of the line as in [tyreSides]): they alternate. */
fun footstepSide(k: Int): Float = if (k % 2 == 0) -1f else 1f

/** How far ahead of the middle of the walker the foot lands and how far to the side, in drawing units. */
const val FOOT_AHEAD = 8.5f
const val FOOT_ASIDE = 4f

/** How long the marks of a vehicle stay (seconds); the walker's footprints stay longer, as he is slow. */
fun trailSeconds(v: Vehicle): Float = if (v == Vehicle.PEDESTRIAN) 3.5f else 1.3f
