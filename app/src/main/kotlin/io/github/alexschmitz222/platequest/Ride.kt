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
import androidx.compose.runtime.remember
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
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** The vehicles of the "pit stop" surprise, seen from above; each has its own sound. */
enum class Vehicle { CAR, SPORTS, MOTORBIKE, TRUCK, POLICE, AMBULANCE, TRACTOR, PEDESTRIAN, BICYCLE, OLDTIMER }

private const val RIDE_SECONDS = 3.2f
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
    val time = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (sound) VehicleSound.play(context, vehicle.ordinal)
        time.animateTo(RIDE_SECONDS + TRAIL_SECONDS, tween(((RIDE_SECONDS + TRAIL_SECONDS) * 1000).toInt(), easing = LinearEasing))
        onDone()
    }
    val trail = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(through.x * size.width, through.y * size.height)
        val half = kotlin.math.sqrt(size.width * size.width + size.height * size.height) / 2f * 1.2f + 40.dp.toPx()
        val dir = Offset(kotlin.math.cos(angle).toFloat(), sin(angle).toFloat())
        fun at(u: Float): Offset = centre + dir * ((2f * u - 1f) * half)
        val head = (time.value / RIDE_SECONDS).coerceAtMost(1f)
        val steps = 80
        val nx = -dir.y * 14.dp.toPx(); val ny = dir.x * 14.dp.toPx()
        // The stripes: short pieces of the line, the older the fainter.
        for (i in 1..steps) {
            val u = head * i / steps
            val alpha = (1f - (time.value - u * RIDE_SECONDS) / TRAIL_SECONDS).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            val a = at(head * (i - 1) / steps)
            val b = at(u)
            for (side in listOf(-1f, 1f)) {
                drawLine(trail.copy(alpha = trail.alpha * alpha), Offset(a.x + nx * side, a.y + ny * side), Offset(b.x + nx * side, b.y + ny * side), 4.dp.toPx(), StrokeCap.Round)
            }
        }
        if (time.value <= RIDE_SECONDS) {
            val p = at(head)
            withTransform({ translate(p.x, p.y); rotate(Math.toDegrees(angle).toFloat(), Offset.Zero) }) { drawVehicle(vehicle, time.value) }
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
private fun DrawScope.drawVehicle(v: Vehicle, t: Float) {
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
            val swing = sin(t * 9f) * 3.5f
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
            val pedal = sin(t * 9f) * 3f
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

/** Plays the sound of [vehicle] (also used by the Ranks page). */
fun playVehicleSound(context: Context, vehicle: Vehicle) = VehicleSound.play(context, vehicle.ordinal)

/** Engine and siren sounds, synthesised (no sound files): a pass-by whose pitch drops as the vehicle goes past. */
private object VehicleSound {
    private const val RATE = 16000
    private val cache = HashMap<Int, ShortArray>()

    // When several vehicles sound at once each gets quieter, so that together they do not clip.
    private val endings = ArrayList<Long>()

    fun play(context: Context, kind: Int) {
        val data = synchronized(cache) { cache.getOrPut(kind) { synth(Vehicle.entries[kind]) } }
        val now = android.os.SystemClock.elapsedRealtime()
        val overlapping = synchronized(endings) { endings.removeAll { it < now }; endings.add(now + (RIDE_SECONDS * 1000).toLong()); endings.size }
        CelebrationSound.playSamples(context, data, RATE, volume = 1f / kotlin.math.sqrt(overlapping.toFloat()))
    }

    /** A buzzing, horn-like wave: [harmonics] overtones, each [rolloff] steeper than 1/h (small = brassy and buzzy). */
    private fun buzz(phase: Double, harmonics: Int, rolloff: Float): Float {
        var s = 0f
        for (h in 1..harmonics) s += sin(phase * h).toFloat() / Math.pow(h.toDouble(), rolloff.toDouble()).toFloat()
        return s
    }

    private fun synth(v: Vehicle): ShortArray {
        val n = (RATE * RIDE_SECONDS).toInt()
        val out = FloatArray(n)
        val noise = Random(v.ordinal + 1)
        var phase = 0.0
        var phase2 = 0.0
        var phase3 = 0.0
        var lowpass = 0f
        var sirenFreq = 0f
        // The bicycle bell: two quick trills ("ring-ring"), each a row of strikes.
        val strikes = ArrayList<Float>()
        if (v == Vehicle.BICYCLE) for (burst in listOf(1.05f, 1.75f)) { var k = 0; while (k < 6) { strikes.add(burst + k / 16f); k++ } }
        for (i in 0 until n) {
            val t = i.toFloat() / RATE
            val u = t / RIDE_SECONDS
            // Loud in the middle, quiet at the edges; the Doppler effect lowers the pitch as it passes.
            val loud = sin(PI * u).toFloat().let { it * it * 0.8f + 0.05f }
            val doppler = 1.12f - 0.24f * u
            val sample: Float = when (v) {
                Vehicle.CAR, Vehicle.SPORTS, Vehicle.MOTORBIKE -> {
                    // Engine: a base note that revs up and a rich stack of overtones.
                    val base = when (v) { Vehicle.CAR -> 70f + 40f * u; Vehicle.SPORTS -> 110f + 220f * (1f - kotlin.math.abs(2f * u - 1f)); else -> 150f + 110f * u }
                    phase += 2 * PI * base * doppler / RATE
                    var s = 0f
                    for (h in 1..6) s += sin(phase * h).toFloat() / h
                    s * 0.55f + (noise.nextFloat() - 0.5f) * 0.15f
                }
                Vehicle.TRUCK -> {
                    // A low diesel rumble and an air horn: two trumpets (about 310 and 420 Hz, as in twin-tone air horns)
                    // blowing together for a second, with the air building up and fading again.
                    phase += 2 * PI * 45f * doppler / RATE
                    var rumble = 0f
                    for (h in 1..5) rumble += sin(phase * h).toFloat() / h
                    val into = t - 1.0f
                    val blast = if (into in 0f..1.15f) minOf(1f, into / 0.05f) * minOf(1f, (1.15f - into) / 0.12f) else 0f
                    phase2 += 2 * PI * 310f * doppler / RATE
                    phase3 += 2 * PI * 420f * doppler / RATE
                    val horn = (buzz(phase2, 9, 0.75f) + buzz(phase3, 9, 0.75f)) * 0.5f
                    lowpass += 0.45f * (horn - lowpass)
                    rumble * 0.35f + lowpass * blast * 1.1f
                }
                Vehicle.POLICE, Vehicle.AMBULANCE -> {
                    // The German "Martinshorn": two notes a pure fourth apart (a' and d'', 435 and 580 Hz; the DIN 14610 range is
                    // 360 to 630 Hz), the police car a little higher and quicker. The notes switch at once, like air trumpets
                    // do; each is a pair of trumpets tuned a few Hz apart, which beats.
                    val police = v == Vehicle.POLICE
                    val period = if (police) 0.75f else 0.95f
                    val target = (if ((t % (2 * period)) < period) (if (police) 465f else 435f) else (if (police) 620f else 580f))
                    sirenFreq += (if (sirenFreq == 0f) 1f else 0.006f) * (target - sirenFreq)
                    val f = sirenFreq * doppler
                    phase += 2 * PI * f / RATE
                    phase2 += 2 * PI * (f + 3.5f) / RATE
                    val horn = (buzz(phase, 8, 0.9f) + 0.8f * buzz(phase2, 8, 0.9f)) * 0.5f
                    lowpass += 0.5f * (horn - lowpass)
                    lowpass * 0.9f
                }
                Vehicle.PEDESTRIAN -> {
                    // Footsteps: soft thuds, three per second.
                    val step = (t * 3f) % 1f
                    val thud = if (step < 0.08f) 1f - step / 0.08f else 0f
                    lowpass += 0.15f * ((noise.nextFloat() - 0.5f) * 2f * thud - lowpass)
                    lowpass * 2.2f
                }
                Vehicle.BICYCLE -> {
                    // A ticking freewheel and a bell: each strike rings with a few inharmonic partials that die away quickly.
                    val tick = if ((t * 14f) % 1f < 0.05f) (noise.nextFloat() - 0.5f) else 0f
                    var ring = 0f
                    for ((k, st) in strikes.withIndex()) {
                        val age = t - st
                        if (age < 0f || age > 0.4f) continue
                        val pitch = if (k % 2 == 0) 1f else 1.06f
                        val decay = kotlin.math.exp(-age * 11f)
                        ring += decay * (sin(2 * PI * 1900f * pitch * age).toFloat() + 0.5f * sin(2 * PI * 4700f * pitch * age).toFloat() + 0.25f * sin(2 * PI * 6900f * pitch * age).toFloat())
                    }
                    tick * 0.5f + ring * 0.5f
                }
                Vehicle.OLDTIMER -> {
                    // A rattling old engine and a klaxon: "ah-oo-ga", three glides in a buzzing, reedy tone.
                    phase += 2 * PI * (48f + 14f * u) * doppler / RATE
                    var s = 0f
                    for (h in 1..4) s += sin(phase * h).toFloat() / h
                    val into = (t - 1.05f) / 0.85f
                    var horn = 0f
                    if (into in 0f..1f) {
                        val freq = when {
                            into < 0.3f -> 250f + 90f * (into / 0.3f)
                            into < 0.65f -> 340f - 130f * ((into - 0.3f) / 0.35f)
                            else -> 210f + 100f * ((into - 0.65f) / 0.35f)
                        }
                        phase2 += 2 * PI * freq * doppler / RATE
                        val envelope = minOf(1f, into / 0.04f) * minOf(1f, (1f - into) / 0.08f)
                        horn = buzz(phase2, 10, 0.6f) * 0.5f * envelope
                        // The reed rattles.
                        horn *= 0.8f + 0.2f * square(2 * PI * 70f * t)
                    }
                    s * 0.4f + (noise.nextFloat() - 0.5f) * 0.15f + horn
                }
                Vehicle.TRACTOR -> {
                    // A slow chugging: pulses at about 11 per second through the low-pass.
                    val pulse = if ((t * 11f) % 1f < 0.3f) 1f else 0f
                    lowpass += 0.25f * ((pulse * 2f - 1f + (noise.nextFloat() - 0.5f) * 0.6f) - lowpass)
                    lowpass * 1.4f
                }
            }
            out[i] = sample * loud
        }
        // The same loudness for every vehicle, then softly limited so that nothing clips.
        val peak = out.maxOf { kotlin.math.abs(it) }.coerceAtLeast(0.001f)
        return ShortArray(n) { (kotlin.math.tanh(out[it] / peak * 1.1f) * Short.MAX_VALUE * 0.4f).toInt().toShort() }
    }

    private fun square(x: Double): Float = if (sin(x) >= 0) 1f else -1f
}
