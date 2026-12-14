// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Shown once after the installation: home country and the optional features, all off until chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Onboarding(vm: AtlasViewModel) {
    Surface(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.safeDrawingPadding(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 24.dp)) {
            item {
                Text(stringResource(R.string.welcome_title), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                Text(
                    stringResource(R.string.welcome_text), Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(stringResource(R.string.start_country), Modifier.padding(horizontal = 16.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    vm.countries.forEach { c ->
                        FilterChip(vm.defaultCode == c.code, { vm.toggleDefault(c) }, label = { Text(flag(c.code) + "  " + c.code) })
                    }
                }
            }
            toggleItems(vm)
            item {
                Button({ vm.finishOnboarding() }, Modifier.fillMaxWidth().padding(16.dp)) { Text(stringResource(R.string.welcome_start)) }
                Spacer(Modifier.padding(4.dp))
            }
        }
    }
}
