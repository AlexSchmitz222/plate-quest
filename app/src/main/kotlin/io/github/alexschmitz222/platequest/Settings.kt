// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Start country, language, backup and the sources and licences of everything the app shows. */
@Composable
fun SettingsTab(vm: AtlasViewModel) {
    val activity = LocalContext.current as? Activity
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(vm::exportTo)
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importFrom) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(stringResource(R.string.start_country), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.countries.forEach { c ->
                    FilterChip(vm.defaultCode == c.code, { vm.toggleDefault(c) }, label = { Text(c.code) })
                }
            }
        }
        item {
            Text(stringResource(R.string.language_label), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf<Pair<String?, Int>>(
                    null to R.string.language_system, "de" to R.string.language_de, "en" to R.string.language_en,
                ).forEach { (code, label) ->
                    FilterChip(vm.language == code, {
                        vm.chooseLanguage(code)
                        activity?.recreate()
                    }, label = { Text(stringResource(label)) })
                }
            }
        }
        item {
            Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ export.launch("plate-quest-backup.json") }) { Text(stringResource(R.string.export_button)) }
                Button({ import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                    Text(stringResource(R.string.import_button))
                }
            }
            vm.notice?.let { Text(stringResource(it)) }
        }
        item { Text(stringResource(R.string.sources_title), style = MaterialTheme.typography.titleMedium) }
        item { Text(stringResource(R.string.licence_app), style = MaterialTheme.typography.bodySmall) }
        items(vm.packs) { pack ->
            Column(Modifier.fillMaxWidth()) {
                Text(pack.displayName(vm.language ?: systemLocale().language), style = MaterialTheme.typography.titleSmall)
                Text(pack.source, style = MaterialTheme.typography.bodySmall)
                Text(pack.license, style = MaterialTheme.typography.bodySmall)
                vm.geo(vm.countries.first { it.code == pack.code })?.let {
                    Text(it.attribution, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text(stringResource(R.string.licence_icons), style = MaterialTheme.typography.bodySmall) }
    }
}
