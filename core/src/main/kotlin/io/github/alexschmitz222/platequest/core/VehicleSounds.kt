// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** The vehicles of the rides and of the Ranks page. */
enum class Vehicle { CAR, SPORTS, MOTORBIKE, TRUCK, POLICE, AMBULANCE, TRACTOR, PEDESTRIAN, BICYCLE, OLDTIMER }

/** Seconds a vehicle takes to cross the screen: slower for slower vehicles (squeezed, so that a walker does not take a minute). */
fun rideSeconds(v: Vehicle): Float = when (v) {
    Vehicle.PEDESTRIAN -> 8f
    Vehicle.BICYCLE -> 6.5f
    Vehicle.TRACTOR -> 5f
    Vehicle.OLDTIMER -> 4f
    Vehicle.TRUCK -> 3.4f
    Vehicle.AMBULANCE -> 3f
    Vehicle.CAR -> 2.8f
    Vehicle.POLICE -> 2.6f
    Vehicle.MOTORBIKE -> 2.6f
    Vehicle.SPORTS -> 3f
}

/**
 * The sounds of the vehicles, synthesised (no sound files): a pass-by as long as the ride. The horns and the siren follow
 * recordings of the real things (German ambulance two-tone horn, an air horn, a bicycle bell and a squeeze horn): their
 * notes, their rhythm and the strength of their overtones.
 */
object VehicleSynth {
    const val RATE = 22050

    /** Overtones of one note: [weights] for the 1st, 2nd, ... harmonic of [f0]; nothing above the limit of the sample rate. */
    private fun additive(phase: Double, f0: Float, weights: FloatArray): Float {
        var s = 0f
        for (h in 1..weights.size) { if (h * f0 > 10000f) break; s += weights[h - 1] * sin(phase * h).toFloat() }
        return s
    }

    /** A horn's resonance as seen in the ambulance recording: little at the fundamental, a lot around 1.7 kHz, some at 3.5 kHz. */
    private fun hornResonance(frequency: Float): Float =
        0.1f + 0.75f * exp(-((frequency - 450f) / 350f).pow(2)) + exp(-((frequency - 1650f) / 420f).pow(2)) + 0.3f * exp(-((frequency - 3500f) / 600f).pow(2))

    private fun gate(t: Float, from: Float, to: Float, attack: Float, release: Float): Float =
        if (t < from || t > to) 0f else minOf(1f, (t - from) / attack, (to - t) / release)

    private val AIR_HORN = floatArrayOf(1.5f, 1.2f, .5f, .9f, .25f, .31f, .24f, .37f, .07f, .07f, .07f, .08f, .11f, .13f)
    private val POLICE_HORN = floatArrayOf(.9f, 1f, .45f, .25f, .12f, .06f)
    private val SQUEEZE_LOW = floatArrayOf(.2f, .53f, 1f, .14f, .16f, .51f, .38f, .64f, .11f, .48f)
    private val SQUEEZE_HIGH = floatArrayOf(1f, .1f, .02f, .03f)

    /** [rare]: a rare surprise instead of the usual sound: the bicycle honks like a squeeze horn. */
    fun synth(v: Vehicle, rare: Boolean = false, events: MutableList<Pair<Float, String>>? = null): ShortArray {
        val seconds = rideSeconds(v)
        val n = (RATE * seconds).toInt()
        val out = FloatArray(n)
        // The quiet sounds of the bicycle (chain, ticks) are kept apart so that they are equally loud with the bell and the horn.
        val quiet = FloatArray(n)
        val noise = Random(v.ordinal + 1)
        // For the sync tool: when the notable things happen (seconds from the start).
        if (events != null) when (v) {
            Vehicle.TRUCK -> { events.add(0.3f * seconds to "horn"); events.add(0.3f * seconds + 0.55f to "horn") }
            Vehicle.BICYCLE -> if (rare) events.add(0.35f * seconds to "honk") else { events.add(1.5f to "ring"); events.add(2.05f to "ring") }
            Vehicle.MOTORBIKE, Vehicle.SPORTS -> { val e = gearEdges(v == Vehicle.MOTORBIKE); for (k in 1 until e.size - 1) events.add(e[k] * seconds to "shift") }
            else -> {}
        }
        var phase = 0.0
        var phase2 = 0.0
        var lowpass = 0f
        var sirenFreq = 0f
        var efire = 0f
        var ey1 = 0f
        var ey2 = 0f
        var bfire = 0f
        var clickPhase = 0f
        var lastStroke = 0f
        var strokeAge = 1f
        var by1 = 0f
        var by2 = 0f
        // The bell: two rings, each a rattle of the hammer (a strike about every 28 ms for half a second) on partials
        // that ring on for about a second, as in the recording: 2.2, 5.3 and 8.9 kHz, the higher ones dying away faster.
        val strikes = ArrayList<Float>()
        val strikeAmps = ArrayList<Float>()
        if (v == Vehicle.BICYCLE && !rare) {
            // Both rings are the same rattle.
            val offsets = ArrayList<Float>()
            val amps = ArrayList<Float>()
            var at = 0f
            while (at < 0.4f) { offsets.add(at); amps.add(0.45f + 0.55f * noise.nextFloat()); at += 0.022f + 0.012f * noise.nextFloat() }
            for (ring in listOf(1.5f, 2.05f)) for (k in offsets.indices) { strikes.add(ring + offsets[k]); strikeAmps.add(amps[k]) }
        }
        val bellPartials = floatArrayOf(2225f, 5330f, 8905f)
        val bellDecay = floatArrayOf(6f, 9f, 20f)
        val bellAmps = floatArrayOf(.5f, 1f, .8f)
        // A faint engine running under the sirens.
        fun engineHum(): Float {
            bfire += 24f / RATE
            var x = 0f
            if (bfire >= 1f) { bfire -= 1f; x = 0.7f + 0.6f * noise.nextFloat() }
            val y = x + 2f * 0.97f * cos(2 * PI * 140f / RATE).toFloat() * by1 - 0.97f * 0.97f * by2
            by2 = by1; by1 = y
            return y * 0.1f
        }
        for (i in 0 until n) {
            val t = i.toFloat() / RATE
            val u = t / seconds
            // Loud in the middle, quiet at the edges; the pitch drops only a little as the vehicle passes (real speeds are small against the speed of sound).
            val loud = sin(PI * rideProgress(v, u)).toFloat().let { it * it * 0.8f + 0.05f }.let { if (v == Vehicle.BICYCLE) 1f else it }
            val doppler = 1f
            val sample: Float = when (v) {
                Vehicle.CAR -> {
                    // A steady hum: the car keeps its speed.
                    phase += 2 * PI * 85f * doppler / RATE
                    var s = 0f
                    for (h in 1..6) s += sin(phase * h).toFloat() / h
                    s * 0.55f + (noise.nextFloat() - 0.5f) * 0.15f
                }
                Vehicle.SPORTS, Vehicle.MOTORBIKE -> {
                    // Accelerating through two shifts: the revs climb in each gear, drop at the shift (never back to an earlier
                    // level: every gear starts and ends higher than the one before) and the throttle lifts for a moment.
                    val bike = v == Vehicle.MOTORBIKE
                    val low = if (bike) floatArrayOf(130f, 330f, 410f) else floatArrayOf(80f, 200f)
                    val high = if (bike) floatArrayOf(490f, 530f, 570f) else floatArrayOf(290f, 370f)
                    // Each gear lasts longer than the one before.
                    val edges = gearEdges(bike)
                    val g = (1 until edges.size - 1).count { u >= edges[it] }
                    val within = (u - edges[g]) / (edges[g + 1] - edges[g])
                    val rev = low[g] + (high[g] - low[g]) * within.pow(0.85f)
                    // The throttle is lifted for a moment around each shift, so that the shift can be heard.
                    val lift = (1 until edges.size - 1).minOf { 0.12f + 0.88f * minOf(1f, kotlin.math.abs(t - edges[it] * seconds) / SHIFT_PAUSE) }
                    // Less Doppler than for the others.
                    val fire = rev
                    efire += fire / RATE
                    var x = 0f
                    if (efire >= 1f) { efire -= 1f; x = 0.7f + 0.6f * noise.nextFloat() }
                    // The firing impulses ring in the exhaust.
                    val rf = if (bike) 700f else 330f
                    val y = x + 2f * 0.985f * cos(2 * PI * rf / RATE).toFloat() * ey1 - 0.985f * 0.985f * ey2
                    ey2 = ey1; ey1 = y
                    (y * (if (bike) 0.5f else 0.9f) + 0.5f * sin(2 * PI * efire).toFloat() + (noise.nextFloat() - 0.5f) * 0.1f) * lift
                }
                Vehicle.TRUCK -> {
                    // A diesel rumble and an air horn on about 314 Hz with the overtones of the recording: a short and a long blast.
                    // A big diesel idling along: about 30 firings a second ringing in a dull body at 160 Hz, plus a low hum.
                    efire += 30f / RATE
                    var x = 0f
                    if (efire >= 1f) { efire -= 1f; x = 0.7f + 0.6f * noise.nextFloat() }
                    val yd = x + 2f * 0.97f * cos(2 * PI * 160f / RATE).toFloat() * ey1 - 0.97f * 0.97f * ey2
                    ey2 = ey1; ey1 = yd
                    phase += 2 * PI * 45f / RATE
                    val rumble = yd * 0.8f + sin(phase).toFloat() + 0.5f * sin(phase * 2).toFloat()
                    phase2 += 2 * PI * 313.6f * doppler / RATE
                    val start = 0.3f * seconds
                    val blast = maxOf(gate(t, start, start + 0.4f, 0.04f, 0.05f), gate(t, start + 0.55f, start + 1.05f, 0.04f, 0.06f))
                    rumble * 0.25f + (additive(phase2, 313.6f, AIR_HORN) + 0.6f * sin(phase2 * 0.5).toFloat()) * 0.4f * blast
                }
                Vehicle.AMBULANCE -> {
                    // The German two-tone horn: a' and d'' (about 432 and 575 Hz), a fourth apart, a note every 0.64 s; the sound
                    // is mostly the overtones around 1.7 kHz, as in the recording.
                    val target = if ((t % 1.28f) < 0.64f) 432f else 575f
                    sirenFreq += (if (sirenFreq == 0f) 1f else 0.012f) * (target - sirenFreq)
                    val f = sirenFreq * doppler
                    phase += 2 * PI * f / RATE
                    var s = 0f
                    for (h in 1..18) { if (h * f > 10000f) break; s += hornResonance(h * f) * sin(phase * h).toFloat() }
                    s * 0.3f + engineHum()
                }
                Vehicle.POLICE -> {
                    // A plain two-tone horn (about 440 and 586 Hz, a fourth like the ambulance), fuller in the low end.
                    val target = if ((t % 1.3f) < 0.65f) 440f else 586f
                    sirenFreq += (if (sirenFreq == 0f) 1f else 0.012f) * (target - sirenFreq)
                    val f = sirenFreq * doppler
                    phase += 2 * PI * f / RATE
                    additive(phase, f, POLICE_HORN) * 0.5f + engineHum()
                }
                Vehicle.PEDESTRIAN -> {
                    // Footsteps in step with the walker on the screen, whose legs swing as sin(9 t): a foot lands whenever the
                    // swing is at its end, 9/pi (about 2.9) times a second.
                    val step = (t * 9f / PI.toFloat() + 0.5f) % 1f
                    val thud = if (step < 0.08f) 1f - step / 0.08f else 0f
                    lowpass += 0.15f * ((noise.nextFloat() - 0.5f) * 2f * thud - lowpass)
                    lowpass * 2.2f
                }
                Vehicle.BICYCLE -> {
                    // Tyres and freewheel: a soft hiss and quick ticks, louder as the bike passes.
                    lowpass += 0.5f * ((noise.nextFloat() - 0.5f) - lowpass)
                    // The cyclist pedals for the first two seconds (no ticks), then lets it roll: the freewheel ticks come in and
                    // follow the speed of the wheel, which slows down with the bicycle.
                    clickPhase += 26f * sqrt(maxOf(0f, 1f - u)) / RATE
                    val click = clickPhase % 1f
                    val coasting = ((t - 1f) / 1f).coerceIn(0f, 1f)
                    val pass = sin(PI * rideProgress(v, u)).toFloat().let { it * it }
                    val tick = pass * coasting * (0.12f * lowpass + (if (click < 0.04f) (noise.nextFloat() - 0.5f) * 0.25f else 0f))
                    // While the cyclist pedals (the first two seconds, as drawn): the chain whirrs and ticks with every pedal stroke.
                    val legs = legPhase(v, t, coast = true)
                    val stroke = kotlin.math.floor((legs - PI.toFloat() / 2f) / PI.toFloat())
                    if (stroke != lastStroke) { lastStroke = stroke; strokeAge = 0f }
                    strokeAge += 1f / RATE
                    val pedalling = (1f - coasting) * (1f - t / 2f).coerceIn(0f, 1f).let { 0.35f + 0.65f * it }
                    val chain = pass.coerceAtLeast(0.25f) * pedalling * (0.1f * lowpass + (if (strokeAge < 0.03f) (noise.nextFloat() - 0.5f) * 0.5f * exp(-strokeAge * 90f) else 0f))
                    if (rare) {
                        // A squeeze horn: three honks, low, high and rising, low and longer (about 446 and 550 Hz).
                        val start = 0.35f * seconds
                        val a = gate(t, start, start + 0.11f, 0.01f, 0.02f)
                        val b = gate(t, start + 0.14f, start + 0.26f, 0.01f, 0.02f)
                        val c = gate(t, start + 0.32f, start + 0.48f, 0.01f, 0.03f)
                        phase += 2 * PI * (if (b > 0f) 550f + 40f * (t - start - 0.14f) else 446.3f) / RATE
                        val low = additive(phase, 446.3f, SQUEEZE_LOW)
                        val high = additive(phase, 550f, SQUEEZE_HIGH)
                        quiet[i] = tick + chain
                        0.2f * (low * (a + c) + high * b * 2f)
                    } else {
                        var ring = 0f
                        for ((k, st) in strikes.withIndex()) {
                            val age = t - st
                            if (age < 0f || age > 0.9f) continue
                            for (p in bellPartials.indices) ring += strikeAmps[k] * bellAmps[p] * exp(-age * bellDecay[p]) * sin(2 * PI * bellPartials[p] * age + k).toFloat()
                        }
                        quiet[i] = tick + chain
                        ring * 0.12f
                    }
                }
                Vehicle.OLDTIMER -> {
                    // A veteran car: a slow putt-putt of a small old engine (about 9 firings a second, each a dull thump with
                    // a metallic rattle) and two honks of a rubber bulb horn.
                    val pulse = (t * 9f) % 1f
                    val thump = if (pulse < 0.16f) exp(-pulse * 28f) else 0f
                    phase += 2 * PI * 64f * doppler / RATE
                    lowpass += 0.3f * ((noise.nextFloat() - 0.5f) - lowpass)
                    val putt = thump * (sin(phase).toFloat() + 0.5f * sin(phase * 2).toFloat() + 6f * lowpass)
                    val start = 0.3f * seconds
                    val a = gate(t, start, start + 0.22f, 0.015f, 0.03f)
                    val b = gate(t, start + 0.3f, start + 0.75f, 0.015f, 0.05f)
                    phase2 += 2 * PI * (if (b > 0f) 330f else 392f) * doppler / RATE
                    val horn = additive(phase2, 330f, SQUEEZE_LOW) * 0.25f * maxOf(a, b)
                    putt * 0.9f + horn
                }
                Vehicle.TRACTOR -> {
                    val pulse = if ((t * 11f) % 1f < 0.3f) 1f else 0f
                    lowpass += 0.25f * ((pulse * 2f - 1f + (noise.nextFloat() - 0.5f) * 0.6f) - lowpass)
                    lowpass * 1.4f
                }
            }
            out[i] = sample * loud
        }
        if (v == Vehicle.BICYCLE) {
            fun level(x: FloatArray): Float {
                val top = x.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-6f)
                var sum = 0.0
                var count = 0
                for (y in x) if (kotlin.math.abs(y) > 0.05f * top) { sum += y.toDouble() * y; count++ }
                return kotlin.math.sqrt(sum / count.coerceAtLeast(1)).toFloat()
            }
            // The chain and the ticks as loud as a third of the bell or the horn, in either case.
            val gain = 0.35f * level(out) / level(quiet).coerceAtLeast(1e-6f)
            for (i in 0 until n) out[i] += quiet[i] * gain
        }
        // The same loudness for every vehicle: the same level (RMS) over the part that is not near-silent, then softly
        // limited so that nothing clips (the peaky sounds such as the bell are limited more).
        val peak = out.maxOf { kotlin.math.abs(it) }.coerceAtLeast(0.001f)
        var sum = 0.0
        var count = 0
        for (x in out) if (kotlin.math.abs(x) > 0.05f * peak) { sum += x.toDouble() * x; count++ }
        val rms = kotlin.math.sqrt(sum / count.coerceAtLeast(1)).toFloat().coerceAtLeast(0.001f)
        // A second pass: measure what the limiter leaves and bring that to the same level.
        var gain = 0.25f / rms
        fun limited(g: Float) = FloatArray(n) { tanh(out[it] * g) }
        var shaped = limited(gain)
        val shapedPeak = shaped.maxOf { kotlin.math.abs(it) }
        var shapedSum = 0.0
        var shapedCount = 0
        for (x in shaped) if (kotlin.math.abs(x) > 0.05f * shapedPeak) { shapedSum += x.toDouble() * x; shapedCount++ }
        gain *= 0.2f / kotlin.math.sqrt(shapedSum / shapedCount.coerceAtLeast(1)).toFloat().coerceAtLeast(0.001f)
        shaped = limited(gain)
        return ShortArray(n) { (shaped[it] * Short.MAX_VALUE * 0.85f).toInt().toShort() }
    }
}
