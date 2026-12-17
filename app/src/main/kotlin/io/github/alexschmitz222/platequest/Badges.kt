// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.Badge
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Quips

/** A small joke under the live search for a few special inputs; earns the "plate poet" badge. */
@Composable
fun QuipCard(vm: AtlasViewModel, text: String) {
    val index = Quips.keyFor(text, vm.selected?.code)
    // Keep the last joke while the card folds away.
    var last by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    if (index != null) last = index
    LaunchedEffect(index) { if (index != null && Quips.isOdd(index)) vm.earn(Badge.POET) }
    Reveal(index != null) {
        AppCard(Modifier.padding(top = Spacing.small)) {
            Text(stringResource(quipRes(last)), Modifier.padding(Spacing.medium), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The seal of a completed country: pops up with a spring when it first appears. */
@Composable
fun Seal(country: Country, modifier: Modifier = Modifier) {
    val motion = rememberMotion()
    val scale = remember { Animatable(if (motion) 0.4f else 1f) }
    LaunchedEffect(Unit) { if (motion) scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow)) }
    val label = stringResource(R.string.seal_complete, country.name)
    Surface(
        modifier.size(32.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .semantics { contentDescription = label },
        shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) { SymbolIcon(R.drawable.ic_medal_outline, null, size = 20.dp, tint = MaterialTheme.colorScheme.onTertiaryContainer) }
    }
}

/** Draws the content in greys (for stickers that are not earned yet); works on every Android version. */
fun Modifier.grayscale(on: Boolean): Modifier = if (!on) this else drawWithContent {
    drawIntoCanvas { canvas ->
        val paint = androidx.compose.ui.graphics.Paint().apply {
            colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) })
        }
        canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), paint)
        drawContent()
        canvas.restore()
    }
}
