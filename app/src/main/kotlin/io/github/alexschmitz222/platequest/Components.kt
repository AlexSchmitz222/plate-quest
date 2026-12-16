// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.alexschmitz222.platequest

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.OutlinedTextField
import io.github.alexschmitz222.platequest.core.Sighting
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.GeoPack
import io.github.alexschmitz222.platequest.core.MapScenes
import io.github.alexschmitz222.platequest.core.Region

/** A Material Design Icon from `res/drawable`. */
@Composable
fun SymbolIcon(
    @DrawableRes id: Int,
    description: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) = Icon(painterResource(id), description, modifier.size(size), tint)

/** Regional indicator letters of a country code make its flag emoji: DE -> 🇩🇪. */
fun flag(code: String): String =
    code.uppercase().filter { it in 'A'..'Z' }.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

/** Calls [onPeek] with true while a long press is held and false on release; the release then does not count as a tap. */
fun Modifier.peekOnLongPress(onPeek: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
        if (awaitLongPressOrCancellation(down.id) != null) {
            onPeek(true)
            do {
                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            onPeek(false)
        }
    }
}

/** The label of a country chip: the name or the code as chosen, the other one while the chip is held. */
@Composable
fun CountryChipLabel(c: Country, names: Boolean, peek: Boolean) {
    Text(flag(c.code) + "  " + if (names != peek) c.name else c.code)
}

/** The countries as a row of chips; the selection is shared by all three main screens. */
@Composable
fun CountryRow(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    // The home country first, then by the shown text (the name or the code, as chosen); the selected chip is always scrolled into view.
    val collator = remember { java.text.Collator.getInstance() }
    val sorted = remember(vm.countries, vm.defaultCode, vm.countryNames) {
        vm.mainCountries.sortedWith(compareBy<Country>({ if (it.code == vm.defaultCode) 0 else 1 }).thenComparator { a, b ->
            collator.compare(if (vm.countryNames) a.name else a.code, if (vm.countryNames) b.name else b.code)
        })
    }
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val selectedIndex = sorted.indexOfFirst { it.code == vm.selected?.code }
    LaunchedEffect(selectedIndex, sorted) { if (selectedIndex >= 0) state.animateScrollToItem(selectedIndex) }
    LazyRow(modifier, state = state, horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
        items(sorted, key = { it.code }) { c ->
            var peek by remember { mutableStateOf(false) }
            FilterChip(
                selected = c.code == vm.selected?.code,
                onClick = { vm.select(c) },
                label = { CountryChipLabel(c, vm.countryNames, peek) },
                modifier = Modifier.peekOnLongPress { peek = it },
            )
        }
    }
}

/** The code in a rounded tile, the way it is stamped on a plate. */
@Composable
fun CodeBadge(code: String, found: Boolean, modifier: Modifier = Modifier, large: Boolean = false) {
    Surface(
        modifier.widthIn(min = if (large) 64.dp else 48.dp),
        shape = RoundedCornerShape(if (large) 16.dp else 12.dp),
        color = if (found) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (found) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            code,
            Modifier.padding(horizontal = 10.dp, vertical = if (large) 14.dp else 8.dp),
            style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

/**
 * The origin town with the code letters in the accent colour and a little heavier: Köthen. Colour
 * alone is not enough for everybody, so the weight is a second cue and a screen reader is told
 * which letters make the code.
 */
@Composable
fun OriginText(region: Region, modifier: Modifier = Modifier) {
    if (region.origin == null) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SymbolIcon(R.drawable.ic_city, stringResource(R.string.origin_label), size = 20.dp)
        OriginLabel(region, style = MaterialTheme.typography.titleMedium)
    }
}

/** Just the origin town with its code letters marked (see [OriginText]), for lists; nothing without an origin. */
@Composable
fun OriginLabel(region: Region, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium) {
    val town = region.origin ?: return
    val marked = region.originHighlight().toSet()
    val accent = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    val spoken = stringResource(R.string.origin_letters, town, marked.sorted().joinToString(" ") { town[it].uppercase() })
    Text(buildAnnotatedString {
        town.forEachIndexed { i, ch ->
            if (i in marked) withStyle(accent) { append(ch) } else append(ch)
        }
    }, modifier.semantics { contentDescription = spoken }, style = style)
}

/**
 * Map of a region (district polygon and origin marker) in a rounded frame, if the country has maps.
 * With [online] the district is drawn on a base map, and [place] (longitude, latitude) is marked.
 */
@Composable
fun RegionMap(region: Region, geo: GeoPack?, modifier: Modifier = Modifier, online: Boolean = false, place: Pair<Double, Double>? = null) {
    val scene = remember(geo, region.code, online, place) { geo?.let { MapScenes.forRegion(it, region.code, mercator = online, place = place) } } ?: return
    val description = stringResource(R.string.map_of, region.name)
    var big by remember { mutableStateOf(false) }
    if (big) {
        androidx.compose.ui.window.Dialog({ big = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxWidth().padding(8.dp), shape = MaterialTheme.shapes.extraLarge) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(region.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        androidx.compose.material3.IconButton({ big = false }) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.close)) }
                    }
                    ZoomableMap(scene, if (online) scene.camera else null, description, Modifier.clip(MaterialTheme.shapes.large)) { zoom -> ZoomButtons(zoom) }
                    if (online) MapAttribution()
                }
            }
        }
    }
    Column(modifier) {
        val camera = scene.camera
        val open = Modifier.clip(MaterialTheme.shapes.large).clickable(onClickLabel = stringResource(R.string.open_big_map)) { big = true }
        if (online && camera != null) SceneOnBasemap(scene, camera, description, open)
        else MapCanvas(scene, description, open)
        Text(
            geo!!.attribution,
            Modifier.padding(start = 8.dp, top = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (online) MapAttribution(Modifier.padding(start = 4.dp))
    }
}

/** Name, state and origin of a region, below the map. */
@Composable
fun RegionFacts(region: Region, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(region.name, style = MaterialTheme.typography.headlineSmall)
        region.stateLabel?.let {
            AssistChip(
                onClick = {},
                label = { Text(it) },
                leadingIcon = { SymbolIcon(R.drawable.ic_map_marker_outline, null, size = 18.dp) },
            )
        }
        OriginText(region)
    }
}

/** Details of one region with the action to mark or remove it. */
@Composable
fun RegionSheet(vm: AtlasViewModel, country: Country, region: Region, onClose: () -> Unit) =
    // Opens fully, so that the name of the region is always in view and not only the map.
    ModalBottomSheet(onDismissRequest = onClose, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) { RegionDetail(vm, country, region, onClose) }

/** The content of [RegionSheet]; wide windows show it as a pane next to the list instead of in a sheet. */
@Composable
fun RegionDetail(vm: AtlasViewModel, country: Country, region: Region, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val found = vm.atlas.isFound(country.code, region.code)
    run {
        Column(
            modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The place of a find is only drawn on the map when the user asks for it.
            var showPlace by remember(country.code, region.code) { mutableStateOf(false) }
            val place = vm.atlas.sighting(country.code, region.code)?.takeIf { showPlace && it.hasLocation }?.let { it.longitude!! to it.latitude!! }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CodeBadge(region.code, found, large = true)
                Text(region.name, style = MaterialTheme.typography.headlineSmall)
            }
            RegionMap(region, vm.geo(country), online = vm.onlineMaps, place = place)
            // Plain text, not a chip: nothing happens when it is tapped.
            region.stateLabel?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SymbolIcon(R.drawable.ic_map_marker_outline, null, size = 18.dp)
                    Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OriginText(region)
            val sources = country.sourcesOf(region)
            if (sources.isNotEmpty()) {
                Text(
                    stringResource(R.string.region_sources, sources.joinToString(" · ") { it.shortName }),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (found) {
                vm.atlas.sighting(country.code, region.code)?.let { SightingDetails(it, vm.rememberLocation, region.code, showPlace, vm.onlineMaps, { showPlace = it },
                    onNote = { note -> vm.setNote(country, region, note) },
                    onSaveHere = { vm.saveLocationHere(country, region) },
                    onClearPlace = { vm.clearLocation(country, region) }) }
                val context = LocalContext.current
                val title = stringResource(R.string.share_find)
                FilledTonalButton({ shareFind(context, vm, country, region, title) }, Modifier.fillMaxWidth()) {
                    SymbolIcon(R.drawable.ic_share_variant_outline, null, size = 18.dp)
                    Text(title, Modifier.padding(start = 8.dp))
                }
                TextButton({ vm.toggle(region, country); onClose() }, Modifier.fillMaxWidth()) {
                    SymbolIcon(R.drawable.ic_delete_outline, null, size = 18.dp)
                    Text(stringResource(R.string.remove_seen), Modifier.padding(start = 8.dp))
                }
            } else {
                Button({ vm.toggle(region, country) }, Modifier.fillMaxWidth()) {
                    SymbolIcon(R.drawable.ic_check, null, size = 18.dp)
                    Text(stringResource(R.string.mark_seen), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Count, first and last date and the user's note of one find. */
@Composable
private fun SightingDetails(
    sighting: Sighting, canLocate: Boolean, label: String,
    showPlace: Boolean, canShowPlace: Boolean, onShowPlace: (Boolean) -> Unit,
    onNote: (String) -> Unit, onSaveHere: () -> Boolean, onClearPlace: () -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The chips explain themselves when tapped.
        var hint by remember(sighting.countryCode, sighting.regionCode) { mutableStateOf<Int?>(null) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ hint = R.string.hint_seen_times }, label = { Text(pluralStringResource(R.plurals.seen_times, sighting.count, sighting.count)) },
                leadingIcon = { SymbolIcon(R.drawable.ic_check_circle, null, size = 18.dp) })
            AssistChip({ hint = R.string.hint_first_seen }, label = { Text(formatDate(sighting.firstSeenMillis)) },
                leadingIcon = { SymbolIcon(R.drawable.ic_calendar_outline, null, size = 18.dp) })
        }
        hint?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (sighting.count > 1 && formatDate(sighting.lastSeenMillis) != formatDate(sighting.firstSeenMillis)) {
            Text(stringResource(R.string.last_seen, formatDate(sighting.lastSeenMillis)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (sighting.hasLocation) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // With online maps the chip shows or hides the place on the map; without, it opens a map app.
                val open = {
                    val uri = android.net.Uri.parse("geo:${sighting.latitude},${sighting.longitude}?q=${sighting.latitude},${sighting.longitude}(${android.net.Uri.encode(label)})")
                    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
                    Unit
                }
                val coordinates = "%.2f, %.2f".format(sighting.latitude, sighting.longitude)
                if (canShowPlace) {
                    FilterChip(
                        showPlace, { onShowPlace(!showPlace) }, label = { Text(coordinates) },
                        leadingIcon = { SymbolIcon(R.drawable.ic_map_marker_outline, null, size = 18.dp) },
                    )
                    IconButton(open) { SymbolIcon(R.drawable.ic_open_in_new, stringResource(R.string.open_in_map_app)) }
                } else {
                    AssistChip(
                        onClick = open, label = { Text(coordinates) },
                        leadingIcon = { SymbolIcon(R.drawable.ic_map_marker_outline, null, size = 18.dp) },
                    )
                }
                IconButton(onClearPlace) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.remove_place)) }
            }
        } else if (canLocate) {
            val none = stringResource(R.string.place_unknown)
            TextButton({
                if (!onSaveHere()) android.widget.Toast.makeText(context, none, android.widget.Toast.LENGTH_SHORT).show()
            }) {
                SymbolIcon(R.drawable.ic_map_marker_outline, null, size = 18.dp)
                Text(stringResource(R.string.save_place), Modifier.padding(start = 8.dp))
            }
        }
        var text by remember(sighting.countryCode, sighting.regionCode) { mutableStateOf(sighting.note) }
        OutlinedTextField(
            text, { text = it; onNote(it) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.note)) },
            leadingIcon = { SymbolIcon(R.drawable.ic_file_document_outline, null) },
            shape = MaterialTheme.shapes.large,
        )
    }
}

private fun shareFind(context: android.content.Context, vm: AtlasViewModel, country: Country, region: Region, title: String) {
    val first = vm.atlas.sighting(country.code, region.code)?.firstSeenMillis
    val date = first?.let { io.github.alexschmitz222.platequest.core.Dates.date(it, context.resources.configuration.locales[0]) }
    ShareImage.share(context, country, region, vm.geo(country), date, title)
}


/** Tells what the confetti was for; it opens a moment after the confetti started so that the confetti is seen first. */
/**
 * One code or find in a list, the same on every page: the code on the left, the name in one line (the full text is
 * in the detail sheet), and on the right a check where the list mixes found and missing entries, then a small map.
 */
@Composable
fun FindRow(
    code: String,
    title: String,
    found: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    overline: String? = null,
    supporting: (@Composable () -> Unit)? = null,
    showCheck: Boolean = false,
    thumb: (@Composable () -> Unit)? = null,
) {
    val check = showCheck && found
    androidx.compose.material3.ListItem(
        overlineContent = overline?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = supporting,
        leadingContent = { CodeBadge(code, found) },
        trailingContent = if (check || thumb != null) {
            {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (check) SymbolIcon(R.drawable.ic_check_circle, stringResource(R.string.filter_found), tint = MaterialTheme.colorScheme.primary)
                    thumb?.invoke()
                }
            }
        } else null,
        colors = rowColors(),
        modifier = modifier.heightIn(min = 72.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    )
}

/** The flag of a whole country in the place where a region row shows its small map. */
@Composable
fun FlagThumb(code: String) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(56.dp).clip(MaterialTheme.shapes.extraSmall)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall),
        contentAlignment = Alignment.Center,
    ) { Text(flag(code), style = MaterialTheme.typography.headlineMedium) }
}

/** What an empty list or search shows instead of a blank space. */
@Composable
fun EmptyState(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SymbolIcon(icon, null, size = 48.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** A date as the app writes it everywhere, in the app's language. */
@Composable
fun formatDate(millis: Long): String =
    io.github.alexschmitz222.platequest.core.Dates.date(millis, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])

/** List rows take the colour of what they lie on, so the same row looks right on a page and in a card. */
@Composable
fun rowColors() = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent)

/**
 * The one card of the app: flat, in the low container colour, with the large shape. A card that opens something
 * takes [onClick]; the ripple is clipped to the card's corners.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    androidx.compose.material3.Card(
        if (onClick == null) modifier else modifier.clip(shape).clickable(onClickLabel = onClickLabel, onClick = onClick),
        shape = shape,
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

@Composable
fun ReachedDialog(vm: AtlasViewModel) {
    val reached = vm.reached
    if (reached.isEmpty()) return
    var ready by androidx.compose.runtime.remember(reached) { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(reached) { kotlinx.coroutines.delay(1800); ready = true }
    if (!ready) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { vm.dismissReached() },
        title = { androidx.compose.material3.Text(resources.getQuantityString(R.plurals.reached_title, reached.size)) },
        text = {
            androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                reached.forEach { r ->
                    val title = when (r) {
                        is Reached.Achievement -> achievementTitle(context, r.kind, r.target)
                        is Reached.Goal -> goalTitle(context, r.kind, vm.shownState(r.countryCode, r.state), r.countryCode)
                        is Reached.Badge -> resources.getString(r.badge.nameRes())
                        is Reached.Rank -> resources.getString(R.string.rank_reached, resources.getString(rankRes(r.rank)))
                    }
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                    ) {
                        SymbolIcon(R.drawable.ic_check_circle, null, tint = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                        androidx.compose.material3.Text(title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton({ vm.dismissReached() }) { androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.reached_ok)) }
        },
    )
}

/** A newer release exists (found by the optional update check): a card with a link to the release page. */
@Composable
fun UpdateBanner(vm: AtlasViewModel, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    val shownVersion = vm.availableUpdate
    // Keep the last version while the card folds away.
    var version by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(shownVersion ?: "") }
    if (shownVersion != null) version = shownVersion
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    Reveal(shownVersion != null, modifier) { androidx.compose.material3.Card(
        Modifier.fillMaxWidth(),
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Text(
                androidx.compose.ui.res.stringResource(R.string.update_available, version.removePrefix("v")),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            )
            androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.FilledTonalButton({ uriHandler.openUri(UpdateCheck.RELEASES_PAGE) }, Modifier.heightIn(min = 48.dp)) {
                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.update_open))
                }
                androidx.compose.material3.TextButton({ vm.dismissUpdate() }, Modifier.heightIn(min = 48.dp)) {
                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.update_dismiss))
                }
            }
        }
    } }
}

