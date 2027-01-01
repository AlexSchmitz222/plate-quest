// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.VehiclePart
import io.github.alexschmitz222.platequest.core.VehicleSynth
import io.github.alexschmitz222.platequest.core.FOOT_AHEAD
import io.github.alexschmitz222.platequest.core.FOOT_ASIDE
import io.github.alexschmitz222.platequest.core.footstepSide
import io.github.alexschmitz222.platequest.core.footstepTime
import io.github.alexschmitz222.platequest.core.rideHalfLength
import io.github.alexschmitz222.platequest.core.trailSeconds
import io.github.alexschmitz222.platequest.core.tyreSides
import io.github.alexschmitz222.platequest.core.vehicleParts
import io.github.alexschmitz222.platequest.core.rideProgress
import io.github.alexschmitz222.platequest.core.rideReached
import io.github.alexschmitz222.platequest.core.rideSeconds
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The vehicles of the "pit stop" surprise, seen from above; each has its own sound (see [VehicleSynth]). */
typealias Vehicle = io.github.alexschmitz222.platequest.core.Vehicle

private const val TRAIL_SECONDS = 1.3f

/** The vehicles are drawn in units of 1.35 dp. */
private const val SCALE = 1.35f

/**
 * Starts a vehicle for every [trigger] past [played] ([onPlayed] records it, so that a rebuilt screen does not
 * start it again). Several can drive at the same time.
 */
@Composable
fun Rides(trigger: Int, played: Int, request: (Int) -> Pair<Int?, Boolean>, onPlayed: (Int) -> Unit) {
    val active = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    LaunchedEffect(trigger) {
        if (trigger > played) { onPlayed(trigger); for (id in maxOf(played + 1, trigger - 20)..trigger) active.add(id) }
    }
    active.toList().forEach { id -> androidx.compose.runtime.key(id) { val (vehicle, sound) = request(id); Ride(id, vehicle, sound) { active.remove(id) } } }
}

/**
 * A random vehicle, seen from above, drives a straight line across the screen in a random direction and leaves
 * two tyre stripes that fade away after a moment, with a matching engine (or siren) sound if [sound] is on.
 * Nothing is drawn when animations are turned off.
 */
@Composable
private fun Ride(trigger: Int, chosen: Int?, sound: Boolean, onDone: () -> Unit) {
    val context = LocalContext.current
    val scale = remember(trigger) { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
    if (scale == 0f) { LaunchedEffect(trigger) { onDone() }; return }
    val vehicle = remember(trigger) { chosen?.let { Vehicle.entries[it % Vehicle.entries.size] } ?: Vehicle.entries.random() }
    // A random direction through a point near the middle; the ends lie outside the screen (as fractions of the half diagonal).
    val angle = remember(trigger) { Random.nextDouble(0.0, 2 * PI) }
    val through = remember(trigger) { Offset(0.35f + Random.nextFloat() * 0.3f, 0.35f + Random.nextFloat() * 0.3f) }
    var time by remember(trigger) { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val ride = rideSeconds(vehicle)
    LaunchedEffect(trigger) {
        // The picture follows the sound: the clock starts when the phone really starts to play (the output has a delay of its
        // own), so that steps, shifts and horns fall where they are drawn.
        val track = if (sound) VehicleSound.start(context, vehicle) else null
        val requested = System.nanoTime()
        var start = if (track == null) requested else -1L
        val stamp = android.media.AudioTimestamp()
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            if (start < 0) {
                if (runCatching { track!!.getTimestamp(stamp) }.getOrDefault(false)) start = stamp.nanoTime - stamp.framePosition * 1_000_000_000L / VehicleSynth.RATE
                else if (now - requested > 600_000_000L) start = requested
            }
            time = if (start < 0) 0f else (now - start) / 1e9f
            if (time >= ride + trailSeconds(vehicle)) break
        }
        onDone()
    }
    val trail = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(through.x * size.width, through.y * size.height)
        val dir = Offset(kotlin.math.cos(angle).toFloat(), sin(angle).toFloat())
        // The ends of the line lie just outside the screen, so that the whole ride is seen (and heard) on it.
        val half = rideHalfLength(size.width, size.height, centre.x, centre.y, dir.x, dir.y, 50.dp.toPx())
        fun at(u: Float): Offset = centre + dir * ((2f * u - 1f) * half)
        val head = rideProgress(vehicle, (time / ride).coerceAtMost(1f))
        val steps = 80
        val nx = -dir.y * 14.dp.toPx(); val ny = dir.x * 14.dp.toPx()
        if (vehicle == Vehicle.PEDESTRIAN) {
            // Footprints instead of stripes, where each foot came down (in step with the sound), the older the fainter.
            val unit = SCALE * density
            var k = 0
            while (footstepTime(k) <= minOf(time, ride)) {
                val alpha = (1f - (time - footstepTime(k)) / trailSeconds(vehicle)).coerceIn(0f, 1f)
                if (alpha > 0f) {
                    val side = footstepSide(k)
                    val step = at(rideProgress(vehicle, footstepTime(k) / ride))
                    val foot = Offset(step.x + dir.x * FOOT_AHEAD * unit - dir.y * side * FOOT_ASIDE * unit, step.y + dir.y * FOOT_AHEAD * unit + dir.x * side * FOOT_ASIDE * unit)
                    withTransform({ translate(foot.x, foot.y); rotate(Math.toDegrees(angle).toFloat(), Offset.Zero) }) {
                        drawRoundRect(trail.copy(alpha = trail.alpha * alpha * 1.3f), Offset(-4f * unit, -2f * unit), Size(8f * unit, 4f * unit), CornerRadius(2f * unit))
                    }
                }
                k++
            }
        }
        // The stripes: short pieces of the line, the older the fainter.
        if (vehicle != Vehicle.PEDESTRIAN) for (i in 1..steps) {
            val u = head * i / steps
            val alpha = (1f - (time - rideReached(vehicle, u) * ride) / TRAIL_SECONDS).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            val a = at(head * (i - 1) / steps)
            val b = at(u)
            for (side in tyreSides(vehicle)) {
                drawLine(trail.copy(alpha = trail.alpha * alpha), Offset(a.x + nx * side, a.y + ny * side), Offset(b.x + nx * side, b.y + ny * side), 4.dp.toPx(), StrokeCap.Round)
            }
        }
        if (time <= ride) {
            val p = at(head)
            withTransform({ translate(p.x, p.y); rotate(Math.toDegrees(angle).toFloat(), Offset.Zero) }) { drawVehicle(vehicle, time, coast = true) }
        }
    }
}

/**
 * The vehicle of a rank: on foot, by bike, tractor, car, lorry, sports car, and a golden classic car at the goal.
 * With [surprise] the car turns into a police car and the lorry into an ambulance.
 */
fun rankVehicle(rank: Int, surprise: Boolean = false): Vehicle = when (rank) {
    0 -> Vehicle.PEDESTRIAN
    1 -> Vehicle.BICYCLE
    2 -> Vehicle.TRACTOR
    3 -> if (surprise) Vehicle.POLICE else Vehicle.CAR
    4 -> if (surprise) Vehicle.AMBULANCE else Vehicle.TRUCK
    5 -> Vehicle.SPORTS
    else -> Vehicle.OLDTIMER
}

private fun DrawScope.drawVehicle(v: Vehicle, t: Float, coast: Boolean = false) = drawParts(vehicleParts(v, t, coast))

/** Draws the parts of a vehicle around the current origin. */
internal fun DrawScope.drawParts(parts: List<VehiclePart>) {
    val u = density * SCALE
    for (p in parts) drawRoundRect(Color(p.colour), Offset((p.x - p.width / 2) * u, (p.y - p.height / 2) * u), Size(p.width * u, p.height * u), CornerRadius(p.corner * u))
}

/** Plays the sound of [vehicle] (also used by the Ranks page); now and then the bicycle honks instead of ringing. */
fun playVehicleSound(context: Context, vehicle: Vehicle): android.media.AudioTrack? = VehicleSound.start(context, vehicle)

/** Makes the sound of [vehicle] ahead of time, which takes a moment; off the main thread. */
fun prepareVehicleSound(vehicle: Vehicle) = VehicleSound.prepare(vehicle)

/** Plays the synthesised sounds of [VehicleSynth]. */
private object VehicleSound {
    private val cache = HashMap<Pair<Vehicle, Boolean>, ShortArray>()

    // When several vehicles sound at once each gets quieter, so that together they do not clip.
    private val endings = ArrayList<Long>()

    /** Starts the sound of [vehicle] (the bicycle now and then honks instead of ringing); returns the track to read its clock from. */
    fun start(context: Context, vehicle: Vehicle): android.media.AudioTrack? = play(context, vehicle, vehicle == Vehicle.BICYCLE && Random.nextInt(5) == 0)

    fun prepare(vehicle: Vehicle) { samples(vehicle, false); if (vehicle == Vehicle.BICYCLE) samples(vehicle, true) }

    private fun samples(vehicle: Vehicle, rare: Boolean): ShortArray = synchronized(cache) { cache.getOrPut(vehicle to rare) { VehicleSynth.synth(vehicle, rare) } }

    fun play(context: Context, vehicle: Vehicle, rare: Boolean): android.media.AudioTrack? {
        val data = samples(vehicle, rare)
        val now = android.os.SystemClock.elapsedRealtime()
        val overlapping = synchronized(endings) { endings.removeAll { it < now }; endings.add(now + (rideSeconds(vehicle) * 1000).toLong()); endings.size }
        return CelebrationSound.playSamples(context, data, VehicleSynth.RATE, volume = 1f / kotlin.math.sqrt(overlapping.toFloat()))
    }
}
