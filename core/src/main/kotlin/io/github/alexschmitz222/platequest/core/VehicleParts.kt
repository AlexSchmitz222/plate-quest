// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.math.sin

/**
 * One rounded rectangle of a vehicle, centred on ([x], [y]) in the vehicle's own frame, which faces to the right, in drawing units.
 * [colour] is ARGB. A disc is a square whose [corner] is half its side.
 */
data class VehiclePart(val x: Float, val y: Float, val width: Float, val height: Float, val colour: Int, val corner: Float) {
    /** This part on its way to [other]: 0 is this one, 1 the other. */
    fun towards(other: VehiclePart, share: Float) = VehiclePart(
        mix(x, other.x, share), mix(y, other.y, share), mix(width, other.width, share), mix(height, other.height, share),
        mixColour(colour, other.colour, share), mix(corner, other.corner, share),
    )

    fun scaled(by: Float) = VehiclePart(x * by, y * by, width * by, height * by, colour, corner * by)
}

private const val WHITE = 0xFFFFFFFF
private const val BLACK = 0xFF1B1B1B
private const val GLASS = 0xFF263544
private const val SHADOW = 0x33000000L

private fun mix(from: Float, to: Float, share: Float) = if (share >= 1f) to else from + (to - from) * share

private fun mixColour(from: Int, to: Int, share: Float): Int {
    var mixed = 0
    for (shift in intArrayOf(24, 16, 8, 0)) {
        val channel = mix((from ushr shift and 0xFF).toFloat(), (to ushr shift and 0xFF).toFloat(), share)
        mixed = mixed or (Math.round(channel).coerceIn(0, 255) shl shift)
    }
    return mixed
}

/**
 * [from] turning into [to]: every part moves, grows and changes its colour into a part of the other vehicle. Where one has more parts,
 * several come out of the same one, so that at 0 and at 1 exactly the two vehicles are seen. The first part, the shadow, is see-through
 * and must not be there twice: it only turns into the other shadow.
 */
fun morph(from: List<VehiclePart>, to: List<VehiclePart>, share: Float): List<VehiclePart> {
    if (share <= 0f) return from
    if (share >= 1f) return to
    val count = maxOf(from.size, to.size) - 1
    val parts = ArrayList<VehiclePart>(count + 1)
    parts += from[0].towards(to[0], share)
    for (i in 0 until count) parts += from[1 + i * (from.size - 1) / count].towards(to[1 + i * (to.size - 1) / count], share)
    return parts
}

/** How much larger than the others the small ones are drawn where a vehicle stands for a rank, so that they can be seen. */
private fun iconScale(v: Vehicle): Float = when (v) {
    Vehicle.MOTORBIKE -> 1.9f
    Vehicle.PEDESTRIAN, Vehicle.BICYCLE -> 1.7f
    else -> 0.9f
}

/** [vehicleParts] in the size of a symbol. */
fun iconParts(v: Vehicle, t: Float): List<VehiclePart> = vehicleParts(v, t).map { it.scaled(iconScale(v)) }

/** A vehicle from above, about 3 cm long, made of simple shapes (no image files), the lowest first. [t] makes lights blink and legs move. */
fun vehicleParts(v: Vehicle, t: Float, coast: Boolean = false): List<VehiclePart> = buildList {
    fun part(x: Float, y: Float, width: Float, height: Float, colour: Long, corner: Float = 2f) { add(VehiclePart(x, y, width, height, colour.toInt(), corner)) }
    fun disc(x: Float, radius: Float, colour: Long) = part(x, 0f, 2 * radius, 2 * radius, colour, radius)
    fun wheels(axles: List<Float>, track: Float, w: Float = 9f, h: Float = 4f) =
        axles.forEach { x -> part(x, -track / 2, w, h, BLACK, 1.5f); part(x, track / 2, w, h, BLACK, 1.5f) }
    val blink = (t * 6f).toInt() % 2 == 0
    // A soft shadow under everything.
    when (v) {
        Vehicle.PEDESTRIAN -> part(0f, 1f, 14f, 22f, SHADOW, 7f)
        Vehicle.BICYCLE -> part(0f, 1f, 30f, 14f, SHADOW, 7f)
        else -> part(1f, 2f, if (v == Vehicle.TRUCK) 58f else 50f, if (v == Vehicle.MOTORBIKE) 10f else 28f, SHADOW, 8f)
    }
    when (v) {
        Vehicle.CAR, Vehicle.POLICE -> {
            wheels(listOf(-13f, 13f), 24f)
            part(0f, 0f, 46f, 22f, if (v == Vehicle.POLICE) WHITE else 0xFF2E7DD1, 7f)
            if (v == Vehicle.POLICE) { part(-6f, 0f, 14f, 22f, 0xFF1B3A8A, 2f); part(0f, 0f, 46f, 3f, 0xFF1B3A8A, 0f) }
            part(9f, 0f, 9f, 17f, GLASS, 3f)
            part(-13f, 0f, 6f, 16f, GLASS, 3f)
            part(-2f, 0f, 14f, 16f, if (v == Vehicle.POLICE) 0xFFE8EDF2 else 0xFF5BA0E8, 3f)
            if (v == Vehicle.POLICE) { part(-2f, -5f, 5f, 6f, if (blink) 0xFFFF3B30 else 0xFF7A1E1A, 1f); part(-2f, 5f, 5f, 6f, if (blink) 0xFF1B3A8A else 0xFF3D8BFF, 1f) }
        }
        Vehicle.SPORTS -> {
            wheels(listOf(-15f, 16f), 22f, 10f, 5f)
            part(0f, 0f, 52f, 16f, 0xFFE03131, 8f)
            part(20f, 0f, 14f, 6f, 0xFFE03131, 3f)
            part(-24f, 0f, 4f, 24f, 0xFF8B1A1A, 1f)
            part(-2f, 0f, 24f, 3f, WHITE, 0f)
            part(-3f, 0f, 10f, 9f, GLASS, 4f)
        }
        Vehicle.MOTORBIKE -> {
            part(-11f, 0f, 10f, 4f, BLACK, 2f); part(11f, 0f, 10f, 4f, BLACK, 2f)   // wheels
            part(0f, 0f, 26f, 6f, 0xFFC2410C, 3f)                              // frame and tank
            part(10f, 0f, 3f, 20f, 0xFF444444, 1.5f)                           // handlebar
            part(1f, -6.5f, 5f, 3f, 0xFF263544, 1.5f); part(1f, 6.5f, 5f, 3f, 0xFF263544, 1.5f) // arms
            part(-3f, 0f, 8f, 16f, 0xFF2E7DD1, 4f)                             // rider
            disc(-1f, 4.5f, 0xFFFFB703) // helmet
        }
        Vehicle.TRUCK -> {
            wheels(listOf(-22f, -10f, 14f), 26f)
            part(-12f, 0f, 38f, 26f, 0xFFB0B7BF, 3f)
            part(17f, 0f, 16f, 22f, 0xFFE8A100, 4f)
            part(21f, 0f, 6f, 17f, GLASS, 2f)
        }
        Vehicle.AMBULANCE -> {
            wheels(listOf(-14f, 14f), 25f)
            part(0f, 0f, 50f, 24f, WHITE, 5f)
            part(15f, 0f, 9f, 18f, GLASS, 3f)
            part(-8f, 0f, 14f, 4f, 0xFFD62828, 0f); part(-8f, 0f, 4f, 14f, 0xFFD62828, 0f)
            part(4f, -8f, 5f, 5f, if (blink) 0xFF3D8BFF else 0xFF1B3A8A, 1f)
            part(4f, 8f, 5f, 5f, if (blink) 0xFF1B3A8A else 0xFF3D8BFF, 1f)
        }
        Vehicle.PEDESTRIAN -> {
            val swing = sin(legPhase(v, t)) * 3.5f
            part(5f + swing, -4f, 8f, 4f, 0xFF263544, 2f); part(5f - swing, 4f, 8f, 4f, 0xFF263544, 2f) // shoes
            part(-1f, 0f, 9f, 18f, 0xFF2E7DD1, 4f)                                                              // jacket
            part(-5f, 0f, 5f, 11f, 0xFFC2410C, 2f)                                                              // backpack
            part(2f - swing / 2f, -10f, 7f, 3f, 0xFF2E7DD1, 1.5f); part(2f + swing / 2f, 10f, 7f, 3f, 0xFF2E7DD1, 1.5f) // arms
            disc(1f, 5f, 0xFFF2C9A0)                      // head
            disc(-0.5f, 3.2f, 0xFF5B3A1E)                 // hair
        }
        Vehicle.BICYCLE -> {
            part(-11f, 0f, 12f, 3f, BLACK, 1.5f); part(11f, 0f, 12f, 3f, BLACK, 1.5f)                                   // wheels
            part(0f, 0f, 24f, 2f, 0xFFC2410C, 1f)                                                                // frame
            part(10f, 0f, 2.5f, 17f, 0xFF444444, 1.2f)                                                           // handlebar
            val pedal = sin(legPhase(v, t, coast)) * 3f
            part(-2f + pedal, -4f, 7f, 3f, 0xFF263544, 1.5f); part(-2f - pedal, 4f, 7f, 3f, 0xFF263544, 1.5f) // legs
            part(-1f, 0f, 8f, 14f, 0xFF3A9D3A, 4f)                                                               // rider
            part(5f, -6f, 6f, 2.5f, 0xFF3A9D3A, 1.2f); part(5f, 6f, 6f, 2.5f, 0xFF3A9D3A, 1.2f)           // arms
            disc(-1f, 4.5f, 0xFFE03131)                    // helmet
        }
        Vehicle.OLDTIMER -> {
            wheels(listOf(-16f, 17f), 27f, 10f, 5f)
            part(0f, 0f, 54f, 20f, 0xFFD4A017, 7f)                                                               // body
            part(15f, 0f, 22f, 14f, 0xFFB8860B, 5f)                                                              // bonnet
            part(25f, 0f, 3f, 11f, 0xFFE5E5E5, 1.2f)                                                             // grille
            part(3f, 0f, 3f, 17f, GLASS, 1.5f)                                                                          // windscreen
            part(-8f, 0f, 17f, 15f, 0xFFF5E6B3, 4f)                                                              // seats
            part(-22f, 0f, 6f, 14f, 0xFFB8860B, 3f)                                                              // boot
            part(14f, -12f, 8f, 4f, 0xFF8B6508, 2f); part(14f, 12f, 8f, 4f, 0xFF8B6508, 2f)               // mudguards
        }
        Vehicle.TRACTOR -> {
            part(-12f, -12f, 14f, 6f, BLACK, 2f); part(-12f, 12f, 14f, 6f, BLACK, 2f)
            part(14f, -9f, 7f, 4f, BLACK, 1.5f); part(14f, 9f, 7f, 4f, BLACK, 1.5f)
            part(8f, 0f, 26f, 14f, 0xFF3A9D3A, 4f)
            part(-8f, 0f, 14f, 16f, 0xFF2B7A2B, 3f)
            part(-8f, 0f, 10f, 12f, 0xFFFFD166, 2f)
        }
    }
}
