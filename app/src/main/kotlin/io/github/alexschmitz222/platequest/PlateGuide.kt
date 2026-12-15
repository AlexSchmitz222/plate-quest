// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.alexschmitz222.platequest.core.Country

/**
 * "How plates are built" on a page of its own: the sample plate with numbered parts and a short line for each,
 * then one small plate in its own colours for every kind of plate, and the description in words last.
 */
@Composable
fun PlateGuide(country: Country, onBack: () -> Unit) {
    Dialog(onBack, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Page(R.string.plate_info_title, onBack) { padding ->
                Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(country.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    val plate = country.plate
                    if (plate != null) ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PlatePreview(country, Modifier.fillMaxWidth(), numbered = true)
                            plateElements(plate).forEachIndexed { i, element ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(24.dp).background(Color(0xFFFFB300), CircleShape), contentAlignment = Alignment.Center) {
                                        Text((i + 1).toString(), color = Color(0xFF1B1B1B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(stringResource(elementText(element)), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    if (country.plateTypes.isNotEmpty()) {
                        Text(stringResource(R.string.plate_types_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        country.plateTypes.forEach { type ->
                            ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    PlatePreview(country, Modifier, compact = true, background = type.background, ink = type.ink, stripe = type.stripe, suffix = type.suffix)
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(type.title, style = MaterialTheme.typography.titleSmall)
                                        Text(type.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    country.description?.let {
                        Text(stringResource(R.string.plate_guide_words), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun elementText(element: PlateElement): Int = when (element) {
    PlateElement.EU -> R.string.guide_eu
    PlateElement.CODE -> R.string.guide_code
    PlateElement.SEALS -> R.string.guide_seals
    PlateElement.CREST -> R.string.guide_crest
    PlateElement.SERIAL -> R.string.guide_serial
    PlateElement.REGIONAL -> R.string.guide_regional
}
