// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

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
import io.github.alexschmitz222.platequest.core.MapScenes
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.ShapeRole
import java.io.File

/**
 * Draws a find as a picture (map, code, name, origin) and hands it to the system share sheet.
 * Everything stays on the device until the user picks a target.
 */
object ShareImage {
    private const val WIDTH = 1080
    private const val HEIGHT = 1420
    private const val MARGIN = 60f

    private const val TEAL = 0xFF2190A4.toInt()
    private const val INK = 0xFF10252B.toInt()
    private const val MUTED = 0xFF5B6F76.toInt()
    private const val BACKGROUND = 0xFFF5FAFC.toInt()
    private const val NEIGHBOUR = 0xFFDDE6EA.toInt()
    private const val BORDER = 0xFF9AA9B0.toInt()
    private const val SEA = 0xFFEDF2F4.toInt()

    fun render(country: Country, region: Region, geo: GeoPack?, dateText: String?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BACKGROUND)

        fun paint(color: Int, size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        canvas.drawText("Plate Quest", MARGIN, 105f, paint(TEAL, 44f, bold = true))

        var y = 150f
        val scene = geo?.let { MapScenes.forRegion(it, region.code, 3.0 / 4.0) }
        if (scene != null) {
            val w = WIDTH - 2 * MARGIN
            val frame = RectF(MARGIN, y, MARGIN + w, y + w * scene.aspect)
            val clip = Path().apply { addRoundRect(frame, 40f, 40f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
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
            canvas.restore()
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
        listOfNotNull(region.state, region.origin?.let { "◆ $it" }, "${flag(country.code)} ${country.name}", dateText)
            .forEach { canvas.drawText(fit(it, info, WIDTH - 2 * MARGIN), MARGIN, y, info); y += 66f }

        geo?.takeIf { scene != null }?.let {
            canvas.drawText(fit(it.attribution, paint(MUTED, 28f), WIDTH - 2 * MARGIN), MARGIN, HEIGHT - 50f, paint(MUTED, 28f))
        }
        return bitmap
    }

    private fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + paint.measureText("…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }

    /** Writes the picture to the cache and opens the share sheet. */
    fun share(context: Context, country: Country, region: Region, geo: GeoPack?, dateText: String?, chooserTitle: String) {
        val dir = File(context.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File(dir, "plate-${region.code.lowercase().filter { it.isLetterOrDigit() }.ifEmpty { "x" }}.png")
        file.outputStream().use { render(country, region, geo, dateText).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }
}
