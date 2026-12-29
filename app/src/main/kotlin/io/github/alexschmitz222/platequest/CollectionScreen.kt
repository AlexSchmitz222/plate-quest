// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package io.github.alexschmitz222.platequest

import androidx.compose.ui.semantics.role
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import io.github.alexschmitz222.platequest.core.GeoPack
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.Stable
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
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

/** Search text, filter and whether the search field is open: the tools of a list of codes (collection and state page). */
@Stable
private class ListTools(query: String = "", filter: Filter = Filter.ALL, searching: Boolean = false) {
    var query by mutableStateOf(query)
    var filter by mutableStateOf(filter)
    var searching by mutableStateOf(searching)
    /** A flat list of matches replaces the state tiles. */
    val active get() = query.isNotBlank() || filter != Filter.ALL

    fun matches(e: io.github.alexschmitz222.platequest.core.Entry): Boolean {
        val isIn = io.github.alexschmitz222.platequest.core.PlateParser::isInName
        return (filter == Filter.ALL || (filter == Filter.FOUND) == e.found) &&
            (filter != Filter.MISSING || !e.region.bonus) &&
            (query.isBlank() || e.region.code.contains(query.trim(), true) ||
                isIn(query, e.region.name) || e.region.origin?.let { isIn(query, it) } == true)
    }

    companion object {
        /** Keeps the tools when the screen is turned and while another page lies on top. */
        val Saver = androidx.compose.runtime.saveable.listSaver<ListTools, String>(
            { listOf(it.query, it.filter.name, it.searching.toString()) },
            { (query, filter, searching) -> ListTools(query, Filter.valueOf(filter), searching.toBoolean()) },
        )
    }
}

/** The search button of the list; it opens the search field under the header. */
@Composable
private fun SearchButton(tools: ListTools) =
    ToolButton(R.drawable.ic_magnify, stringResource(R.string.search_open), { tools.searching = !tools.searching; if (!tools.searching) tools.query = "" }, active = tools.searching)

/**
 * The filter button, in the list and on the map alike: in the list a menu (all, found, missing), on the map [onState]
 * (the sheet that picks a state). An active filter shows as a filled button.
 */
@Composable
private fun FilterButton(tools: ListTools, map: Boolean, state: String?, onState: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        val chosen = if (map) state ?: stringResource(R.string.state_filter_all) else stringResource(
            when (tools.filter) { Filter.ALL -> R.string.filter_all; Filter.FOUND -> R.string.filter_found; Filter.MISSING -> R.string.filter_missing },
        )
        ToolButton(
            R.drawable.ic_filter_variant, stringResource(if (map) R.string.state_filter_title else R.string.filter_open),
            { if (map) onState() else menu = true }, active = if (map) state != null else tools.filter != Filter.ALL, state = chosen,
        )
        androidx.compose.material3.DropdownMenu(menu && !map, { menu = false }) {
            listOf(Filter.ALL to R.string.filter_all, Filter.FOUND to R.string.filter_found, Filter.MISSING to R.string.filter_missing).forEach { (f, label) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = { tools.filter = f; menu = false },
                    leadingIcon = if (tools.filter == f) { { SymbolIcon(R.drawable.ic_check, null, size = 18.dp) } } else null,
                )
            }
        }
    }
}

/** Search and filter of the list pages (state page): the same two buttons as in the collection header. */
@Composable
private fun ListToolButtons(tools: ListTools) {
    SearchButton(tools)
    FilterButton(tools, map = false, state = null) {}
}

/** The search field under the header; closing it clears the text. */
@Composable
private fun ListSearchField(tools: ListTools, modifier: Modifier = Modifier) {
    Reveal(tools.searching, modifier) {
        val focus = remember { androidx.compose.ui.focus.FocusRequester() }
        // A search that is still there from before (the screen was turned) does not open the keyboard over its matches.
        androidx.compose.runtime.LaunchedEffect(Unit) { if (tools.query.isEmpty()) focus.requestFocus() }
        OutlinedTextField(
            tools.query, { tools.query = it }, Modifier.fillMaxWidth().padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.small).androidx_focus(focus),
            placeholder = { Text(stringResource(R.string.search_regions)) },
            leadingIcon = { SymbolIcon(R.drawable.ic_magnify, null) },
            trailingIcon = {
                androidx.compose.material3.IconButton({ tools.query = ""; tools.searching = false }) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.clear)) }
            },
            singleLine = true, shape = MaterialTheme.shapes.extraLarge,
        )
    }
}

private fun Modifier.androidx_focus(r: androidx.compose.ui.focus.FocusRequester) = this.then(Modifier.focusRequester(r))

/** "Sammlung": every code of the country, as a list by state or as the atlas map. */
@Composable
fun CollectionScreen(vm: AtlasViewModel, onOpenState: (String) -> Unit, modifier: Modifier = Modifier) {
    var mapMode by rememberSaveable { mutableStateOf(false) }
    // The state chosen in the chips of the map (null: all). Forgotten with the country.
    var stateFilter by rememberSaveable(vm.selected?.code) { mutableStateOf<String?>(null) }
    val country = vm.selected
    val tools = rememberSaveable(country?.code, saver = ListTools.Saver) { ListTools() }
    // Country chips, the list/map switch and, in the list, search and filter; the list scrolls them away, which gives it more room.
    // A country without regions has neither list nor map, only its status card, so it gets no switch.
    var stateSheet by rememberSaveable { mutableStateOf(false) }
    val hasStates = remember(vm.atlas, country) { country != null && filterableStates(vm).size >= 2 }
    if (stateSheet) StateFilterSheet(vm, stateFilter, { stateFilter = it }) { stateSheet = false }
    val header: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            CountryRow(vm)
            if (country?.hasRegions == true) Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                ChoiceGroup(
                    listOf(
                        Choice(false, stringResource(R.string.list_view), R.drawable.ic_format_list_bulleted),
                        Choice(true, stringResource(R.string.map_view), R.drawable.ic_map),
                    ),
                    mapMode, { mapMode = it }, Modifier.weight(1f),
                )
                // Only the search is the list's own: on the map it slips out to the right and the switch grows into the room.
                // The filter stays: in the list it filters finds, on the map it picks a state.
                val motion = rememberMotion()
                androidx.compose.animation.AnimatedVisibility(
                    !mapMode,
                    enter = if (motion) Motion.slideAwayIn() else EnterTransition.None,
                    exit = if (motion) Motion.slideAwayOut() else ExitTransition.None,
                ) { SearchButton(tools) }
                androidx.compose.animation.AnimatedVisibility(
                    !mapMode || hasStates,
                    enter = if (motion) Motion.slideAwayIn() else EnterTransition.None,
                    exit = if (motion) Motion.slideAwayOut() else ExitTransition.None,
                ) { FilterButton(tools, mapMode, stateFilter) { stateSheet = true } }
            }
            if (!mapMode && country?.hasRegions == true) ListSearchField(tools)
        }
    }
    // The header (chips, switch, search) stays where it is while list, map and status card fade into each other. In the
    // list it leaves with a scroll down and returns at once with the first scroll up, not only at the top of the list,
    // like the bars of YouTube or Gmail.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val headerHeight = remember { intArrayOf(0) }
    var offset by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(mapMode, country?.code) { offset = 0f }
    val connection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                // Nothing to hide when the list fits on the screen, or on the map.
                if (mapMode || (available.y < 0 && !listState.canScrollForward && offset == 0f)) return androidx.compose.ui.geometry.Offset.Zero
                val old = offset
                offset = (offset + available.y).coerceIn(-headerHeight[0].toFloat(), 0f)
                return androidx.compose.ui.geometry.Offset(0f, offset - old)
            }
        }
    }
    val motion = rememberMotion()
    Column(modifier.nestedScroll(connection)) {
        Box(
            Modifier.clipToBounds().layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
                headerHeight[0] = placeable.height
                val shown = (placeable.height + offset.toInt()).coerceAtLeast(0)
                layout(placeable.width, shown) { placeable.placeRelative(0, offset.toInt()) }
            },
        ) { Box(Modifier.padding(bottom = Spacing.small)) { header() } }
        androidx.compose.animation.Crossfade(
            Triple(country?.code, country?.hasRegions == true, mapMode),
            Modifier.weight(1f),
            animationSpec = if (motion) androidx.compose.animation.core.tween(Motion.FADE_IN) else androidx.compose.animation.core.snap(),
            label = "collection",
        ) { (_, hasRegions, map) ->
            if (country != null && hasRegions && !map) {
                RegionList(vm, tools, listState, onOpenState, Modifier.fillMaxSize())
            } else Column(Modifier.fillMaxSize().padding(top = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                if (country != null && !hasRegions) CountryStatus(vm, country) else AtlasMap(vm, stateFilter, { stateFilter = it }, Modifier.weight(1f))
            }
        }
    }
}

/** A country without regions has one entry only: the card tells whether it was seen and when. */
@Composable
private fun CountryStatus(vm: AtlasViewModel, country: Country) {
    AppCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.medium)) {
        // The country, then its extras (Åland with Finland), each with whether and when it was seen.
        (listOf(country) + vm.extrasOf(country)).forEach { c ->
            val sighting = vm.atlas.sighting(c.code, null)
            val first = sighting?.firstSeen
            val text = when {
                sighting == null -> stringResource(R.string.country_not_seen)
                first == null -> stringResource(R.string.country_seen_undated)
                else -> stringResource(R.string.country_seen_on, formatDate(first))
            }
            Row(Modifier.padding(Spacing.medium), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                Text(flag(c.code), style = MaterialTheme.typography.headlineMedium)
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (sighting != null) SymbolIcon(R.drawable.ic_check_circle, stringResource(R.string.filter_found), tint = MaterialTheme.colorScheme.primary)
            }
            // A mistaken find (a wrong tap in the search by format) can be taken back here, with Undo in the message.
            if (sighting != null) {
                PillButton(
                    stringResource(R.string.remove_seen), { vm.removeCountry(c) }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline,
                    modifier = Modifier.fillMaxWidth().padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.medium),
                )
            }
        }
    }
}

/** A row that opens the guide "How plates are built" on a page of its own (sample plate, kinds of plates, the text). */
@Composable
fun PlateInfo(country: Country, onOpen: () -> Unit) {
    if (country.description == null) return
    // One quiet row; the sample plate with its numbered parts and the kinds of plates are on the guide page.
    AppCard(Modifier.fillMaxWidth(), onClick = onOpen, onClickLabel = stringResource(R.string.plate_guide_open)) {
        Row(Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.small).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            SymbolIcon(R.drawable.ic_information_outline, null)
            Text(stringResource(R.string.plate_info_title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            SymbolIcon(R.drawable.ic_chevron_right, null)
        }
    }
}

/** The states a map can be narrowed to: those with regular codes. */
private fun filterableStates(vm: AtlasViewModel) =
    vm.selected?.let { c -> vm.atlas.byState(c).filter { g -> g.state != null && g.entries.any { !it.region.bonus } } }.orEmpty()

/** The sheet that picks the state shown on the map: a row per state with its progress. */
@Composable
private fun StateFilterSheet(vm: AtlasViewModel, selected: String?, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    val states = remember(vm.atlas, vm.selected) { filterableStates(vm) }
    val all = stringResource(R.string.state_filter_all)
    androidx.compose.material3.ModalBottomSheet(onDismiss, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.state_filter_title), Modifier.padding(horizontal = Spacing.medium).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            StateFilterRow(all, null, selected == null) { onSelect(null); onDismiss() }
            states.forEach { g ->
                StateFilterRow(g.state!!, stringResource(R.string.progress_format, g.progress.found, g.progress.total), selected == g.state) {
                    onSelect(g.state); onDismiss()
                }
            }
        }
    }
}

/** A row of the state sheet; a filled, rounded surface, so it reads as something to tap. The chosen one is in the selected colour and has a check. */
@Composable
private fun StateFilterRow(name: String, progress: String?, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.medium).selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = Spacing.medium),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            if (progress != null) Text(progress, style = MaterialTheme.typography.bodyMedium)
            if (selected) SymbolIcon(R.drawable.ic_check, null) else Spacer(Modifier.size(24.dp))
        }
    }
}

@Composable
private fun AtlasMap(vm: AtlasViewModel, stateFilter: String?, onStateFilter: (String?) -> Unit, modifier: Modifier = Modifier) {
    val country = vm.selected ?: return
    val geo = vm.geo(country)
    if (geo == null) {
        Text(stringResource(R.string.no_map), Modifier.padding(Spacing.medium), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    val p = vm.atlas.progress(country)
    val sheet = rememberOpenFind(country.code)
    // A district with several plate codes: pick which one to open. Kept as the id of its shape.
    var choosing by rememberSaveable(country.code) { mutableStateOf<String?>(null) }
    // Regular codes come before special ones that share the district.
    fun regionsAt(shape: String) = geo.codesOf(shape).mapNotNull { c -> country.regions.firstOrNull { it.code == c } }.sortedBy { it.bonus }
    val choices = choosing?.let { id -> regionsAt(id).filter { !it.bonus } }.orEmpty()
    if (choices.isNotEmpty()) androidx.compose.material3.AlertDialog(
        onDismissRequest = { choosing = null },
        title = { Text(stringResource(R.string.pick_code)) },
        text = {
            Column {
                choices.forEach { r ->
                    FindRow(r.code, r.title, found.contains(r.code), { sheet.open(country.code, r); choosing = null }, subtitle = r.abbreviation)
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ choosing = null }) { Text(stringResource(R.string.close)) } },
    )
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.share_progress)
    val stateProgress = stateFilter?.let { st -> vm.atlas.byState(country).firstOrNull { it.state == st }?.progress }
    val shown = stateProgress ?: p
    val mapHint = stringResource(R.string.map_tap_hint) + "\n\n" + stringResource(if (focus != null) R.string.map_hatched_state else R.string.map_partial) + "\n\n" + (country.outline ?: geo.attribution)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
            // The state that is shown (if one is chosen) and the count; the filter button is in the header above.
            Text(
                listOfNotNull(stateFilter, stringResource(R.string.progress_format, shown.found, shown.total)).joinToString(" · "),
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            )
            InfoButton(stringResource(R.string.map_view), mapHint)
            ToolButton(R.drawable.ic_share_variant_outline, shareTitle, {
                val goals = if (vm.gamification) reachedTitles(context, vm.goals(vm.stats())) else emptyList()
                ShareImage.shareProgress(context, ShareImage.renderProgress(country, geo, found, p, goals), "plate-quest-${country.code.lowercase()}", shareTitle)
            })
        }
        // The map takes the whole height that is left: the scene is fitted to that box, so it is always seen complete.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = Spacing.medium), contentAlignment = Alignment.TopCenter) {
            val aspect = (constraints.maxHeight.toDouble() / constraints.maxWidth).coerceIn(0.5, 1.6)
            val scene = remember(geo, found, online, focus, aspect) {
                io.github.alexschmitz222.platequest.core.MapScenes.atlas(geo, found, aspect = aspect, mercator = online, countedCodes = counted, focusCodes = focus)
            }
            val onTap = { shape: io.github.alexschmitz222.platequest.core.SceneShape ->
                // Several regular codes are offered; otherwise the first one opens.
                val all = regionsAt(shape.id)
                if (all.count { !it.bonus } > 1) choosing = shape.id
                else if (all.isNotEmpty()) sheet.open(country.code, all.first())
            }
            val description = stringResource(R.string.map_of, country.name)
            ZoomableMap(scene, if (online) scene.camera else null, description, Modifier.clip(MaterialTheme.shapes.large), viewKey = country.code to stateFilter, onTap = onTap) { zoom ->
                Column(Modifier.align(Alignment.TopEnd).padding(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    ZoomButtons(zoom)
                    if (vm.onlineMaps) ToolButton(R.drawable.ic_map, stringResource(R.string.basemap), { basemap = !basemap }, active = basemap)
                }
            }
        }
        Reveal(online) { MapAttribution(Modifier.padding(horizontal = Spacing.medium)) }
    }
    RegionSheet(vm, sheet)
}

@Composable
private fun RegionList(vm: AtlasViewModel, tools: ListTools, listState: androidx.compose.foundation.lazy.LazyListState, onOpenState: (String) -> Unit, modifier: Modifier = Modifier) {
    val country = vm.selected ?: return
    val sheet = rememberOpenFind(country.code)
    // A country without states (CZ, CH, IE) has its regular codes in one group without a state, next to
    // groups of bonus codes only (CH: special plates). That group is listed first, flat and without a tile.
    val (groups, loose) = remember(vm.atlas, country) {
        val all = vm.atlas.byState(country)
        val loose = all.singleOrNull { g -> g.state == null }?.takeIf { g ->
            all.none { o -> o !== g && o.entries.any { !it.region.bonus } }
        }
        Pair(listOfNotNull(loose) + all.filter { it !== loose }, loose)
    }
    val geo = vm.geo(country)
    // From 840 dp (Material 3 "expanded") the details open next to the list instead of in a sheet.
    val wide = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() } >= ExpandedWidth
    androidx.compose.foundation.layout.Row(modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxHeight()) {
    // A search or filter shows the matches of every state in one flat list; otherwise the states are tiles.
    val shown = groups.associateWith { g -> g.entries.filter(tools::matches) }
    val flat = tools.active
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
        if (flat && shown.values.all { it.isEmpty() }) item(key = "empty") {
            EmptyState(
                if (tools.query.isNotBlank()) R.drawable.ic_magnify_close else R.drawable.ic_format_list_bulleted,
                when {
                    tools.query.isNotBlank() -> stringResource(R.string.list_empty_search, tools.query)
                    tools.filter == Filter.FOUND -> stringResource(R.string.list_empty_found)
                    else -> stringResource(R.string.list_empty_missing)
                },
            )
        }
        groups.forEach { g ->
            val entries = shown.getValue(g)
            if (flat || g === loose) {
                items(entries, key = { "${g.state}-${it.region.code}" }) { e -> EntryRow(e, geo, country, Modifier.animateItem()) { sheet.open(country.code, e.region) } }
            } else item(key = "tile-${g.state}") {
                StateTile(g.state ?: stringResource(R.string.other), g.progress, g.entries.size, Modifier.animateItem().padding(horizontal = Spacing.medium)) { onOpenState(g.state.orEmpty()) }
            }
        }
    }
    }
    val open = sheet.find(vm.countries)?.second
    if (wide && open != null) androidx.compose.material3.Surface(Modifier.weight(1f).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            androidx.compose.material3.IconButton(sheet::close, Modifier.align(Alignment.End)) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.close)) }
            RegionDetail(vm, country, open, sheet)
        }
    }
    }
    if (!wide) RegionSheet(vm, sheet)
}

@Composable
private fun EntryRow(e: io.github.alexschmitz222.platequest.core.Entry, geo: GeoPack?, country: Country, modifier: Modifier = Modifier, onClick: () -> Unit) =
    FindRow(
        e.region.code, e.region.title, e.found, onClick, modifier.padding(horizontal = Spacing.medium),
        subtitle = e.region.abbreviation,
        supporting = e.region.origin?.let { { OriginLabel(e.region) } },
        thumb = geo?.let { { RegionThumb(it, e.region, country.codesOfStateOf(e.region)) } },
    )

/**
 * One state of the collection: a ring with its progress, the name and "7 of 64"; a tap opens the state page. The margin
 * to the screen edge comes from the caller, like a [FindRow]'s.
 * The numbers are text next to the ring, because inside it they would not fit with a large font.
 */
@Composable
internal fun StateTile(name: String, p: io.github.alexschmitz222.platequest.core.Progress, entries: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // A group of bonus codes only ("Bundesweit") counts its bonus finds instead.
    val found = if (p.total > 0) p.found else p.bonus
    val total = if (p.total > 0) p.total else entries
    androidx.compose.material3.Card(
        onClick, modifier.fillMaxWidth().padding(vertical = Spacing.tiny).semantics { role = Role.Button },
        shape = MaterialTheme.shapes.extraLarge,
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(Spacing.medium).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            val share = if (total == 0) 0f else found.toFloat() / total
            if (rememberMotion() && share > 0f && share < 1f) {
                androidx.compose.material3.CircularWavyProgressIndicator(
                    progress = { share }, modifier = Modifier.size(40.dp).clearAndSetSemantics {},
                    trackColor = MaterialTheme.colorScheme.outline, waveSpeed = 0.dp,
                )
            } else {
                androidx.compose.material3.CircularProgressIndicator(
                    progress = { share }, modifier = Modifier.size(40.dp).clearAndSetSemantics {},
                    trackColor = MaterialTheme.colorScheme.outline,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.progress_format, found, total), style = MaterialTheme.typography.bodyMedium)
            }
            SymbolIcon(R.drawable.ic_chevron_right, null)
        }
    }
}

/** The codes of one state on a page of its own, with the same search and filter as the collection. */
@Composable
fun StatePage(vm: AtlasViewModel, country: Country, stateKey: String, onBack: () -> Unit, snackbar: androidx.compose.material3.SnackbarHostState? = null) {
    val tools = rememberSaveable(country.code, stateKey, saver = ListTools.Saver) { ListTools() }
    val sheet = rememberOpenFind(country.code, stateKey)
    val group = remember(vm.atlas, country, stateKey) { vm.atlas.byState(country).firstOrNull { it.state.orEmpty() == stateKey } }
    val geo = vm.geo(country)
    val name = stateKey.ifEmpty { stringResource(R.string.other) }
    Page(name, onBack, snackbar) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.small), verticalAlignment = Alignment.CenterVertically) {
                val p = group?.progress
                Text(
                    if (p == null) "" else stringResource(R.string.progress_format, if (p.total > 0) p.found else p.bonus, if (p.total > 0) p.total else group.entries.size),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                )
                ListToolButtons(tools)
            }
            ListSearchField(tools)
            val entries = group?.entries.orEmpty().filter(tools::matches)
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                if (entries.isEmpty()) item(key = "empty") {
                    EmptyState(
                        if (tools.query.isNotBlank()) R.drawable.ic_magnify_close else R.drawable.ic_format_list_bulleted,
                        when {
                            tools.query.isNotBlank() -> stringResource(R.string.list_empty_search, tools.query)
                            tools.filter == Filter.FOUND -> stringResource(R.string.list_empty_found)
                            else -> stringResource(R.string.list_empty_missing)
                        },
                    )
                }
                items(entries, key = { it.region.code }) { e -> EntryRow(e, geo, country) { sheet.open(country.code, e.region) } }
            }
        }
    }
    RegionSheet(vm, sheet)
}

/**
 * Small map of a region's district shape alone for the list rows; nothing for codes without a shape.
 * [stateCodes] are the regular codes of the region's state (see [Country.codesOfStateOf]).
 * [country] puts the country's flag into the top left corner (for lists that mix countries).
 */
@Composable
internal fun RegionThumb(geo: GeoPack, region: Region, stateCodes: Set<String> = emptySet(), country: String? = null, size: Dp = 56.dp) {
    // A special plate without a district of its own shows its state (NRW 5), or the whole country when it is nationwide.
    val scene = remember(geo, region.code, stateCodes) {
        val scenes = io.github.alexschmitz222.platequest.core.MapScenes
        scenes.outline(geo, region.code, neighbours = true)
            ?: if (region.special && !region.retired) scenes.outline(geo, stateCodes) ?: scenes.outline(geo, null) else null
    } ?: return
    Box(Modifier.size(size).clip(MaterialTheme.shapes.extraSmall).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall)) {
        MapCanvas(scene, stringResource(R.string.map_of, region.name), borders = false)
        if (country != null) {
            Text(
                flag(country), Modifier.align(Alignment.TopStart).padding(Spacing.tiny)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), MaterialTheme.shapes.extraSmall).padding(horizontal = Spacing.tiny),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
