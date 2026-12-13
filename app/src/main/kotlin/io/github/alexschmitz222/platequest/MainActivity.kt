// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import io.github.alexschmitz222.platequest.core.byState
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.GeoPack
import io.github.alexschmitz222.platequest.core.MapScenes
import io.github.alexschmitz222.platequest.core.ParseResult
import io.github.alexschmitz222.platequest.core.PlateParser
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.AtlasExport
import java.util.Locale

/** What the entry field last produced. */
sealed interface Outcome {
    data class Added(val region: Region) : Outcome
    data class Choose(val options: List<Region>) : Outcome
    data class Missing(val input: String) : Outcome
}

class AtlasViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = AtlasStore(app)
    val packs = store.loadPacks()
    // Codes overlap between countries (BE is Beckum and Bern), so each country has its own parser.
    private val parsers: Map<String, PlateParser> = packs.associate { it.code to PlateParser(it.toCountry("en").regions) }

    /** Language chosen in the app, or null for the system language. */
    var language: String? by mutableStateOf(store.language); private set
    var countries: List<Country> by mutableStateOf(packs.map { it.toCountry(languageCode()) }); private set

    private val geoCache = mutableMapOf<String, GeoPack?>()

    /** Offline map data of a country, loaded on first use; null if the country has none yet. */
    fun geo(country: Country): GeoPack? = geoCache.getOrPut(country.code) { store.loadGeo(country.code) }

    var atlas: Atlas by mutableStateOf(store.load()); private set
    var outcome: Outcome? by mutableStateOf(null); private set
    /** Result of the last backup action, as a string resource. */
    var notice: Int? by mutableStateOf(null); private set
    var defaultCode: String? by mutableStateOf(store.defaultCountry); private set
    private var selectedCode: String? by mutableStateOf(defaultCode ?: countries.firstOrNull()?.code)
    val selected: Country? get() = countries.firstOrNull { it.code == selectedCode }

    private fun languageCode() = language ?: systemLocale().language

    fun chooseLanguage(code: String?) {
        language = code
        store.language = code
        countries = packs.map { it.toCountry(languageCode()) }
    }

    /** The start country; choosing the current one again clears it. */
    fun toggleDefault(country: Country) {
        defaultCode = if (defaultCode == country.code) null else country.code
        store.defaultCountry = defaultCode
    }

    fun select(country: Country) { selectedCode = country.code; outcome = null }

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

    /** A country without regions (NL, BE) is collected as a whole. */
    fun markCountry() {
        val country = selected ?: return
        atlas = atlas.markCountry(country, System.currentTimeMillis())
        store.save(atlas)
    }

    /** Marks a region as seen or, if it was found already, removes it again (mistaken entry). */
    fun toggle(region: Region) {
        val country = selected ?: return
        if (atlas.isFound(country.code, region.code)) {
            atlas = atlas.unmark(country.code, region.code)
            store.save(atlas)
            if ((outcome as? Outcome.Added)?.region == region) outcome = null
        } else mark(country, region)
    }

    private fun mark(country: Country, region: Region) {
        atlas = atlas.mark(country, region, System.currentTimeMillis())
        store.save(atlas)
    }

    fun exportTo(uri: Uri) {
        notice = runCatching {
            app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(AtlasExport.export(atlas).toByteArray()) }
        }.fold({ R.string.export_done }, { R.string.export_failed })
    }

    /** Merges a backup into the collection; nothing is lost. */
    fun importFrom(uri: Uri) {
        notice = runCatching {
            val text = app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            atlas = atlas.merge(AtlasExport.import(text))
            store.save(atlas)
        }.fold({ R.string.import_done }, { R.string.import_failed })
    }

    fun dismissNotice() { notice = null }
}

/** The system language, whatever the app currently forces on its own context. */
fun systemLocale(): Locale = Resources.getSystem().configuration.locales[0]

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(base: Context) {
        val chosen = AtlasStore(base).language
        if (chosen == null) { Locale.setDefault(systemLocale()); super.attachBaseContext(base); return }
        val locale = Locale.forLanguageTag(chosen)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { HomeScreen() } }
    }
}

/** Code, district, state and the origin town with the code letters in bold: KÖThen. */
@Composable
private fun RegionDetails(region: Region, geo: GeoPack?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        geo?.let { g ->
            val scene = remember(g, region.code) { MapScenes.forRegion(g, region.code) }
            if (scene != null) {
                MapCanvas(scene, stringResource(R.string.map_of, region.name))
                Text(g.attribution, style = MaterialTheme.typography.labelSmall)
            }
        }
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

/** All districts of the selected country; the collected ones are coloured. */
@Composable
private fun AtlasTab(vm: AtlasViewModel) {
    val country = vm.selected ?: return
    val geo = vm.geo(country)
    if (geo == null) { Text(stringResource(R.string.no_map)); return }
    val found = vm.atlas.all.filter { it.countryCode == country.code }.mapNotNull { it.regionCode }.toSet()
    val scene = remember(geo, found) { MapScenes.atlas(geo, found) }
    val p = vm.atlas.progress(country)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(country.name + " – " + stringResource(R.string.progress_format, p.found, p.total), style = MaterialTheme.typography.titleMedium)
        MapCanvas(scene, stringResource(R.string.map_of, country.name))
        Text(geo.attribution, style = MaterialTheme.typography.labelSmall)
    }
}

/** All regions of the selected country grouped by state; found ones are marked. */
@Composable
private fun ListTab(vm: AtlasViewModel) {
    val country = vm.selected ?: return
    var missingOnly by rememberSaveable { mutableStateOf(false) }
    var detail: Region? by remember { mutableStateOf(null) }
    val groups = remember(vm.atlas, country) { vm.atlas.byState(country) }
    detail?.let { RegionDialog(vm, country, it) { detail = null } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(missingOnly, { missingOnly = !missingOnly }, label = { Text(stringResource(R.string.missing_only)) })
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            groups.forEach { g ->
                val entries = if (missingOnly) g.entries.filterNot { it.found || it.region.bonus } else g.entries
                if (entries.isEmpty()) return@forEach
                item(key = "state-${g.state}") {
                    val p = g.progress
                    val bonus = if (p.bonus > 0) " " + stringResource(R.string.bonus_format, p.bonus) else ""
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(g.state ?: stringResource(R.string.other), style = MaterialTheme.typography.titleMedium)
                        Text(if (p.total == 0) "" else stringResource(R.string.progress_format, p.found, p.total) + bonus)
                    }
                }
                items(entries, key = { "${g.state}-${it.region.code}" }) { e ->
                    val color = if (e.found) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Text(
                        (if (e.found) "✓ " else "   ") + "${e.region.code} – ${e.region.name}",
                        Modifier.fillMaxWidth().clickable { detail = e.region },
                        color = color,
                        fontWeight = if (e.found) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun RegionDialog(vm: AtlasViewModel, country: Country, region: Region, onClose: () -> Unit) {
    val found = vm.atlas.isFound(country.code, region.code)
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton({ vm.toggle(region) }) {
                Text(stringResource(if (found) R.string.remove_seen else R.string.mark_seen))
            }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
        text = { RegionDetails(region, vm.geo(country)) },
    )
}

@Composable
private fun HomeScreen(vm: AtlasViewModel = viewModel()) {
    var text by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.countries.forEach { c ->
                FilterChip(selected = c == vm.selected, onClick = { vm.select(c) }, label = { Text(c.code) })
            }
        }
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.tab_search)) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.tab_atlas)) })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(stringResource(R.string.tab_list)) })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text(stringResource(R.string.tab_more)) })
        }
        if (tab == 1) { AtlasTab(vm); return@Column }
        if (tab == 2) { ListTab(vm); return@Column }
        if (tab == 3) { SettingsTab(vm); return@Column }
        if (vm.selected?.hasRegions == false) {
            Button({ vm.markCountry() }) { Text(stringResource(R.string.mark_seen)) }
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.plate_hint)) }, singleLine = true)
            Button({ vm.enter(text); text = "" }, enabled = text.isNotBlank() && vm.selected != null) { Text(stringResource(R.string.add)) }
        }
        when (val o = vm.outcome) {
            is Outcome.Added -> Column {
                RegionDetails(o.region, vm.selected?.let { vm.geo(it) })
                TextButton({ vm.toggle(o.region) }) { Text(stringResource(R.string.remove_seen)) }
            }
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
