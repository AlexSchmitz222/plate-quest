// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.PlateParser
import io.github.alexschmitz222.platequest.core.Region
import java.util.Locale

/** What the entry field last produced. */
sealed interface Outcome {
    data class Added(val country: Country, val region: Region) : Outcome
    data class Choose(val options: List<Pair<Country, Region>>) : Outcome
    data class Missing(val input: String) : Outcome
}

class AtlasViewModel(app: Application) : AndroidViewModel(app) {
    private val store = AtlasStore(app)
    private val language = Locale.getDefault().language
    val countries: List<Country> = store.loadPacks().map { it.toCountry(language) }
    private val owner: Map<Region, Country> = countries.flatMap { c -> c.regions.map { it to c } }.toMap()
    private val parser = PlateParser(countries.flatMap { it.regions })

    var atlas: Atlas by mutableStateOf(store.load()); private set
    var outcome: Outcome? by mutableStateOf(null); private set

    fun enter(text: String) {
        outcome = when (val r = parser.parse(text)) {
            is ParseResult.Match -> { mark(r.region); Outcome.Added(owner.getValue(r.region), r.region) }
            is ParseResult.Ambiguous -> Outcome.Choose(r.candidates.map { owner.getValue(it) to it })
            is ParseResult.NotFound -> Outcome.Missing(r.input)
        }
    }

    fun choose(country: Country, region: Region) {
        mark(region); outcome = Outcome.Added(country, region)
    }

    private fun mark(region: Region) {
        atlas = atlas.mark(owner.getValue(region), region, System.currentTimeMillis())
        store.save(atlas)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { HomeScreen() } }
    }
}

@Composable
private fun HomeScreen(vm: AtlasViewModel = viewModel()) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.plate_hint)) }, singleLine = true)
            Button({ vm.enter(text); text = "" }, enabled = text.isNotBlank()) { Text(stringResource(R.string.add)) }
        }
        when (val o = vm.outcome) {
            is Outcome.Added -> Text(stringResource(R.string.found_region, o.region.name, o.region.code))
            is Outcome.Missing -> Text(stringResource(R.string.not_found, o.input))
            is Outcome.Choose -> Column {
                Text(stringResource(R.string.pick_one))
                o.options.forEach { (c, r) -> TextButton({ vm.choose(c, r) }) { Text("${r.code} – ${r.name} (${c.code})") } }
            }
            null -> {}
        }
        if (vm.countries.isEmpty()) Text(stringResource(R.string.no_packs))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(vm.countries) { country ->
                val p = vm.atlas.progress(country)
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(country.name, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.progress_format, p.found, p.total))
                    }
                    LinearProgressIndicator(progress = { p.fraction.toFloat() }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
