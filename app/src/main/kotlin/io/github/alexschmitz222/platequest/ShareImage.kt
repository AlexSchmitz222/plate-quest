// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import java.util.Locale
import io.github.alexschmitz222.platequest.core.Numbers
import android.widget.Toast
import androidx.core.graphics.withTranslation
import androidx.core.graphics.withClip
import androidx.core.graphics.createBitmap
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.GeoPack
import io.github.alexschmitz222.platequest.core.MapScene
import io.github.alexschmitz222.platequest.core.MapScenes
import io.github.alexschmitz222.platequest.core.Progress
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.ShapeRole
import java.io.File
import java.io.IOException

/**
 * Draws a find as a picture (map, code, name, origin) and hands it to the system share sheet.
 * Everything stays on the device until the user picks a target.
 */
object ShareImage {
    private const val WIDTH = 1080
    private const val HEIGHT = 1420
    private const val MARGIN = 60f

    /** The name in the picture's header, in the app's language; set by the activity. */
    var appName = "Plate Quest"

    /** The app's language, for the numbers in the pictures; set by the activity. */
    var locale: Locale = Locale.ENGLISH

    private fun count(found: Int, total: Int) = "${Numbers.count(found, locale)} / ${Numbers.count(total, locale)}"

    private const val TEAL = 0xFF2190A4.toInt()
    private const val INK = 0xFF10252B.toInt()
    private const val MUTED = 0xFF5B6F76.toInt()
    private const val BACKGROUND = 0xFFF5FAFC.toInt()
    private const val NEIGHBOUR = 0xFFDDE6EA.toInt()
    private const val BORDER = 0xFF9AA9B0.toInt()
    private const val SEA = 0xFFEDF2F4.toInt()

    fun render(country: Country, region: Region, geo: GeoPack?, dateText: String?): Bitmap {
        val bitmap = createBitmap(WIDTH, HEIGHT)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BACKGROUND)

        fun paint(color: Int, size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        canvas.drawText(appName, MARGIN, 105f, paint(TEAL, 44f, bold = true))

        var y = 150f
        val scene = geo?.let { MapScenes.forRegion(it, region.code, 3.0 / 4.0) }
        if (scene != null) {
            val w = WIDTH - 2 * MARGIN
            val frame = RectF(MARGIN, y, MARGIN + w, y + w * scene.aspect)
            val clip = Path().apply { addRoundRect(frame, 40f, 40f, Path.Direction.CW) }
            canvas.withClip(clip) {
            canvas.drawColor(SEA)
            canvas.translate(frame.left, frame.top)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = BORDER; strokeWidth = 1.6f }
            for (shape in scene.shapes) {
                val path = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    for (ring in shape.rings) {
                        if (ring.size < 6) continue
                        moveTo(ring[0] * w, ring[1] * w)
                        for (i in 1 until ring.size / 2) lineTo(ring[2 * i] * w, ring[2 * i + 1] * w)
                        close()
                    }
                }
                fill.color = if (shape.role == ShapeRole.HIGHLIGHT) TEAL else NEIGHBOUR
                canvas.drawPath(path, fill)
                canvas.drawPath(path, line)
            }
            scene.marker?.let { m ->
                fill.color = 0xFFFFFFFF.toInt(); canvas.drawCircle(m[0] * w, m[1] * w, 16f, fill)
                fill.color = 0xFFBA1A1A.toInt(); canvas.drawCircle(m[0] * w, m[1] * w, 11f, fill)
            }
            }
            y = frame.bottom + 70f
        } else y = 200f

        // Code badge and name.
        val badge = paint(0xFFFFFFFF.toInt(), 72f, bold = true)
        val badgeWidth = badge.measureText(region.code) + 70f
        canvas.drawRoundRect(RectF(MARGIN, y, MARGIN + badgeWidth, y + 120f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL })
        canvas.drawText(region.code, MARGIN + 35f, y + 85f, badge)
        val name = paint(INK, 62f, bold = true)
        canvas.drawText(fit(region.name, name, WIDTH - 3 * MARGIN - badgeWidth), MARGIN * 2 + badgeWidth, y + 82f, name)
        y += 190f

        val info = paint(MUTED, 46f)
        listOfNotNull(region.stateLabel, region.origin?.let { "◆ $it" }, "${flag(country.code)} ${country.name}", dateText)
            .forEach { canvas.drawText(fit(it, info, WIDTH - 2 * MARGIN), MARGIN, y, info); y += 66f }

        geo?.takeIf { scene != null }?.let {
            canvas.drawText(fit(country.outline ?: it.attribution, paint(MUTED, 28f), WIDTH - 2 * MARGIN), MARGIN, HEIGHT - 50f, paint(MUTED, 28f))
        }
        return bitmap
    }

    private fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + paint.measureText("…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }

    /** Writes the picture of a find to the cache and opens the share sheet. */
    fun share(context: Context, country: Country, region: Region, geo: GeoPack?, dateText: String?, chooserTitle: String) =
        shareBitmap(context, render(country, region, geo, dateText), "plate-${region.code.lowercase().filter { it.isLetterOrDigit() }.ifEmpty { "x" }}", chooserTitle)

    /** One line of the overall picture: a country and how far along it is. */
    class CountryLine(val flag: String, val name: String, val found: Int, val total: Int)

    /** Diagonal teal lines inside a partly collected district. */
    private fun hatch(canvas: Canvas, path: Path, width: Float) {
        val bounds = RectF().also { path.computeBounds(it, true) }
        val gap = width / 160f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL; style = Paint.Style.STROKE; strokeWidth = gap / 4 }
        canvas.withClip(path) {
            var c = bounds.left + bounds.top
            while (c <= bounds.right + bounds.bottom) {
                canvas.drawLine(c - bounds.top, bounds.top, c - bounds.bottom, bounds.bottom, paint)
                c += gap
            }
        }
    }

    /** The picture of a country's progress: the map with the found districts, the numbers, goals reached. */
    fun renderProgress(country: Country, geo: GeoPack, found: Set<String>, progress: Progress, goals: List<String>): Bitmap {
        val bitmap = createBitmap(WIDTH, 1700)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BACKGROUND)
        canvas.drawText(appName, MARGIN, 105f, paint(TEAL, 44f, bold = true))
        val title = paint(INK, 62f, bold = true)
        canvas.drawText(fit("${flag(country.code)} ${country.name}", title, WIDTH - 2 * MARGIN), MARGIN, 200f, title)

        val scene = MapScenes.atlas(geo, found, countedCodes = country.regions.filter { !it.bonus }.map { it.code }.toSet())
        val maxW = WIDTH - 2 * MARGIN
        val maxH = 880f
        val w = minOf(maxW, maxH / scene.aspect)
        val left = (WIDTH - w) / 2
        canvas.withTranslation(left, 250f) { drawScene(canvas, scene, w, 1.2f) }
        var y = 250f + maxOf(w * scene.aspect, 200f) + 100f

        canvas.drawText(count(progress.found, progress.total), MARGIN, y, paint(TEAL, 110f, bold = true))
        y += 40f
        drawBar(canvas, y, progress.fraction.toFloat())
        y += 110f
        y = drawGoals(canvas, goals, y)
        canvas.drawText(fit(country.outline ?: geo.attribution, paint(MUTED, 28f), WIDTH - 2 * MARGIN), MARGIN, 1700 - 50f, paint(MUTED, 28f))
        return bitmap
    }

    /** The picture of the whole collection: every country with its bar, the totals, goals reached. */
    fun renderOverall(lines: List<CountryLine>, summary: String, goals: List<String>): Bitmap {
        val height = 380 + lines.size * 150 + goals.size * 70 + 120
        val bitmap = createBitmap(WIDTH, height)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BACKGROUND)
        canvas.drawText(appName, MARGIN, 105f, paint(TEAL, 44f, bold = true))
        val found = lines.sumOf { it.found }
        val total = lines.sumOf { it.total }
        canvas.drawText(count(found, total), MARGIN, 250f, paint(TEAL, 130f, bold = true))
        canvas.drawText(fit(summary, paint(MUTED, 44f), WIDTH - 2 * MARGIN), MARGIN, 320f, paint(MUTED, 44f))
        var y = 420f
        val name = paint(INK, 46f, bold = true)
        val count = paint(MUTED, 46f)
        for (line in lines) {
            canvas.drawText(fit("${line.flag} ${line.name}", name, WIDTH - 2 * MARGIN - 260f), MARGIN, y, name)
            val text = count(line.found, line.total)
            canvas.drawText(text, WIDTH - MARGIN - count.measureText(text), y, count)
            drawBar(canvas, y + 22f, if (line.total == 0) 0f else line.found.toFloat() / line.total, height = 22f)
            y += 150f
        }
        drawGoals(canvas, goals, y + 20f)
        return bitmap
    }

    private fun paint(color: Int, size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = size; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun drawBar(canvas: Canvas, top: Float, fraction: Float, height: Float = 30f) {
        val r = height / 2
        val track = RectF(MARGIN, top, WIDTH - MARGIN, top + height)
        canvas.drawRoundRect(track, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NEIGHBOUR })
        // Keep a visible stub so that even a single find shows.
        val filled = if (fraction <= 0f) 0f else maxOf(fraction, 0.02f)
        if (filled > 0f) canvas.drawRoundRect(RectF(MARGIN, top, MARGIN + track.width() * filled, top + height), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL })
    }

    /** A scalloped disc, like the plaques in the sticker book. */
    private fun drawPlaque(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val teeth = 28
        val path = android.graphics.Path()
        for (i in 0..teeth * 2) {
            val angle = Math.PI * i / teeth
            val radius = if (i % 2 == 0) r else r * 0.88f
            val x = cx + (radius * Math.cos(angle)).toFloat(); val y = cy + (radius * Math.sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEAL })
        canvas.drawCircle(cx, cy, r * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; style = Paint.Style.STROKE; strokeWidth = r * 0.12f })
        canvas.drawCircle(cx, cy, r * 0.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    }

    private fun drawGoals(canvas: Canvas, goals: List<String>, top: Float): Float {
        var y = top
        val text = paint(INK, 46f)
        for (g in goals) {
            drawPlaque(canvas, MARGIN + 24f, y - 16f, 24f)
            canvas.drawText(fit(g, text, WIDTH - 2 * MARGIN - 70f), MARGIN + 70f, y, text)
            y += 70f
        }
        return y
    }

    /** Draws a scene with its origin at (0, 0), [width] pixels wide. */
    private fun drawScene(canvas: Canvas, scene: MapScene, width: Float, stroke: Float) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = BORDER; strokeWidth = stroke }
        for (shape in scene.shapes) {
            val path = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                for (ring in shape.rings) {
                    if (ring.size < 6) continue
                    moveTo(ring[0] * width, ring[1] * width)
                    for (i in 1 until ring.size / 2) lineTo(ring[2 * i] * width, ring[2 * i + 1] * width)
                    close()
                }
            }
            fill.color = if (shape.role == ShapeRole.CONTEXT || shape.role == ShapeRole.PARTIAL) NEIGHBOUR else TEAL
            canvas.drawPath(path, fill)
            if (shape.role == ShapeRole.PARTIAL) hatch(canvas, path, width)
            canvas.drawPath(path, line)
        }
    }

    fun shareProgress(context: Context, bitmap: Bitmap, name: String, chooserTitle: String) = shareBitmap(context, bitmap, name, chooserTitle)

    private fun shareBitmap(context: Context, bitmap: Bitmap, name: String, chooserTitle: String) {
        val dir = File(context.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, "$name.png")
        val written = try {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: IOException) {
            CrashLog.note("share", e)
            false
        }
        if (!written) {
            file.delete()
            Toast.makeText(context, R.string.share_failed, Toast.LENGTH_LONG).show()
            return
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }
}
