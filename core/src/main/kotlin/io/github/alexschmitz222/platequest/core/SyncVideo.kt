// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Development tool (`tools/sync.sh`): draws a ride of a vehicle on a phone-shaped screen with the same motion model as the
 * app and, below it, the timeline of the sound (its loudness as it is rendered, the notable events, the time the vehicle is on
 * the screen and the moment it passes the middle), as frames for ffmpeg together with the WAV of the sound.
 * Arguments: output folder, direction in degrees, audio latency in ms, screen as `WIDTHxHEIGHT@DENSITY` (pixels, e.g.
 * `1080x2400@2.75`), then the names of the vehicles (`bicycle_horn` too).
 */
fun main(args: Array<String>) {
    val out = File(args[0]).also { it.mkdirs() }
    val angle = args[1].toDouble() * PI / 180.0
    val latencyMs = args[2].toInt()
    val (size, density) = args[3].split("@")
    PHONE_W = size.substringBefore("x").toFloat(); PHONE_H = size.substringAfter("x").toFloat(); DENSITY = density.toFloat()
    if (PHONE_W > PHONE_H) { BOX_W = 1000; BOX_H = 640 }
    SHOT = minOf(BOX_W / PHONE_W, BOX_H / PHONE_H)
    val names = args.drop(4).filter { it.isNotBlank() }.ifEmpty { Vehicle.entries.map { it.name.lowercase() } + "bicycle_horn" }
    for (name in names) render(out, name, angle, latencyMs)
}

private const val FPS = 30
// The screen being simulated (set from the arguments): its size and density, and the preview pixels per screen pixel.
private var SHOT = 0.4167f
private var DENSITY = 2.75f
private var PHONE_W = 1080f
private var PHONE_H = 2400f
private var BOX_W = 450 // the preview of the screen: tall for a phone, wide for a tablet in landscape
private var BOX_H = 1000
private const val TRAIL = 1.3f

private fun render(out: File, name: String, angle: Double, latencyMs: Int) {
    val rare = name == "bicycle_horn"
    val v = if (rare) Vehicle.BICYCLE else Vehicle.valueOf(name.uppercase())
    val ride = rideSeconds(v)
    val total = ride + trailSeconds(v)
    val events = ArrayList<Pair<Float, String>>()
    val raw = VehicleSynth.synth(v, rare, events)
    val pad = VehicleSynth.RATE * latencyMs / 1000
    val audio = ShortArray(pad) + raw
    val dir = File(out, name).also { it.deleteRecursively(); it.mkdirs() }
    writeWav(File(dir, "sound.wav"), audio)

    // The line of the ride as in the app: through the middle of the screen, the ends outside.
    val cx = PHONE_W / 2f
    val cy = PHONE_H / 2f
    val dx = cos(angle).toFloat()
    val dy = sin(angle).toFloat()
    val half = rideHalfLength(PHONE_W, PHONE_H, cx, cy, dx, dy, 50f * DENSITY)
    fun at(u: Float) = floatArrayOf(cx + dx * (2f * u - 1f) * half, cy + dy * (2f * u - 1f) * half)
    fun onScreen(p: FloatArray) = p[0] > -30f && p[0] < PHONE_W + 30f && p[1] > -30f && p[1] < PHONE_H + 30f
    fun positionAt(t: Float) = at(rideProgress(v, (t / ride).coerceIn(0f, 1f)))

    // When the vehicle is on the screen, when it passes the middle, when the sound is loudest.
    val visible = BooleanArray((total * 100).toInt()) { onScreen(positionAt(it / 100f)) }
    val firstSeen = visible.indexOfFirst { it } / 100f
    val lastSeen = (visible.indexOfLast { it } + 1) / 100f
    val centre = rideReached(v, 0.5f) * ride
    val column = BOX_W - 20
    val levels = FloatArray(column) { c ->
        val from = ((c.toFloat() / column) * total * VehicleSynth.RATE).toInt()
        val to = (((c + 1f) / column) * total * VehicleSynth.RATE).toInt().coerceAtMost(audio.size)
        if (from >= to) 0f else { var sum = 0.0; for (i in from until to) sum += audio[i].toDouble() * audio[i]; sqrt(sum / (to - from)).toFloat() / 32768f }
    }
    val loudest = levels.indices.maxByOrNull { levels[it] }!! * total / column
    println(String.format("%-12s ride %.1f s | on screen %.2f..%.2f s | middle at %.2f s | loudest at %.2f s", name, ride, firstSeen, lastSeen, centre, loudest))
    for ((t, what) in events) println(String.format("             %-6s at %.2f s: %s", what, t + latencyMs / 1000f, if (t in firstSeen..lastSeen) "on screen" else "NOT ON SCREEN"))

    val width = BOX_W
    val height = BOX_H + 200
    val top = BOX_H
    for (k in 0 until (total * FPS).toInt() + 1) {
        val t = k.toFloat() / FPS
        val img = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        var g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val sw = (PHONE_W * SHOT).toInt()
        val sh = (PHONE_H * SHOT).toInt()
        val screen = BufferedImage(sw, sh, BufferedImage.TYPE_INT_RGB)
        val tg = g
        g = screen.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(0xF4F7FA); g.fillRect(0, 0, sw, sh)
        g.color = Color(0xD0D7DE); g.drawRect(0, 0, sw - 1, sh - 1)
        // The tyre stripes, fading.
        g.stroke = BasicStroke(2f)
        val head = rideProgress(v, (t / ride).coerceIn(0f, 1f))
        val nx = -dy * 14f * DENSITY
        val ny = dx * 14f * DENSITY
        if (v == Vehicle.PEDESTRIAN) {
            // Footprints where each foot came down, as in the app.
            val unit = 1.35f * DENSITY
            var k = 0
            while (footstepTime(k) <= minOf(t, ride)) {
                val alpha = (1f - (t - footstepTime(k)) / trailSeconds(v)).coerceIn(0f, 1f)
                if (alpha > 0f) {
                    val side = footstepSide(k)
                    val step = at(rideProgress(v, footstepTime(k) / ride))
                    val fx = step[0] + dx * FOOT_AHEAD * unit - dy * side * FOOT_ASIDE * unit
                    val fy = step[1] + dy * FOOT_AHEAD * unit + dx * side * FOOT_ASIDE * unit
                    val old = g.transform
                    g.translate((fx * SHOT).toDouble(), (fy * SHOT).toDouble()); g.rotate(angle)
                    g.color = Color(0, 0, 0, (alpha * 110).toInt())
                    g.fill(RoundRectangle2D.Float(-4f * unit * SHOT, -2f * unit * SHOT, 8f * unit * SHOT, 4f * unit * SHOT, 4f, 4f))
                    g.transform = old
                }
                k++
            }
        }
        if (v != Vehicle.PEDESTRIAN) for (i in 1..60) {
            val u = head * i / 60f
            val alpha = (1f - (t - rideReached(v, u) * ride) / TRAIL).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            val a = at(head * (i - 1) / 60f); val b = at(u)
            g.color = Color(0, 0, 0, (alpha * 90).toInt())
            for (side in tyreSides(v)) g.drawLine(((a[0] + nx * side) * SHOT).toInt(), ((a[1] + ny * side) * SHOT).toInt(), ((b[0] + nx * side) * SHOT).toInt(), ((b[1] + ny * side) * SHOT).toInt())
        }
        if (t <= ride) {
            val p = at(head)
            val tr = AffineTransform()
            tr.translate((p[0] * SHOT).toDouble(), (p[1] * SHOT).toDouble()); tr.rotate(angle)
            val old = g.transform
            g.transform(tr)
            val unit = 1.35f * DENSITY * SHOT // one drawing unit in preview pixels
            val (lw, lh, color) = when (v) {
                Vehicle.CAR -> Triple(46f, 22f, Color(0x2E7DD1)); Vehicle.SPORTS -> Triple(50f, 20f, Color(0xD62828))
                Vehicle.MOTORBIKE -> Triple(30f, 8f, Color(0xE07A00)); Vehicle.TRUCK -> Triple(58f, 28f, Color(0x6B7280))
                Vehicle.POLICE -> Triple(46f, 22f, Color(0x1B3A8A)); Vehicle.AMBULANCE -> Triple(52f, 26f, Color(0xE8EDF2))
                Vehicle.TRACTOR -> Triple(40f, 22f, Color(0x3A9D3A)); Vehicle.PEDESTRIAN -> Triple(12f, 18f, Color(0x2E7DD1))
                Vehicle.BICYCLE -> Triple(30f, 6f, Color(0xC2410C)); Vehicle.OLDTIMER -> Triple(48f, 24f, Color(0xB8860B))
            }
            g.color = color
            g.fill(RoundRectangle2D.Float(-lw * unit / 2f, -lh * unit / 2f, lw * unit, lh * unit, 8f, 8f))
            if (v == Vehicle.PEDESTRIAN || v == Vehicle.BICYCLE) {
                // The legs swing as in the app, sin(9 t).
                val swing = sin(legPhase(v, t, coast = true)) * (if (v == Vehicle.PEDESTRIAN) 3.5f else 3f) * unit
                g.color = Color(0x263544)
                g.fill(RoundRectangle2D.Float(5f * unit + swing, -4f * unit, 8f * unit, 4f * unit, 3f, 3f))
                g.fill(RoundRectangle2D.Float(5f * unit - swing, 2f * unit, 8f * unit, 4f * unit, 3f, 3f))
            }
            g.transform = old
        }
        g.dispose()
        g = tg
        g.color = Color(0x1E2328); g.fillRect(0, 0, width, height)
        g.drawImage(screen, (BOX_W - sw) / 2, (BOX_H - sh) / 2, null)
        // The timeline.
        val left = 10
        fun x(sec: Float) = left + (sec / total * column).toInt()
        g.color = Color(0x2B6A3E); g.fillRect(x(firstSeen), (top + 5), x(lastSeen) - x(firstSeen), 190)
        for (c in 0 until column) {
            val h = (levels[c] * 420f).toInt().coerceAtMost(90)
            g.color = Color(0x5CC8C8); g.drawLine(left + c, (top + 100) + h, left + c, (top + 100) - h)
        }
        g.color = Color(0xFFFFFF); g.drawLine(x(centre), (top + 5), x(centre), (top + 195))
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 11)
        g.drawString("middle", x(centre) + 3, (top + 198) - 4)
        g.color = Color(0xFFB703)
        for ((et, what) in events) { val ex = x(et + latencyMs / 1000f); g.drawLine(ex, (top + 5), ex, (top + 195)); g.drawString(what, ex + 3, (top + 20)) }
        g.color = Color(0xFF3B30); g.drawLine(x(t), (top), x(t), (top + 200))
        g.color = Color.WHITE; g.font = Font(Font.SANS_SERIF, Font.BOLD, 14)
        val seen = if (t <= ride && onScreen(positionAt(t))) "on screen" else "off screen"
        g.drawString(String.format("%s  t = %.2f s  (%s)  audio +%d ms", name, t, seen, latencyMs), 10, (top + 75))
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 11)
        g.color = Color(0xB5E3B5); g.drawString("green: vehicle on screen   teal: loudness of the sound   white: passes the middle", 10, (top + 190))
        g.dispose()
        ImageIO.write(img, "png", File(dir, String.format("frame%04d.png", k)))
    }
}
