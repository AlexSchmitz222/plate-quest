// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.core.graphics.toColorInt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import androidx.compose.ui.graphics.luminance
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
import io.github.alexschmitz222.platequest.core.PlateSample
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
    background: String? = null, ink: String? = null, stripe: String? = null, suffix: String? = null, sample: String? = null, noEu: Boolean = false,
) {
    val basePlate = country.plate ?: return
    val plate = remember(basePlate, sample) { basePlate.withSample(sample) }
    val backgroundColour = Color((background ?: plate.background).toColorInt())
    val inkColour = Color((ink ?: plate.ink).toColorInt())
    val collected = plate.collected?.takeIf { !compact }
    // A dark plate (black ones) would vanish on a dark page: its edge is drawn in the theme's outline colour then.
    val vanishes = backgroundColour.luminance() < 0.2f && MaterialTheme.colorScheme.background.luminance() < 0.2f
    val edge = if (vanishes) MaterialTheme.colorScheme.outline else Ink
    // In the numbered form every part carries a number that the legend of the guide explains.
    val numbers = plateElements(plate)
    val centres = remember { mutableStateMapOf<Int, Float>() }
    var originX by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val report: (Int, Float) -> Unit = { n, x -> centres[n] = x }
    Column(modifier.onGloballyPositioned { originX = it.positionInRoot().x }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FixedTextSize {
            Row(
                Modifier
                    .height(if (compact) 52.dp else 64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(backgroundColour)
                    .border(2.dp, edge, RoundedCornerShape(8.dp))
                    .clearAndSetSemantics { contentDescription = plate.text },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                plate.euLetters?.takeIf { !noEu }?.let { letters -> Numbered(if (numbered) numbers.indexOf(PlateElement.EU) + 1 else 0, report, Modifier.fillMaxHeight()) { EuStrip(letters, compact, plate.stars) } }
                Row(Modifier.padding(horizontal = if (compact) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    plate.parts.forEachIndexed { i, part ->
                        if (i > 0 && !part.joined) Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                        Numbered(if (numbered) numbers.indexOf(elementOf(part)) + 1 else 0, report) { PartView(part, inkColour, compact) }
                    }
                    suffix?.let {
                        if (it.startsWith(" ")) Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                        val lines = it.trim().split('\n')
                        if (lines.size == 2) {
                            // Stacked like a fraction (the months of a seasonal plate: 04 over 10).
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val small = if (compact) 16.sp else 20.sp
                                Text(lines[0], color = inkColour, fontSize = small, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif, lineHeight = small)
                                Box(Modifier.width(if (compact) 22.dp else 28.dp).height(2.dp).background(inkColour))
                                Text(lines[1], color = inkColour, fontSize = small, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif, lineHeight = small)
                            }
                        } else PartView(PlatePart(PlatePart.Kind.TEXT, lines[0], joined = true), inkColour, compact)
                    }
                }
                plate.territorial?.let { Numbered(if (numbered) numbers.indexOf(PlateElement.REGIONAL) + 1 else 0, report, Modifier.fillMaxHeight()) { TerritorialBand(it) } }
                stripe?.let { Spacer(Modifier.width(2.dp)); Box(Modifier.width(10.dp).fillMaxHeight().background(Color(it.toColorInt()))) }
            }
            if (numbered) NumberRow(centres, originX)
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
            color = ink, fontSize = if (compact) 22.sp else 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif,
            textAlign = TextAlign.Center, maxLines = 1,
        )
        PlatePart.Kind.SEALS -> Column(Modifier.height(if (compact) 40.dp else 48.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 3.dp)) {
            Disc(Color(0xFFB0B0B0), if (compact) 18.dp else 22.dp)
            Disc(Color(0xFFC8102E), if (compact) 18.dp else 22.dp)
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

/** A part; in the numbered form it reports where its centre is (in the window), so that its number can be drawn under the plate. */
@Composable
private fun Numbered(number: Int, onCentre: (Int, Float) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        if (number == 0) modifier else modifier.onGloballyPositioned { c -> onCentre(number, c.positionInRoot().x + c.size.width / 2f) },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The number discs of the numbered plate, each under its part. */
@Composable
private fun NumberRow(centres: Map<Int, Float>, originX: Float) {
    // The list under the plate has the numbers beside their texts; here TalkBack would read them alone.
    Box(Modifier.fillMaxWidth().height(24.dp).clearAndSetSemantics {}) {
        centres.forEach { (number, x) ->
            Box(
                Modifier.offset { androidx.compose.ui.unit.IntOffset((x - originX - 10.dp.toPx()).toInt(), 2.dp.roundToPx()) }
                    .size(20.dp).background(Marker, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                // The disc has a fixed size, so its digit must not grow with the font scale (it would be pushed out of the disc).
                FixedTextSize { Text(number.toString(), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp) }
            }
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
private fun EuStrip(letters: String, compact: Boolean = false, stars: Boolean = true) {
    Box(Modifier.width(if (compact) 32.dp else 36.dp).fillMaxHeight().background(EuBlue), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxHeight().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
            // Twelve five-pointed stars on a circle, as on the flag (the circle takes two thirds of its height).
            if (stars) Canvas(Modifier.size(if (compact) 20.dp else 22.dp)) {
                val outer = (if (compact) 2.0.dp else 2.3.dp).toPx()
                val r = size.minDimension / 2 - outer - 0.6.dp.toPx()
                for (i in 0 until 12) {
                    val a = 2 * PI * i / 12
                    val cx = size.width / 2 + (r * sin(a)).toFloat()
                    val cy = size.height / 2 - (r * cos(a)).toFloat()
                    val star = androidx.compose.ui.graphics.Path()
                    for (k in 0 until 10) {
                        val rad = if (k % 2 == 0) outer else outer * 0.4f
                        val t = PI * k / 5
                        val x = cx + (rad * sin(t)).toFloat()
                        val y = cy - (rad * cos(t)).toFloat()
                        if (k == 0) star.moveTo(x, y) else star.lineTo(x, y)
                    }
                    star.close()
                    drawPath(star, Yellow)
                }
            }
            Text(letters, color = White, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.Bold)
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

/** The plate with another text (a kind such as electric or diplomatic): the only text part, or else the first one (the code), is replaced. */
private fun PlateSample.withSample(sample: String?): PlateSample {
    if (sample == null) return this
    // A leading "*" replaces the whole text of the plate (for plates with several text parts, such as the Irish one).
    if (sample.startsWith("*")) {
        val first = parts.indexOfFirst { it.kind == PlatePart.Kind.TEXT }
        if (first < 0) return this
        return copy(parts = parts.filterIndexed { i, p -> p.kind != PlatePart.Kind.TEXT || i == first }.map { if (it.kind == PlatePart.Kind.TEXT) PlatePart(PlatePart.Kind.TEXT, sample.drop(1)) else it })
    }
    val texts = parts.filter { it.kind == PlatePart.Kind.TEXT }
    val target = texts.firstOrNull() ?: return this
    return copy(parts = parts.map { if (it === target) it.copy(text = sample, collected = it.collected && texts.size > 1) else it })
}
