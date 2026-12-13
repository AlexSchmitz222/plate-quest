// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.TileMath
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ZOOM = 12
private const val TILE = 256

/** Tiles already fetched this run, so reopening a find does not ask the server again. */
private val tiles = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 36
}

private fun fetch(x: Int, y: Int): Bitmap? {
    val key = "$ZOOM/$x/$y"
    synchronized(tiles) { tiles[key]?.let { return it } }
    return runCatching {
        val c = URL("https://tile.openstreetmap.org/$key.png").openConnection() as HttpURLConnection
        // The tile usage policy asks for an identifying User-Agent.
        c.setRequestProperty("User-Agent", "PlateQuest/0.1 (https://github.com/AlexSchmitz222/plate-quest)")
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.inputStream.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()?.also { synchronized(tiles) { tiles[key] = it } }
}

/**
 * A small map of the saved place made of OpenStreetMap tiles. Only shown when the user turned on
 * online maps; the tile server then learns which area is looked at (and the device's address).
 */
@Composable
fun OnlineMap(latitude: Double, longitude: Double, modifier: Modifier = Modifier) {
    val point = TileMath.tileOf(latitude, longitude, ZOOM)
    val grid by produceState<List<Triple<Int, Int, Bitmap?>>?>(null, latitude, longitude) {
        value = withContext(Dispatchers.IO) {
            buildList { for (dy in -1..1) for (dx in -1..1) add(Triple(dx, dy, fetch(TileMath.wrapX(point.tileX + dx, ZOOM), point.tileY + dy))) }
        }
    }
    Column(modifier) {
        val loaded = grid
        val failed = loaded != null && loaded.all { it.third == null }
        if (failed) {
            Text(stringResource(R.string.online_map_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(16.dp))) {
            drawRect(Color(0xFF2B2F33))
            if (loaded == null) return@Canvas
            // The place sits in the middle; one tile is TILE px wide in the source, so scale to the view.
            val scale = size.width / (2 * TILE)
            val centerX = size.width / 2
            val centerY = size.height / 2
            val offX = ((point.x - point.tileX) * TILE * scale).toFloat()
            val offY = ((point.y - point.tileY) * TILE * scale).toFloat()
            for ((dx, dy, bmp) in loaded) {
                if (bmp == null) continue
                drawImage(
                    bmp.asImageBitmap(),
                    dstOffset = IntOffset((centerX - offX + dx * TILE * scale).toInt(), (centerY - offY + dy * TILE * scale).toInt()),
                    dstSize = IntSize((TILE * scale).toInt() + 1, (TILE * scale).toInt() + 1),
                )
            }
            drawCircle(Color.White, 12.dp.toPx(), Offset(centerX, centerY))
            drawCircle(Color(0xFFE53935), 8.dp.toPx(), Offset(centerX, centerY))
            drawCircle(Color.White, 12.dp.toPx(), Offset(centerX, centerY), style = Stroke(2.dp.toPx()))
        }
        Text("© OpenStreetMap contributors", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
