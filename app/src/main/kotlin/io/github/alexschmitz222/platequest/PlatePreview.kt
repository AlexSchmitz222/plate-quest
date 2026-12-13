// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What a plate is made of, from left to right. */
private sealed interface Part {
    /** Characters; the [collected] part is what the app collects (underlined). */
    data class Chars(val text: String, val collected: Boolean = false) : Part

    /** The seals of a German plate: state coat of arms above the registration stamp. */
    data object Seals : Part

    /** A coat of arms, drawn as a plain shield (the real ones differ per state and canton). */
    data object Crest : Part
}

/** One sample plate: colours, the blue strip at the left or right and the parts in between. */
private class PlateStyle(
    val background: Color,
    val ink: Color,
    val euLetters: String?,
    val parts: List<Part>,
    /** French plates: region logo and département number in a band at the right. */
    val territorial: String? = null,
)

private val White = Color(0xFFFFFFFF)
private val Yellow = Color(0xFFF7C600)
private val EuBlue = Color(0xFF003399)
private val Ink = Color(0xFF1B1B1B)
private val Red = Color(0xFFC8102E)
private val Marker = Color(0xFFFFB300)

/** A sample for the country (the code is the one the description explains), or null for none. */
private fun styleOf(code: String): PlateStyle? = when (code) {
    "DE" -> PlateStyle(White, Ink, "D", listOf(Part.Chars("MB", true), Part.Seals, Part.Chars("AB 1234")))
    "AT" -> PlateStyle(White, Ink, "A", listOf(Part.Chars("KG", true), Part.Crest, Part.Chars("123 AB")))
    "CH" -> PlateStyle(White, Ink, null, listOf(Part.Chars("ZH", true), Part.Crest, Part.Chars("123456")))
    "FR" -> PlateStyle(White, Ink, "F", listOf(Part.Chars("AB-123-CD")), territorial = "75")
    "NL" -> PlateStyle(Yellow, Ink, "NL", listOf(Part.Chars("12-AB-34")))
    "BE" -> PlateStyle(White, Red, "B", listOf(Part.Chars("1-ABC-123")))
    else -> null
}

/** The only part that is collected, as text for the screen reader and the caption. */
private fun collectedOf(style: PlateStyle): String? =
    style.territorial ?: style.parts.filterIsInstance<Part.Chars>().firstOrNull { it.collected }?.text

/** A drawn sample plate of the country, with the collected part marked. Nothing if there is no sample. */
@Composable
fun PlatePreview(country: Country, modifier: Modifier = Modifier) {
    val style = styleOf(country.code) ?: return
    val collected = collectedOf(style)
    val sample = style.parts.filterIsInstance<Part.Chars>().joinToString(" ") { it.text } +
        (style.territorial?.let { " $it" } ?: "")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier
                .height(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(style.background)
                .border(2.dp, Ink, RoundedCornerShape(8.dp))
                .clearAndSetSemantics { contentDescription = sample },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            style.euLetters?.let { EuStrip(it) }
            Row(
                Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                style.parts.forEach { PartView(it, style.ink) }
            }
            style.territorial?.let { TerritorialBand(it) }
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
private fun PartView(part: Part, ink: Color) {
    when (part) {
        is Part.Chars -> Text(
            part.text,
            Modifier.then(if (part.collected) Modifier.drawBehind { underline() } else Modifier),
            color = ink, fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif,
            textAlign = TextAlign.Center, maxLines = 1,
        )
        Part.Seals -> Column(Modifier.height(48.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Disc(Color(0xFFB0B0B0), 22.dp)
            Disc(Color(0xFFC8102E), 22.dp)
        }
        Part.Crest -> Crest(Modifier.size(width = 28.dp, height = 34.dp))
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
