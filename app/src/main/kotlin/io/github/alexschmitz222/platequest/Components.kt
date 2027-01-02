// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.alexschmitz222.platequest

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.net.toUri
import androidx.compose.ui.layout.onSizeChanged
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.runtime.Stable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
    // Silent for a screen reader: the label may be only the code ("DE"), so the chip is given the name.
    val silent = Modifier.clearAndSetSemantics {}
    Text(flag(c.code) + "  " + if (names != peek) c.name else c.code, silent)
}

/** One country of the row, with its name or its code ([names]). */
@Composable
internal fun CountryChip(country: Country, names: Boolean, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var peek by remember { mutableStateOf(false) }
    FilterChip(
        selected, onClick, { CountryChipLabel(country, names, peek) },
        modifier.peekOnLongPress { peek = it }.semantics { contentDescription = country.name; role = Role.RadioButton },
    )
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
    LazyRow(modifier, state = state, horizontalArrangement = Arrangement.spacedBy(Spacing.small), contentPadding = PaddingValues(horizontal = Spacing.medium)) {
        items(sorted, key = { it.code }) { c ->
            CountryChip(c, vm.countryNames, c.code == vm.selected?.code, { vm.select(c) })
        }
    }
}

/**
 * The code in a rounded tile, the way it is stamped on a plate, centred. A found code is also marked by a border and a
 * check, not by colour alone; a screen reader hears "found" or "not found yet".
 */
@Composable
fun CodeBadge(code: String, found: Boolean, modifier: Modifier = Modifier, large: Boolean = false) {
    val shape = RoundedCornerShape(if (large) 16.dp else 12.dp)
    val state = stringResource(if (found) R.string.state_found else R.string.state_missing)
    // The room for the check mark is part of the box, so no parent that clips (a scrolling sheet) cuts it off.
    Box(modifier.padding(top = Spacing.tiny, end = Spacing.tiny).semantics { stateDescription = state }) {
        Surface(
            Modifier.widthIn(min = if (large) 64.dp else 48.dp),
            shape = shape,
            color = if (found) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = if (found) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            border = if (found) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        ) {
            Box(Modifier.padding(horizontal = BadgeInset.horizontal, vertical = if (large) BadgeInset.verticalLarge else BadgeInset.vertical), contentAlignment = Alignment.Center) {
                Text(
                    code,
                    style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
        if (found) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(16.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) { SymbolIcon(R.drawable.ic_check, null, size = 12.dp, tint = MaterialTheme.colorScheme.onPrimary) }
        }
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
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        SymbolIcon(R.drawable.ic_city, stringResource(R.string.origin_label), size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        OriginLabel(region, style = MaterialTheme.typography.bodyLarge, highlight = true)
    }
}

/**
 * Just the origin town, for lists; nothing without an origin. Only the detail ([highlight]) marks the code letters in
 * colour: in a list they would compete with the badge and the name.
 */
@Composable
fun OriginLabel(region: Region, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium, highlight: Boolean = false) {
    val town = region.origin ?: return
    if (!highlight) { Text(town, modifier, style = style); return }
    val marked = region.originHighlight().toSet()
    val accent = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    val spoken = stringResource(R.string.origin_letters, town, marked.sorted().joinToString(" ") { town[it].uppercase() })
    Text(buildAnnotatedString {
        town.forEachIndexed { i, ch ->
            if (i in marked) withStyle(accent) { append(ch) } else append(ch)
        }
    }, modifier.semantics { contentDescription = spoken }, style = style)
}

/** How much of the window's height the map in the details may take, so that the page can still be scrolled next to it. */
private const val DETAIL_MAP_HEIGHT = 0.6

/**
 * The map of one region in its details: zoomed with two fingers or the buttons, moved with one finger once zoomed in.
 * [place] is the saved place of the find, drawn instead of the region's own point.
 */
@Composable
fun RegionMap(region: Region, geo: GeoPack?, modifier: Modifier = Modifier, online: Boolean = false, place: Pair<Double, Double>? = null) {
    if (geo == null || geo.districtsOf(region.code).isEmpty()) return
    val windowHeight = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    Column(modifier) {
        BoxWithConstraints {
            val aspect = minOf(3.0 / 4.0, windowHeight * DETAIL_MAP_HEIGHT / constraints.maxWidth)
            val scene = remember(geo, region.code, online, place, aspect) { MapScenes.forRegion(geo, region.code, aspect = aspect, mercator = online, place = place) } ?: return@BoxWithConstraints
            ZoomableMap(
                scene, if (online) scene.camera else null, stringResource(R.string.map_of, region.name),
                Modifier.clip(MaterialTheme.shapes.large), viewKey = region.code,
            ) { zoom -> ZoomButtons(zoom, Modifier.align(Alignment.TopEnd).padding(Spacing.small)) }
        }
        if (online) MapAttribution(Modifier.padding(top = Spacing.tiny))
    }
}

/**
 * The find whose details are open, if any, and what is unfolded in them. It is held by the page and not by the details:
 * turning the phone may show them in a pane instead of a sheet, and what is remembered inside would be gone.
 */
@Stable
class OpenFind(country: String = "", code: String = "", showPlace: Boolean = false, editingNote: Boolean = false) {
    private var country by mutableStateOf(country)
    private var code by mutableStateOf(code)
    /** The place of a find is only drawn on the map when the user asks for it. */
    var showPlace by mutableStateOf(showPlace)
    var editingNote by mutableStateOf(editingNote)

    fun open(country: String, region: Region) { close(); this.country = country; code = region.code }
    fun close() { country = ""; code = ""; showPlace = false; editingNote = false }

    /** The open find with its country, or null if none is open or [countries] do not have it. */
    fun find(countries: List<Country>): Pair<Country, Region>? {
        val c = countries.firstOrNull { it.code == country } ?: return null
        return c.regions.firstOrNull { it.code == code }?.let { c to it }
    }

    companion object {
        val Saver = androidx.compose.runtime.saveable.listSaver<OpenFind, Any>(
            { listOf(it.country, it.code, it.showPlace, it.editingNote) },
            { OpenFind(it[0] as String, it[1] as String, it[2] as Boolean, it[3] as Boolean) },
        )
    }
}

/** An [OpenFind] that survives turning the phone; other [inputs] (another country) close it. */
@Composable
fun rememberOpenFind(vararg inputs: Any?): OpenFind = rememberSaveable(*inputs, saver = OpenFind.Saver) { OpenFind() }

/** The details of the open find as a sheet, with the action to mark or remove it; nothing while none is open. */
@Composable
fun RegionSheet(vm: AtlasViewModel, open: OpenFind) {
    val (country, region) = open.find(vm.countries) ?: return
    // Opens fully, so that the name of the region is always in view and not only the map.
    ModalBottomSheet(onDismissRequest = open::close, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) { RegionDetail(vm, country, region, open) }
}

/** Opens the licences page from inside a sheet; provided by the app. */
val LocalOpenSources = androidx.compose.runtime.compositionLocalOf<(Country, Region) -> Unit> { { _, _ -> } }

/**
 * The content of [RegionSheet]; wide windows show it as a pane next to the list instead of in a sheet.
 * Order: name, map, facts (one dense list), note, buttons, and at the bottom the sources and licences.
 */
@Composable
fun RegionDetail(vm: AtlasViewModel, country: Country, region: Region, open: OpenFind, modifier: Modifier = Modifier) {
    val found = vm.atlas.isFound(country.code, region.code)
    val sighting = vm.atlas.sighting(country.code, region.code)
    val context = LocalContext.current
    val openSources = LocalOpenSources.current
    val geo = vm.geo(country)
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.medium).padding(bottom = Spacing.large),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        val place = sighting?.takeIf { open.showPlace && it.hasLocation }?.let { it.longitude!! to it.latitude!! }
        // The badge above the name: a long name gets the whole width and is never cut.
        // Share is always the last tool button at the top right of what it shares.
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                CodeBadge(region.code, found, large = true)
                Text(
                    region.title,
                    style = if (region.title.length <= 30) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (sighting != null) {
                val title = stringResource(R.string.share_find)
                ToolButton(R.drawable.ic_share_variant_outline, title, { shareFind(context, vm, country, region, title) }, Modifier.padding(start = Spacing.small))
            }
        }
        RegionMap(region, geo, online = vm.onlineMaps, place = place)
        Column {
            region.stateLabel?.let { InfoRow(R.drawable.ic_map_marker_outline, it) }
            OriginText(region)
            if (sighting != null) SightingFacts(sighting, region.code, open.showPlace, vm.onlineMaps, { open.showPlace = it }, { vm.clearLocation(country, region) })
        }
        if (sighting != null && (open.editingNote || sighting.note.isNotBlank())) NoteRow(sighting.note, open.editingNote, { open.editingNote = it }) { vm.setNote(country, region, it) }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            if (sighting != null) {
                if (sighting.note.isBlank() && !open.editingNote) {
                    PillButton(stringResource(R.string.note_add), { open.editingNote = true }, icon = R.drawable.ic_pencil_outline)
                }
                if (!sighting.hasLocation && vm.rememberLocation) {
                    val none = stringResource(R.string.place_unknown)
                    PillButton(stringResource(R.string.save_place), {
                        if (!vm.saveLocationHere(country, region)) android.widget.Toast.makeText(context, none, android.widget.Toast.LENGTH_SHORT).show()
                    }, icon = R.drawable.ic_map_marker_outline)
                }
                PillButton(stringResource(R.string.remove_seen), { vm.toggle(region, country); open.close() }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
            } else {
                PillButton(stringResource(R.string.mark_seen), { vm.toggle(region, country) }, kind = PillKind.Primary, icon = R.drawable.ic_check)
            }
        }
        InfoRow(
            R.drawable.ic_scale_balance, stringResource(R.string.sources_title), onClick = { open.close(); openSources(country, region) },
            trailing = { SymbolIcon(R.drawable.ic_chevron_right, null) },
        )
    }
}

/** How often and when a find was seen, and where: one line each. */
@Composable
private fun SightingFacts(
    sighting: Sighting, label: String, showPlace: Boolean, canShowPlace: Boolean,
    onShowPlace: (Boolean) -> Unit, onClearPlace: () -> Unit,
) {
    val context = LocalContext.current
    val first = sighting.firstSeen?.let { formatDate(it) }
    val last = sighting.lastSeen?.let { formatDate(it) }
    InfoRow(
        R.drawable.ic_check_circle, pluralStringResource(R.plurals.seen_times, sighting.count, sighting.count),
        trailing = { InfoButton(stringResource(R.string.seen_info_title), stringResource(R.string.hint_seen_times) + "\n\n" + stringResource(R.string.hint_first_seen)) },
    )
    InfoRow(
        R.drawable.ic_calendar_outline,
        when {
            first == null && last == null -> stringResource(R.string.reached_undated)
            first == null -> stringResource(R.string.seen_last, last!!)
            sighting.count > 1 && last != null && last != first -> stringResource(R.string.seen_first_last, first, last)
            else -> stringResource(R.string.seen_first, first)
        },
    )
    if (sighting.hasLocation) {
        // With online maps a tap shows or hides the place on the map; without, it opens a map app.
        val open = {
            val uri = "geo:${sighting.latitude},${sighting.longitude}?q=${sighting.latitude},${sighting.longitude}(${android.net.Uri.encode(label)})".toUri()
            runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) }
            Unit
        }
        InfoRow(
            R.drawable.ic_map_marker_outline, "%.2f, %.2f".format(sighting.latitude, sighting.longitude),
            Modifier.semantics { selected = showPlace },
            onClick = if (canShowPlace) { { onShowPlace(!showPlace) } } else open,
            trailing = {
                if (canShowPlace) IconButton(open) { SymbolIcon(R.drawable.ic_open_in_new, stringResource(R.string.open_in_map_app)) }
                IconButton(onClearPlace) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.remove_place)) }
            },
        )
    }
}

/** How long typing has to rest before a note is saved. */
private const val NOTE_PAUSE_MS = 600L

/**
 * The note: its text as a row (tap to change) or, while it is edited, the field; it closes when it loses the focus.
 * Saving writes the whole collection, so it waits for a pause in typing, and is made up for when the field closes or
 * the app leaves the screen.
 */
@Composable
private fun NoteRow(note: String, editing: Boolean, onEditing: (Boolean) -> Unit, onNote: (String) -> Boolean) {
    if (!editing) {
        InfoRow(R.drawable.ic_file_document_outline, note, onClick = { onEditing(true) })
        return
    }
    // The cursor starts at the end, so that typing goes on where the note stops.
    var field by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(note, androidx.compose.ui.text.TextRange(note.length))) }
    val text = field.text
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // Turning the phone takes the focus too, when the old screen goes away; only a loss while the app is in use closes the field.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var saved by remember { mutableStateOf(note) }
    // Keeps the first [onNote], the one of the find this field was opened for: another find may already be shown when it closes.
    // False if it could not be stored: the field then stays open, so that the text is not lost.
    val save = remember { { val now = field.text; (now == saved || onNote(now)).also { if (it) saved = now } } }
    val close = { if (save()) onEditing(false) }
    androidx.compose.runtime.LaunchedEffect(text) { kotlinx.coroutines.delay(NOTE_PAUSE_MS); save() }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) { save() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { save() } }
    OutlinedTextField(
        field, { field = it },
        Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { if (focused && !it.isFocused && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) close(); focused = it.isFocused },
        label = { Text(stringResource(R.string.note)) },
        leadingIcon = { SymbolIcon(R.drawable.ic_file_document_outline, null) },
        shape = MaterialTheme.shapes.large,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { close() }),
    )
}

private fun shareFind(context: android.content.Context, vm: AtlasViewModel, country: Country, region: Region, title: String) {
    val first = vm.atlas.sighting(country.code, region.code)?.firstSeen
    val date = first?.let { io.github.alexschmitz222.platequest.core.Dates.date(it, context.resources.configuration.locales[0]) }
    ShareImage.share(context, country, region, vm.geo(country), date, title)
}


/** Tells what the confetti was for; it opens a moment after the confetti started so that the confetti is seen first. */
/** Above this font scale list rows leave out the small map. */
internal const val MAX_THUMB_FONT_SCALE = 1.15f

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
    subtitle: String? = null,
    titleLines: Int = 3,
    thumb: (@Composable () -> Unit)? = null,
) {
    // With a large system font the name needs the width more than the small map does; the detail shows the map.
    val thumb = thumb.takeIf { LocalDensity.current.fontScale <= MAX_THUMB_FONT_SCALE }
    // A row that opens something is a filled, rounded surface with a gap to the next one, so it reads as a button.
    var rowWidth by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val rowModifier = if (onClick != null) {
        modifier.onSizeChanged { rowWidth = it.width }.padding(vertical = Spacing.tiny).heightIn(min = 72.dp).clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick)
    } else modifier.onSizeChanged { rowWidth = it.width }.heightIn(min = 72.dp)
    val colors = if (onClick != null) androidx.compose.material3.ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer) else rowColors()
    // A long name next to the badge and the small map is squeezed into a narrow column. Only when it would be split
    // mid-word there or need more than [titleLines] lines do the badge and the map share a line and the name get the
    // whole width below them; "Mühldorf am Inn / Rosenheim" stays next to the badge in two lines.
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyLarge
    val stack = thumb != null && rowWidth > 0 && with(LocalDensity.current) {
        val column = rowWidth - (Spacing.medium * 4 + BadgeRoom + ThumbSize).roundToPx()
        column <= 0 || measurer.measure(title, style, constraints = androidx.compose.ui.unit.Constraints(maxWidth = column)).let { r ->
            r.lineCount > titleLines || (0 until r.lineCount - 1).any { i ->
                val end = r.getLineEnd(i)
                end in 1 until title.length && title[end - 1].isLetter() && title[end].isLetter()
            }
        }
    }
    if (stack) {
        androidx.compose.material3.ListItem(
            headlineContent = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CodeBadge(code, found)
                        overline?.let { Text(it, Modifier.padding(start = Spacing.medium).weight(1f), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            ?: Spacer(Modifier.weight(1f))
                        thumb()
                    }
                    Text(title, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
                }
            },
            supportingContent = supporting ?: subtitle?.let { { Text(it) } },
            colors = colors,
            modifier = rowModifier,
        )
        return
    }
    androidx.compose.material3.ListItem(
        overlineContent = overline?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        headlineContent = { Text(title, maxLines = titleLines, overflow = TextOverflow.Ellipsis) },
        supportingContent = supporting ?: subtitle?.let { { Text(it) } },
        leadingContent = { CodeBadge(code, found) },
        trailingContent = thumb,
        colors = colors,
        modifier = rowModifier,
    )
}

/** The flag of a whole country in the place where a region row shows its small map. */
@Composable
fun FlagThumb(code: String) {
    androidx.compose.foundation.layout.Box(
        Modifier.clearAndSetSemantics {}.size(56.dp).clip(MaterialTheme.shapes.extraSmall)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall),
        contentAlignment = Alignment.Center,
    ) { Text(flag(code), style = MaterialTheme.typography.headlineMedium) }
}

/** What an empty list or search shows instead of a blank space. */
@Composable
fun EmptyState(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(Spacing.large), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        SymbolIcon(icon, null, size = 48.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** A date as the app writes it everywhere, in the app's language. */
@Composable
fun formatDate(millis: Long): String =
    io.github.alexschmitz222.platequest.core.Dates.date(millis, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])

/** A count as the app writes it everywhere, grouped in the app's language. */
@Composable
fun formatCount(value: Int): String =
    io.github.alexschmitz222.platequest.core.Numbers.count(value, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])

/**
 * A drawing with letters in it (a sample plate, the digit in a disc, the number in a ring) has a fixed size: its letters
 * do not grow with the system's font size, or they would be cut off. What it says is also there as text that does grow.
 */
@Composable
fun FixedTextSize(content: @Composable () -> Unit) {
    val density = LocalDensity.current.density
    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(density, fontScale = 1f), content = content)
}

/** List rows take the colour of what they lie on, so the same row looks right on a page and in a card. */
@Composable
fun rowColors() = androidx.compose.material3.ListItemDefaults.colors(containerColor = Color.Transparent)

/**
 * The one look of a tappable list row (settings, links, switches): a filled, rounded surface
 * so that a row is recognised as a button and rows of a list read the same on every page. [modifier] carries the
 * clickable or toggleable of the row, and [content] has to put it on its outermost element. Around a ListItem, which keeps
 * its texts to itself, TalkBack would find a button without a name and beside it the texts.
 * The page supplies the side margin and the gap between rows ([Spacing.small]).
 */
@Composable
fun FilledRow(modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer),
    ) { content(modifier) }
}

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
        if (onClick == null) modifier else modifier.clip(shape).clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick),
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
            androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.small)) {
                reached.forEach { r ->
                    val title = when (r) {
                        is Reached.Achievement -> achievementTitle(context, r.kind, r.target)
                        is Reached.Goal -> goalTitle(context, r.kind, vm.shownState(r.countryCode, r.state), r.countryCode)
                        is Reached.Badge -> resources.getString(r.badge.nameRes())
                        is Reached.Rank -> resources.getString(R.string.rank_reached, resources.getString(rankRes(r.rank)))
                    }
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.medium),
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
fun UpdateBanner(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    val shownVersion = vm.availableUpdate
    // Keep the last version while the card folds away.
    var version by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(shownVersion ?: "") }
    if (shownVersion != null) version = shownVersion
    val context = androidx.compose.ui.platform.LocalContext.current
    Reveal(shownVersion != null, modifier) { androidx.compose.material3.Card(
        Modifier.fillMaxWidth(),
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(Spacing.medium), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.small)) {
            androidx.compose.material3.Text(
                androidx.compose.ui.res.stringResource(R.string.update_available, version.removePrefix("v")),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            )
            androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.small)) {
                androidx.compose.material3.FilledTonalButton({ context.openLink(UpdateCheck.RELEASES_PAGE) }, Modifier.heightIn(min = 48.dp)) {
                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.update_open))
                }
                androidx.compose.material3.TextButton({ vm.dismissUpdate() }, Modifier.heightIn(min = 48.dp)) {
                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.update_dismiss))
                }
            }
        }
    } }
}

/**
 * Tells that the storage refused the finds, and that the stored ones are still there. A dialog and no snackbar: a note is
 * written and a find marked in a sheet, which would cover it.
 */
@Composable
fun StorageDialog(vm: AtlasViewModel) {
    val trouble = vm.storageTrouble ?: return
    val (title, text) = when (trouble) {
        AtlasViewModel.StorageTrouble.FULL -> R.string.not_saved_title_full to R.string.not_saved_full
        AtlasViewModel.StorageTrouble.NOT_SAVED -> R.string.not_saved_title to R.string.not_saved
        AtlasViewModel.StorageTrouble.NOT_READ -> R.string.not_read_title to R.string.not_read
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = vm::dismissStorageTrouble,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = { androidx.compose.material3.TextButton(vm::dismissStorageTrouble) { Text(stringResource(R.string.close)) } },
    )
}

/** Tells once that the file with the finds was damaged and what the app did about it. */
@Composable
fun RecoveryDialog(vm: AtlasViewModel) {
    val recovery = vm.recovery ?: return
    val text = when (recovery) {
        io.github.alexschmitz222.platequest.core.AtlasFile.Recovery.BACKUP -> R.string.recovery_backup
        io.github.alexschmitz222.platequest.core.AtlasFile.Recovery.EMPTY -> R.string.recovery_empty
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = vm::dismissRecovery,
        title = { Text(stringResource(R.string.recovery_title)) },
        text = { Text(stringResource(text)) },
        confirmButton = { androidx.compose.material3.TextButton(vm::dismissRecovery) { Text(stringResource(R.string.close)) } },
    )
}
