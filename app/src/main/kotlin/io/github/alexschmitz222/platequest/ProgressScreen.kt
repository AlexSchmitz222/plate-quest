// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.Country

/** "Fortschritt": how far along each country is. A tap on a country opens its collection. */
@Composable
fun ProgressScreen(vm: AtlasViewModel, onOpen: (Country) -> Unit, modifier: Modifier = Modifier) {
    val progress = vm.countries.associateWith { vm.atlas.progress(it) }
    val found = progress.values.sumOf { it.found }
    val total = progress.values.sumOf { it.total }
    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { if (total == 0) 0f else found.toFloat() / total },
                            Modifier.size(96.dp), strokeWidth = 10.dp,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                        )
                        Text(
                            "${if (total == 0) 0 else found * 100 / total}%",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Column {
                        Text(found.toString(), style = MaterialTheme.typography.displayMedium)
                        Text(stringResource(R.string.overall, total), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        items(vm.countries, key = { it.code }) { country ->
            val p = progress.getValue(country)
            ElevatedCard(Modifier.fillMaxWidth().clickable { onOpen(country) }, shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(flag(country.code), style = MaterialTheme.typography.headlineMedium)
                        Text(country.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.progress_format, p.found, p.total), style = MaterialTheme.typography.titleMedium)
                    }
                    LinearProgressIndicator(
                        progress = { p.fraction.toFloat() },
                        Modifier.fillMaxWidth().height(8.dp),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                    if (p.bonus > 0) SuggestionChip(onClick = {}, label = { Text(stringResource(R.string.bonus_format, p.bonus)) })
                }
            }
        }
    }
}
