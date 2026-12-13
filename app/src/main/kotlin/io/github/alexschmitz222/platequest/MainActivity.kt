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
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
    data class Added(val region: Region) : Outcome
    data class Choose(val options: List<Region>) : Outcome
    data class Missing(val input: String) : Outcome
}

class AtlasViewModel(app: Application) : AndroidViewModel(app) {
    private val store = AtlasStore(app)
    private val language = Locale.getDefault().language
    val countries: List<Country> = store.loadPacks().map { it.toCountry(language) }
    // Codes overlap between countries (BE is Beckum and Bern), so each country has its own parser.
    private val parsers: Map<String, PlateParser> = countries.associate { it.code to PlateParser(it.regions) }

    var atlas: Atlas by mutableStateOf(store.load()); private set
    var outcome: Outcome? by mutableStateOf(null); private set
    var selected: Country? by mutableStateOf(countries.firstOrNull()); private set

    fun select(country: Country) { selected = country; outcome = null }

    fun enter(text: String) {
        val country = selected ?: return
        outcome = when (val r = parsers.getValue(country.code).parse(text)) {
            is ParseResult.Match -> { mark(country, r.region); Outcome.Added(r.region) }
            is ParseResult.Ambiguous -> Outcome.Choose(r.candidates)
            is ParseResult.NotFound -> Outcome.Missing(r.input)
        }
    }

    fun choose(region: Region) {
        val country = selected ?: return
        mark(country, region); outcome = Outcome.Added(region)
    }

    private fun mark(country: Country, region: Region) {
        atlas = atlas.mark(country, region, System.currentTimeMillis())
        store.save(atlas)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { HomeScreen() } }
    }
}

/** Code, district, state and the origin town with the code letters in bold: KÖThen. */
@Composable
private fun RegionDetails(region: Region) {
    Column {
        Text(stringResource(R.string.found_region, region.name, region.code), style = MaterialTheme.typography.titleMedium)
        region.state?.let { Text(it) }
        region.origin?.let { town ->
            val marked = region.originHighlight().toSet()
            Text(buildAnnotatedString {
                append(stringResource(R.string.origin_label) + ": ")
                town.forEachIndexed { i, ch ->
                    if (i in marked) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(ch.uppercaseChar()) } else append(ch)
                }
            })
        }
    }
}

@Composable
private fun HomeScreen(vm: AtlasViewModel = viewModel()) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.countries.forEach { c ->
                FilterChip(selected = c == vm.selected, onClick = { vm.select(c) }, label = { Text(c.code) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.plate_hint)) }, singleLine = true)
            Button({ vm.enter(text); text = "" }, enabled = text.isNotBlank() && vm.selected != null) { Text(stringResource(R.string.add)) }
        }
        when (val o = vm.outcome) {
            is Outcome.Added -> RegionDetails(o.region)
            is Outcome.Missing -> Text(stringResource(R.string.not_found, o.input))
            is Outcome.Choose -> Column {
                Text(stringResource(R.string.pick_one))
                o.options.forEach { r ->
                    TextButton({ vm.choose(r) }) { Text(listOfNotNull("${r.code} – ${r.name}", r.state).joinToString(", ")) }
                }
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
                        val bonus = if (p.bonus > 0) " " + stringResource(R.string.bonus_format, p.bonus) else ""
                        Text(stringResource(R.string.progress_format, p.found, p.total) + bonus)
                    }
                    LinearProgressIndicator(progress = { p.fraction.toFloat() }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
