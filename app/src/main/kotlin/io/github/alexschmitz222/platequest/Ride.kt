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
import io.github.alexschmitz222.platequest.core.VehicleSynth
import io.github.alexschmitz222.platequest.core.FOOT_AHEAD
import io.github.alexschmitz222.platequest.core.FOOT_ASIDE
import io.github.alexschmitz222.platequest.core.footstepSide
import io.github.alexschmitz222.platequest.core.footstepTime
import io.github.alexschmitz222.platequest.core.legPhase
import io.github.alexschmitz222.platequest.core.rideHalfLength
import io.github.alexschmitz222.platequest.core.trailSeconds
import io.github.alexschmitz222.platequest.core.tyreSides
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

/** A small vehicle seen from above, nose down (as it drives along the road of the rank page). [t] makes the lights blink. */
@Composable
fun VehicleIcon(vehicle: Vehicle, t: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ translate(size.width / 2f, size.height / 2f); rotate(90f, Offset.Zero); scale(if (vehicle == Vehicle.MOTORBIKE) 1.9f else if (vehicle == Vehicle.PEDESTRIAN || vehicle == Vehicle.BICYCLE) 1.7f else 0.9f, if (vehicle == Vehicle.MOTORBIKE) 1.9f else if (vehicle == Vehicle.PEDESTRIAN || vehicle == Vehicle.BICYCLE) 1.7f else 0.9f, Offset.Zero) }) { drawVehicle(vehicle, t) }
    }
}

private val BLACK = Color(0xFF1B1B1B)
private val GLASS = Color(0xFF263544)

/** One rectangle centred on ([cx], [cy]) in dp units of the vehicle's own frame, which faces to the right. */
private fun DrawScope.part(cx: Float, cy: Float, w: Float, h: Float, color: Color, corner: Float = 2f) {
    val u = density * SCALE
    drawRoundRect(color, Offset((cx - w / 2) * u, (cy - h / 2) * u), Size(w * u, h * u), CornerRadius(corner * u))
}

private fun DrawScope.wheels(axles: List<Float>, track: Float, w: Float = 9f, h: Float = 4f) =
    axles.forEach { x -> part(x, -track / 2, w, h, BLACK, 1.5f); part(x, track / 2, w, h, BLACK, 1.5f) }

/** A vehicle from above, about 3 cm long, drawn from simple shapes (no image files). */
private fun DrawScope.drawVehicle(v: Vehicle, t: Float, coast: Boolean = false) {
    val blink = (t * 6f).toInt() % 2 == 0
    // A soft shadow under everything.
    when (v) {
        Vehicle.PEDESTRIAN -> part(0f, 1f, 14f, 22f, Color.Black.copy(alpha = 0.2f), 7f)
        Vehicle.BICYCLE -> part(0f, 1f, 30f, 14f, Color.Black.copy(alpha = 0.2f), 7f)
        else -> part(1f, 2f, if (v == Vehicle.TRUCK) 58f else 50f, if (v == Vehicle.MOTORBIKE) 10f else 28f, Color.Black.copy(alpha = 0.2f), 8f)
    }
    when (v) {
        Vehicle.CAR, Vehicle.POLICE -> {
            wheels(listOf(-13f, 13f), 24f)
            part(0f, 0f, 46f, 22f, if (v == Vehicle.POLICE) Color.White else Color(0xFF2E7DD1), 7f)
            if (v == Vehicle.POLICE) { part(-6f, 0f, 14f, 22f, Color(0xFF1B3A8A), 2f); part(0f, 0f, 46f, 3f, Color(0xFF1B3A8A), 0f) }
            part(9f, 0f, 9f, 17f, GLASS, 3f)
            part(-13f, 0f, 6f, 16f, GLASS, 3f)
            part(-2f, 0f, 14f, 16f, if (v == Vehicle.POLICE) Color(0xFFE8EDF2) else Color(0xFF5BA0E8), 3f)
            if (v == Vehicle.POLICE) { part(-2f, -5f, 5f, 6f, if (blink) Color(0xFFFF3B30) else Color(0xFF7A1E1A), 1f); part(-2f, 5f, 5f, 6f, if (blink) Color(0xFF1B3A8A) else Color(0xFF3D8BFF), 1f) }
        }
        Vehicle.SPORTS -> {
            wheels(listOf(-15f, 16f), 22f, 10f, 5f)
            part(0f, 0f, 52f, 16f, Color(0xFFE03131), 8f)
            part(20f, 0f, 14f, 6f, Color(0xFFE03131), 3f)
            part(-24f, 0f, 4f, 24f, Color(0xFF8B1A1A), 1f)
            part(-2f, 0f, 24f, 3f, Color.White, 0f)
            part(-3f, 0f, 10f, 9f, GLASS, 4f)
        }
        Vehicle.MOTORBIKE -> {
            part(-11f, 0f, 10f, 4f, BLACK, 2f); part(11f, 0f, 10f, 4f, BLACK, 2f)   // wheels
            part(0f, 0f, 26f, 6f, Color(0xFFC2410C), 3f)                              // frame and tank
            part(10f, 0f, 3f, 20f, Color(0xFF444444), 1.5f)                           // handlebar
            part(1f, -6.5f, 5f, 3f, Color(0xFF263544), 1.5f); part(1f, 6.5f, 5f, 3f, Color(0xFF263544), 1.5f) // arms
            part(-3f, 0f, 8f, 16f, Color(0xFF2E7DD1), 4f)                             // rider
            drawCircle(Color(0xFFFFB703), 4.5f * density * SCALE, Offset(-1f * density * SCALE, 0f)) // helmet
        }
        Vehicle.TRUCK -> {
            wheels(listOf(-22f, -10f, 14f), 26f)
            part(-12f, 0f, 38f, 26f, Color(0xFFB0B7BF), 3f)
            part(17f, 0f, 16f, 22f, Color(0xFFE8A100), 4f)
            part(21f, 0f, 6f, 17f, GLASS, 2f)
        }
        Vehicle.AMBULANCE -> {
            wheels(listOf(-14f, 14f), 25f)
            part(0f, 0f, 50f, 24f, Color.White, 5f)
            part(15f, 0f, 9f, 18f, GLASS, 3f)
            part(-8f, 0f, 14f, 4f, Color(0xFFD62828), 0f); part(-8f, 0f, 4f, 14f, Color(0xFFD62828), 0f)
            part(4f, -8f, 5f, 5f, if (blink) Color(0xFF3D8BFF) else Color(0xFF1B3A8A), 1f)
            part(4f, 8f, 5f, 5f, if (blink) Color(0xFF1B3A8A) else Color(0xFF3D8BFF), 1f)
        }
        Vehicle.PEDESTRIAN -> {
            val swing = sin(legPhase(v, t)) * 3.5f
            part(5f + swing, -4f, 8f, 4f, Color(0xFF263544), 2f); part(5f - swing, 4f, 8f, 4f, Color(0xFF263544), 2f) // shoes
            part(-1f, 0f, 9f, 18f, Color(0xFF2E7DD1), 4f)                                                              // jacket
            part(-5f, 0f, 5f, 11f, Color(0xFFC2410C), 2f)                                                              // backpack
            part(2f - swing / 2f, -10f, 7f, 3f, Color(0xFF2E7DD1), 1.5f); part(2f + swing / 2f, 10f, 7f, 3f, Color(0xFF2E7DD1), 1.5f) // arms
            drawCircle(Color(0xFFF2C9A0), 5f * density * SCALE, Offset(1f * density * SCALE, 0f))                      // head
            drawCircle(Color(0xFF5B3A1E), 3.2f * density * SCALE, Offset(-0.5f * density * SCALE, 0f))                 // hair
        }
        Vehicle.BICYCLE -> {
            part(-11f, 0f, 12f, 3f, BLACK, 1.5f); part(11f, 0f, 12f, 3f, BLACK, 1.5f)                                   // wheels
            part(0f, 0f, 24f, 2f, Color(0xFFC2410C), 1f)                                                                // frame
            part(10f, 0f, 2.5f, 17f, Color(0xFF444444), 1.2f)                                                           // handlebar
            val pedal = sin(legPhase(v, t, coast)) * 3f
            part(-2f + pedal, -4f, 7f, 3f, Color(0xFF263544), 1.5f); part(-2f - pedal, 4f, 7f, 3f, Color(0xFF263544), 1.5f) // legs
            part(-1f, 0f, 8f, 14f, Color(0xFF3A9D3A), 4f)                                                               // rider
            part(5f, -6f, 6f, 2.5f, Color(0xFF3A9D3A), 1.2f); part(5f, 6f, 6f, 2.5f, Color(0xFF3A9D3A), 1.2f)           // arms
            drawCircle(Color(0xFFE03131), 4.5f * density * SCALE, Offset(-1f * density * SCALE, 0f))                    // helmet
        }
        Vehicle.OLDTIMER -> {
            wheels(listOf(-16f, 17f), 27f, 10f, 5f)
            part(0f, 0f, 54f, 20f, Color(0xFFD4A017), 7f)                                                               // body
            part(15f, 0f, 22f, 14f, Color(0xFFB8860B), 5f)                                                              // bonnet
            part(25f, 0f, 3f, 11f, Color(0xFFE5E5E5), 1.2f)                                                             // grille
            part(3f, 0f, 3f, 17f, GLASS, 1.5f)                                                                          // windscreen
            part(-8f, 0f, 17f, 15f, Color(0xFFF5E6B3), 4f)                                                              // seats
            part(-22f, 0f, 6f, 14f, Color(0xFFB8860B), 3f)                                                              // boot
            part(14f, -12f, 8f, 4f, Color(0xFF8B6508), 2f); part(14f, 12f, 8f, 4f, Color(0xFF8B6508), 2f)               // mudguards
        }
        Vehicle.TRACTOR -> {
            part(-12f, -12f, 14f, 6f, BLACK, 2f); part(-12f, 12f, 14f, 6f, BLACK, 2f)
            part(14f, -9f, 7f, 4f, BLACK, 1.5f); part(14f, 9f, 7f, 4f, BLACK, 1.5f)
            part(8f, 0f, 26f, 14f, Color(0xFF3A9D3A), 4f)
            part(-8f, 0f, 14f, 16f, Color(0xFF2B7A2B), 3f)
            part(-8f, 0f, 10f, 12f, Color(0xFFFFD166), 2f)
        }
    }
}

/** Plays the sound of [vehicle] (also used by the Ranks page); now and then the bicycle honks instead of ringing. */
fun playVehicleSound(context: Context, vehicle: Vehicle): android.media.AudioTrack? = VehicleSound.start(context, vehicle)

/** Plays the synthesised sounds of [VehicleSynth]. */
private object VehicleSound {
    private val cache = HashMap<Pair<Vehicle, Boolean>, ShortArray>()

    // When several vehicles sound at once each gets quieter, so that together they do not clip.
    private val endings = ArrayList<Long>()

    /** Starts the sound of [vehicle] (the bicycle now and then honks instead of ringing); returns the track to read its clock from. */
    fun start(context: Context, vehicle: Vehicle): android.media.AudioTrack? = play(context, vehicle, vehicle == Vehicle.BICYCLE && Random.nextInt(5) == 0)

    fun play(context: Context, vehicle: Vehicle, rare: Boolean): android.media.AudioTrack? {
        val data = synchronized(cache) { cache.getOrPut(vehicle to rare) { VehicleSynth.synth(vehicle, rare) } }
        val now = android.os.SystemClock.elapsedRealtime()
        val overlapping = synchronized(endings) { endings.removeAll { it < now }; endings.add(now + (rideSeconds(vehicle) * 1000).toLong()); endings.size }
        return CelebrationSound.playSamples(context, data, VehicleSynth.RATE, volume = 1f / kotlin.math.sqrt(overlapping.toFloat()))
    }
}
