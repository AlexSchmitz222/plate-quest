// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.PlatePart
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val White = Color(0xFFFFFFFF)
private val Yellow = Color(0xFFF7C600)
private val EuBlue = Color(0xFF003399)
private val Ink = Color(0xFF1B1B1B)
private val Red = Color(0xFFC8102E)
private val Marker = Color(0xFFFFB300)

/** A drawn sample plate of the country (its `plate` in the pack), with the collected part marked. */
@Composable
fun PlatePreview(
    country: Country, modifier: Modifier = Modifier, numbered: Boolean = false, compact: Boolean = false,
    background: String? = null, ink: String? = null, stripe: String? = null,
) {
    val plate = country.plate ?: return
    val backgroundColour = Color(android.graphics.Color.parseColor(background ?: plate.background))
    val inkColour = Color(android.graphics.Color.parseColor(ink ?: plate.ink))
    val collected = plate.collected?.takeIf { !compact }
    // In the numbered form every part carries a number that the legend of the guide explains.
    val numbers = plateElements(plate)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier
                .height(if (numbered) 96.dp else if (compact) 44.dp else 64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(backgroundColour)
                .border(2.dp, Ink, RoundedCornerShape(8.dp))
                .clearAndSetSemantics { contentDescription = plate.text },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            plate.euLetters?.let { letters -> Numbered(if (numbered) numbers.indexOf(PlateElement.EU) + 1 else 0, Modifier.fillMaxHeight()) { EuStrip(letters) } }
            Row(Modifier.padding(horizontal = if (compact) 4.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                plate.parts.forEachIndexed { i, part ->
                    if (i > 0 && !part.joined) Spacer(Modifier.width(if (compact) 4.dp else 8.dp))
                    Numbered(if (numbered) numbers.indexOf(elementOf(part)) + 1 else 0) { PartView(part, inkColour, compact) }
                }
            }
            plate.territorial?.let { Numbered(if (numbered) numbers.indexOf(PlateElement.REGIONAL) + 1 else 0, Modifier.fillMaxHeight()) { TerritorialBand(it) } }
            stripe?.let { Spacer(Modifier.width(2.dp)); Box(Modifier.width(10.dp).fillMaxHeight().background(Color(android.graphics.Color.parseColor(it)))) }
        }
        if (collected != null) {
            Text(
                stringResource(R.string.plate_preview_marked, collected),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PartView(part: PlatePart, ink: Color, compact: Boolean = false) {
    when (part.kind) {
        PlatePart.Kind.TEXT -> Text(
            part.text,
            Modifier.then(if (part.collected) Modifier.drawBehind { underline() } else Modifier),
            color = ink, fontSize = if (compact) 15.sp else 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif,
            textAlign = TextAlign.Center, maxLines = 1,
        )
        PlatePart.Kind.SEALS -> Column(Modifier.height(48.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Disc(Color(0xFFB0B0B0), 22.dp)
            Disc(Color(0xFFC8102E), 22.dp)
        }
        PlatePart.Kind.CREST -> Crest(Modifier.size(width = 28.dp, height = 34.dp))
    }
}

/** What a part of a sample plate is; the guide explains each kind once, numbered in the order they appear. */
enum class PlateElement { EU, CODE, SEALS, CREST, SERIAL, REGIONAL }

private fun elementOf(part: PlatePart) = when (part.kind) {
    PlatePart.Kind.SEALS -> PlateElement.SEALS
    PlatePart.Kind.CREST -> PlateElement.CREST
    PlatePart.Kind.TEXT -> if (part.collected) PlateElement.CODE else PlateElement.SERIAL
}

/** The kinds of parts a plate has, left to right, each once. */
fun plateElements(plate: io.github.alexschmitz222.platequest.core.PlateSample): List<PlateElement> =
    (listOfNotNull(if (plate.euLetters != null) PlateElement.EU else null) + plate.parts.map { elementOf(it) } +
        listOfNotNull(if (plate.territorial != null) PlateElement.REGIONAL else null)).distinct()

/** A part with its number as a small disc under it (none if [number] is 0). */
@Composable
private fun Numbered(number: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (number == 0) { Box(modifier, contentAlignment = Alignment.Center) { content() }; return }
    Column(modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content() }
        Box(Modifier.size(20.dp).background(Marker, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Text(number.toString(), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** The marker under the collected characters. */
private fun DrawScope.underline() {
    val y = size.height - 1.dp.toPx()
    drawLine(Marker, Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx())
}

@Composable
private fun Disc(color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        drawCircle(color)
        drawCircle(Ink, style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun Crest(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val shield = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h * 0.55f)
            quadraticTo(w, h, w / 2, h); quadraticTo(0f, h, 0f, h * 0.55f); close()
        }
        drawPath(shield, Color(0xFFE9E9E9))
        drawPath(shield, Ink, style = Stroke(1.5.dp.toPx()))
        drawLine(Red, Offset(w / 2, h * 0.15f), Offset(w / 2, h * 0.8f), strokeWidth = 3.dp.toPx())
    }
}

/** The blue European strip with the circle of stars and the country letters. */
@Composable
private fun EuStrip(letters: String) {
    Box(Modifier.width(32.dp).fillMaxHeight().background(EuBlue), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Canvas(Modifier.size(20.dp)) {
                val r = size.minDimension / 2 - 1.5.dp.toPx()
                for (i in 0 until 12) {
                    val a = 2 * PI * i / 12
                    drawCircle(Yellow, 1.3.dp.toPx(), Offset(size.width / 2 + (r * cos(a)).toFloat(), size.height / 2 + (r * sin(a)).toFloat()))
                }
            }
            Text(letters, color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** French regional band: a round logo above the département number, which is collected. */
@Composable
private fun TerritorialBand(number: String) {
    Box(Modifier.width(44.dp).fillMaxHeight().background(EuBlue), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Canvas(Modifier.size(16.dp)) { drawCircle(White) }
            Text(number, Modifier.drawBehind { underline() }, color = White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}
