// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package io.github.alexschmitz222.platequest

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import io.github.alexschmitz222.platequest.core.GeoPack
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.alexschmitz222.platequest.core.Achievements
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.rotate
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.byState

private enum class Filter { ALL, FOUND, MISSING }

/** "Sammlung": every code of the country, as a list by state or as the atlas map. */
@Composable
fun CollectionScreen(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    var mapMode by rememberSaveable { mutableStateOf(false) }
    // The state chosen in the chips (null: all); it applies to the list and to the map, and is forgotten with the country.
    var stateFilter by rememberSaveable(vm.selected?.code) { mutableStateOf<String?>(null) }
    // Country chips and the list/map switch; in the list they scroll away with it, which gives the list more room.
    val header: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CountryRow(vm)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                listOf(false to (R.drawable.ic_format_list_bulleted to R.string.list_view), true to (R.drawable.ic_map to R.string.map_view))
                    .forEachIndexed { i, (map, labelled) ->
                        SegmentedButton(
                            selected = mapMode == map,
                            onClick = { mapMode = map },
                            shape = SegmentedButtonDefaults.itemShape(i, 2),
                            icon = { SymbolIcon(labelled.first, null, size = 18.dp) },
                        ) { Text(stringResource(labelled.second)) }
                    }
            }
            StateChips(vm, stateFilter) { stateFilter = it }
        }
    }
    val country = vm.selected
    if (country != null && country.hasRegions && !mapMode) {
        RegionList(vm, header, modifier, stateFilter)
    } else Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        header()
        if (country != null && !country.hasRegions) CountryStatus(vm, country) else AtlasMap(vm, stateFilter)
    }
}

/** A country without regions has one entry only: the card tells whether it was seen and when. */
@Composable
private fun CountryStatus(vm: AtlasViewModel, country: Country) {
    val first = vm.atlas.sighting(country.code, null)?.firstSeenMillis
    val text = if (first == null) stringResource(R.string.country_not_seen)
    else stringResource(R.string.country_seen_on, java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG).format(first))
    ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = MaterialTheme.shapes.large) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(flag(country.code), style = MaterialTheme.typography.headlineMedium)
            Column(Modifier.weight(1f)) {
                Text(country.name, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (first != null) SymbolIcon(R.drawable.ic_check_circle, null)
        }
    }
}

/** The sample plate; a tap opens the guide "How plates are built" on a page of its own (it holds the text and the kinds of plates). */
@Composable
fun PlateInfo(country: Country, modifier: Modifier = Modifier.padding(horizontal = 16.dp)) {
    if (country.description == null) return
    var open by rememberSaveable(country.code) { mutableStateOf(false) }
    ElevatedCard(
        modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.plate_guide_open)) { open = true },
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SymbolIcon(R.drawable.ic_information_outline, null)
                Text(stringResource(R.string.plate_info_title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                SymbolIcon(R.drawable.ic_chevron_right, null)
            }
            PlatePreview(country, Modifier.fillMaxWidth())
        }
    }
    if (open) PlateGuide(country) { open = false }
}

/** "All" and one chip per state of the selected country (only where there are several); a completed state has a check mark. */
@Composable
private fun StateChips(vm: AtlasViewModel, selected: String?, onSelect: (String?) -> Unit) {
    val country = vm.selected ?: return
    val states = remember(vm.atlas, country) { vm.atlas.byState(country).filter { g -> g.state != null && g.entries.any { !it.region.bonus } } }
    if (states.size < 2) return
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
        item { FilterChip(selected == null, { onSelect(null) }, label = { Text(stringResource(R.string.filter_all)) }) }
        items(states, key = { it.state!! }) { g ->
            FilterChip(
                selected == g.state, { onSelect(if (selected == g.state) null else g.state) }, label = { Text(g.state!!) },
                leadingIcon = if (g.progress.complete) { { SymbolIcon(R.drawable.ic_check_circle, null, size = 18.dp) } } else null,
            )
        }
    }
}

@Composable
private fun AtlasMap(vm: AtlasViewModel, stateFilter: String? = null) {
    val country = vm.selected ?: return
    val geo = vm.geo(country)
    if (geo == null) {
        Text(stringResource(R.string.no_map), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val found = vm.atlas.all.filter { it.countryCode == country.code }.mapNotNull { it.regionCode }.toSet()
    // The base map is optional on top of the online maps switch, and only drawn while that is on.
    var basemap by rememberSaveable { mutableStateOf(true) }
    val online = vm.onlineMaps && basemap
    val counted = remember(country) { country.regions.filter { !it.bonus }.map { it.code }.toSet() }
    // A chosen state: the map fits it and hatches what is still missing there.
    val focus = remember(vm.atlas, country, stateFilter) {
        stateFilter?.let { st -> vm.atlas.byState(country).firstOrNull { it.state == st }?.entries?.filter { !it.region.bonus }?.map { it.region.code }?.toSet() }
    }
    val scene = remember(geo, found, online, focus) { io.github.alexschmitz222.platequest.core.MapScenes.atlas(geo, found, mercator = online, countedCodes = counted, focusCodes = focus) }
    val p = vm.atlas.progress(country)
    var sheet: Region? by remember { mutableStateOf(null) }
    // A district with several plate codes: pick which one to open.
    var choices: List<Region> by remember { mutableStateOf(emptyList()) }
    if (choices.isNotEmpty()) androidx.compose.material3.AlertDialog(
        onDismissRequest = { choices = emptyList() },
        title = { Text(stringResource(R.string.pick_code)) },
        text = {
            Column {
                choices.forEach { r ->
                    ListItem(
                        headlineContent = { Text(r.name) },
                        leadingContent = { Text(r.code, style = MaterialTheme.typography.titleMedium) },
                        trailingContent = if (found.contains(r.code)) { { SymbolIcon(R.drawable.ic_check_circle, stringResource(R.string.filter_found)) } } else null,
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { sheet = r; choices = emptyList() },
                    )
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ choices = emptyList() }) { Text(stringResource(R.string.close)) } },
    )
    ElevatedCard(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).verticalScroll(rememberScrollState()), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val stateProgress = stateFilter?.let { st -> vm.atlas.byState(country).firstOrNull { it.state == st }?.progress }
            Text(
                if (stateProgress != null) stringResource(R.string.progress_in_state, stateProgress.found, stateProgress.total, stateFilter) else stringResource(R.string.progress_format, p.found, p.total),
                style = MaterialTheme.typography.titleLarge,
            )
            val onTap = { shape: io.github.alexschmitz222.platequest.core.SceneShape ->
                // Prefer regular codes over special ones that share the district; several regular ones are offered.
                val all = geo.codesOf(shape.id).mapNotNull { c -> country.regions.firstOrNull { it.code == c } }.sortedBy { it.bonus }
                val regular = all.filter { !it.bonus }
                if (regular.size > 1) choices = regular else sheet = all.firstOrNull()
            }
            val description = stringResource(R.string.map_of, country.name)
            val camera = scene.camera
            ZoomableMap(scene, if (online) camera else null, description, onTap = onTap) { zoom ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (vm.onlineMaps) FilterChip(basemap, { basemap = !basemap }, label = { Text(stringResource(R.string.basemap)) },
                        leadingIcon = { SymbolIcon(R.drawable.ic_map, null, size = 18.dp) })
                    Spacer(Modifier.weight(1f))
                    ZoomButtons(zoom)
                }
            }
            Reveal(online) { MapAttribution() }
            if (scene.shapes.any { it.role == io.github.alexschmitz222.platequest.core.ShapeRole.PARTIAL }) {
                Text(stringResource(if (focus != null) R.string.map_hatched_state else R.string.map_partial), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val context = LocalContext.current
            val shareTitle = stringResource(R.string.share_progress)
            androidx.compose.material3.OutlinedButton({
                val stats = vm.stats()
                val goals = reachedTitles(context, vm.goals(stats))
                ShareImage.shareProgress(
                    context, ShareImage.renderProgress(country, geo, found, p, goals),
                    "plate-quest-${country.code.lowercase()}", shareTitle,
                )
            }, Modifier.fillMaxWidth()) {
                SymbolIcon(R.drawable.ic_share_variant_outline, null, size = 18.dp)
                Text(shareTitle, Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.map_tap_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(geo.attribution, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    sheet?.let { RegionSheet(vm, country, it) { sheet = null } }
}

@Composable
private fun RegionList(vm: AtlasViewModel, header: @Composable () -> Unit, modifier: Modifier = Modifier, stateFilter: String? = null) {
    val country = vm.selected ?: return
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var sheet: Region? by remember(country.code) { mutableStateOf(null) }
    // Everything starts folded and only one state is open at a time; a search shows every match.
    var openState by rememberSaveable { mutableStateOf<String?>(null) }
    // A country without states (CZ, CH, IE) has its regular codes in one group without a state, next to
    // groups of bonus codes only (CH: special plates). That group is listed first, open and without a header.
    val (groups, loose) = remember(vm.atlas, country) {
        val all = vm.atlas.byState(country)
        val loose = all.singleOrNull { g -> g.state == null }?.takeIf { g ->
            all.none { o -> o !== g && o.entries.any { !it.region.bonus } }
        }
        Pair(listOfNotNull(loose) + all.filter { it !== loose }, loose)
    }
    val geo = vm.geo(country)
    // The header (chips, switch, search, filters) leaves with a scroll down and returns at once with the first
    // scroll up, not only at the top of the list, like the bars of YouTube or Gmail.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val headerHeight = remember { intArrayOf(0) }
    var offset by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val connection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                // Nothing to hide when the list fits on the screen.
                if (available.y < 0 && !listState.canScrollForward && offset == 0f) return androidx.compose.ui.geometry.Offset.Zero
                val old = offset
                offset = (offset + available.y).coerceIn(-headerHeight[0].toFloat(), 0f)
                return androidx.compose.ui.geometry.Offset(0f, offset - old)
            }
        }
    }
    // From 840 dp (Material 3 "expanded") the details open next to the list instead of in a sheet.
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840
    androidx.compose.foundation.layout.Row(modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxHeight().nestedScroll(connection)) {
        Box(
            Modifier.clipToBounds().layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                headerHeight[0] = placeable.height
                val shown = (placeable.height + offset.toInt()).coerceAtLeast(0)
                layout(placeable.width, shown) { placeable.placeRelative(0, offset.toInt()) }
            },
        ) {
            Column {
                header()
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    placeholder = { Text(stringResource(R.string.search_regions)) },
                    leadingIcon = { SymbolIcon(R.drawable.ic_magnify, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) androidx.compose.material3.IconButton({ query = "" }) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.clear)) }
                    },
                    singleLine = true, shape = MaterialTheme.shapes.extraLarge,
                )
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.filter_all, R.string.filter_found, R.string.filter_missing).forEachIndexed { i, label ->
                        FilterChip(filter == i, { filter = i }, label = { Text(stringResource(label)) })
                    }
                }
            }
        }
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
        run {
            groups.filter { stateFilter == null || it.state == stateFilter }.forEach { g ->
                val entries = g.entries.filter { e ->
                    (filter == Filter.ALL.ordinal || (filter == Filter.FOUND.ordinal) == e.found) &&
                        (filter != Filter.MISSING.ordinal || !e.region.bonus) &&
                        (query.isBlank() || e.region.code.contains(query, true) || e.region.name.contains(query, true) ||
                            e.region.origin?.contains(query, true) == true)
                }
                if (entries.isEmpty()) return@forEach
                if (g !== loose) stickyHeader(key = "h-${g.state}") {
                    val key = g.state.orEmpty()
                    val open = query.isNotBlank() || stateFilter != null || key == openState
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Surface(
                            Modifier.animateItem().fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clickable(
                                onClickLabel = stringResource(if (open) R.string.fold_group else R.string.unfold_group),
                            ) { openState = if (key == openState) null else key },
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            val p = g.progress
                            Row(Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(g.state ?: stringResource(R.string.other), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                if (p.total > 0) Text(stringResource(R.string.progress_format, p.found, p.total), style = MaterialTheme.typography.titleSmall)
                                SymbolIcon(R.drawable.ic_chevron_right, null, Modifier.size(32.dp).rotate(animatedRotation(open)).padding(start = 4.dp))
                            }
                        }
                    }
                }
                items(if (g === loose || query.isNotBlank() || stateFilter != null || g.state.orEmpty() == openState) entries else emptyList(), key = { "${g.state}-${it.region.code}" }) { e ->
                    ListItem(
                        headlineContent = { Text(e.region.name) },
                        supportingContent = e.region.origin?.let { { OriginLabel(e.region) } },
                        leadingContent = { CodeBadge(e.region.code, e.found) },
                        trailingContent = if (e.found || geo != null) {
                            {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (e.found) SymbolIcon(R.drawable.ic_check_circle, stringResource(R.string.filter_found), tint = MaterialTheme.colorScheme.primary)
                                    if (geo != null) RegionThumb(geo, e.region)
                                }
                            }
                        } else null,
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.animateItem().clickable { sheet = e.region },
                    )
                }
            }
        }
    }
    }
    val open = sheet
    if (wide && open != null) androidx.compose.material3.Surface(Modifier.weight(1f).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            androidx.compose.material3.IconButton({ sheet = null }, Modifier.align(Alignment.End)) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.close)) }
            RegionDetail(vm, country, open, { sheet = null })
        }
    }
    }
    if (!wide) sheet?.let { RegionSheet(vm, country, it) { sheet = null } }
}

/**
 * Small map of a region's district shape alone for the list rows; nothing for codes without a shape.
 * [country] puts the country's flag into the top left corner (for lists that mix countries).
 */
@Composable
internal fun RegionThumb(geo: GeoPack, region: Region, country: String? = null, size: Dp = 56.dp) {
    // Nationwide codes (army, police, diplomats, ...) have no district: show the whole country.
    val scene = remember(geo, region.code) {
        val scenes = io.github.alexschmitz222.platequest.core.MapScenes
        scenes.outline(geo, region.code, neighbours = true) ?: if (region.special && !region.retired) scenes.outline(geo, null) else null
    } ?: return
    Box(Modifier.size(size).clip(MaterialTheme.shapes.extraSmall).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall)) {
        MapCanvas(scene, stringResource(R.string.map_of, region.name), borders = false)
        if (country != null) {
            Text(
                flag(country), Modifier.align(Alignment.TopStart).padding(2.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), MaterialTheme.shapes.extraSmall).padding(horizontal = 2.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
