// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.animation.togetherWith
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.byState

/** "Erfassen": type or say a plate, see where it comes from. */
@Composable
fun CaptureScreen(vm: AtlasViewModel, onGuide: () -> Unit, onDays: () -> Unit, modifier: Modifier = Modifier, onTyping: (Boolean) -> Unit = {}, onGallery: () -> Unit = {}) {
    var text by rememberSaveable { mutableStateOf("") }
    // While the field has the focus the page is only the field and its suggestions; the bars (App.kt) leave as well.
    var typing by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    androidx.compose.runtime.DisposableEffect(typing) { onTyping(typing); onDispose { onTyping(false) } }
    androidx.activity.compose.BackHandler(typing) { focusManager.clearFocus() }
    val sheet = rememberOpenFind()
    val country = vm.selected
    // The snackbar of a new find offers its detail.
    LaunchedEffect(vm.detailRequest) {
        vm.detailRequest?.let { sheet.open(it.countryCode, it.region); vm.clearDetailRequest() }
    }
    Column(modifier.softSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        if (!typing) {
            UpdateBanner(vm, Modifier.padding(horizontal = Spacing.medium))
            CountryRow(vm)
        }
        Column(Modifier.padding(horizontal = Spacing.medium).softSize(), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            if (country == null) { Text(stringResource(R.string.no_packs)); return@Column }
            // A hidden code opens the design gallery, also in the release build.
            // What could not be stored stays in the field, to be entered again.
            fun clearIfStored() { if (vm.storageTrouble == null) text = "" }
            val submit = { if (isGalleryCode(text)) onGallery() else vm.enter(text); clearIfStored() }
            val context = LocalContext.current
            val speakPrompt = stringResource(R.string.speak_prompt)
            val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrEmpty()) vm.enterSpoken(spoken)
            }
            val speechIntent = remember { speechIntent() }
            val canSpeak = remember { context.canSpeak() }
            LaunchedEffect(vm.voiceRequested) {
                if (vm.voiceRequested) {
                    vm.voiceHandled()
                    if (canSpeak) {
                        speechIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, speakPrompt)
                        speech.launchSafely(context, speechIntent)
                    }
                }
            }
            LaunchedEffect(vm.sharedText) { vm.sharedText?.let { text = it; vm.sharedTextHandled() } }
            PlateField(
                text, { text = it; if (it.isNotEmpty()) vm.dismissOutcome() }, { submit() },
                onSpeak = if (canSpeak) { {
                    speechIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, speakPrompt)
                    speech.launchSafely(context, speechIntent)
                } } else null,
                typing = typing, onTyping = { typing = it }, onLeave = { focusManager.clearFocus() },
            )
            // What may appear under the field (preview, joke, result) has its gap inside, so hidden parts leave none.
            Column(Modifier.fillMaxWidth()) {
            Reveal(text.isNotBlank() && vm.outcome == null) { Box(Modifier.padding(top = Spacing.small)) { LivePreview(vm, text, { vm.chooseHit(it); clearIfStored() }) { vm.chooseFormatCountry(it); clearIfStored() } } }
        QuipCard(vm, text)
            // A find is announced in a snackbar (App.kt), new or repeated, and the keyboard stays for the next one.
            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
            val resources = androidx.compose.ui.platform.LocalResources.current
            LaunchedEffect(vm.outcome) {
                val added = vm.outcome as? Outcome.Added ?: return@LaunchedEffect
                val where = vm.selected
                if (where != null) {
                    val text = if (added.isNew) foundMessage(resources, vm, where, added.region)
                    else resources.getString(R.string.found_again, "${added.region.code} ${added.region.title}")
                    if (added.isNew && vm.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                    vm.announceFound(AtlasViewModel.FoundNotice(text, where.code, added.region))
                }
                vm.dismissOutcome()
            }
            androidx.compose.animation.AnimatedContent(
                vm.outcome,
                transitionSpec = {
                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(Motion.FADE_IN, delayMillis = Motion.DELAY)) togetherWith
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(Motion.FADE_OUT))) using
                        androidx.compose.animation.SizeTransform(clip = false)
                },
                label = "outcome",
            ) { o -> Box(if (o == null) Modifier else Modifier.padding(top = Spacing.small)) { when (o) {
                is Outcome.Added -> {}
                is Outcome.Missing -> AppCard(Modifier.fillMaxWidth()) {
                    EmptyState(R.drawable.ic_magnify_close, stringResource(R.string.not_found, o.input))
                }
                is Outcome.Choose -> Column {
                    Text(stringResource(if (o.options.size == 1) R.string.pick_this else R.string.pick_one), Modifier.padding(bottom = Spacing.small).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    o.options.forEach { r ->
                        FindRow(
                            r.code, r.title, country != null && vm.atlas.isFound(country.code, r.code), { vm.choose(r) },
                            supporting = placeLine(r), subtitle = r.abbreviation,
                        )
                    }
                }
                is Outcome.ChooseCountry -> Column {
                    Text(stringResource(R.string.pick_country), Modifier.padding(bottom = Spacing.small).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    FormatCountries(vm, o.countries) { vm.chooseFormatCountry(it) }
                }
                null -> {}
            } } }
            }
            if (!typing) {
                if (!country.hasRegions) CountryOnly(vm)
                TripCard(vm)
                // How a plate is built sits next to the place where plates are typed.
                PlateInfo(country, onGuide)
                // Easy to find without opening the settings: the voice message for the car.
                CarMessage(vm)
                RecentFinds(vm, onDays) { region, code -> sheet.open(code, region) }
            }
        }
    }
    RegionSheet(vm, sheet)
}

private fun speechIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
}

/** Whether the phone can listen; without speech recognition there is no microphone in the field. */
internal fun Context.canSpeak(): Boolean = speechIntent().resolveActivity(packageManager) != null

/** The parts of a [PlateField] that are tapped. */
internal enum class FieldPart { FIELD, SPEAK, SAVE }

/**
 * The field for a plate, with the microphone in it ([onSpeak], null without speech recognition) and the check mark that saves
 * beside it; the guide [HowTo] shows the same one. [typing] is true while it has the focus, which [onLeave] gives up. [mark] is
 * added to each part.
 */
@Composable
internal fun PlateField(
    text: String, onText: (String) -> Unit, onSubmit: () -> Unit, onSpeak: (() -> Unit)?,
    typing: Boolean = false, onTyping: (Boolean) -> Unit = {}, onLeave: () -> Unit = {}, mark: (FieldPart) -> Modifier = { Modifier },
) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
    OutlinedTextField(
        text, onText, mark(FieldPart.FIELD).weight(1f).onFocusChanged { onTyping(it.isFocused) },
        placeholder = { Text(stringResource(R.string.plate_hint)) },
        leadingIcon = {
            if (typing) IconButton(onLeave) { SymbolIcon(R.drawable.ic_arrow_left, stringResource(R.string.back)) }
            else SymbolIcon(R.drawable.ic_magnify, null)
        },
        // One symbol at the end: it empties the field while something is typed, else it listens.
        trailingIcon = if (text.isNotEmpty()) {
            { IconButton({ onText("") }) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.clear)) } }
        } else if (onSpeak != null) {
            { IconButton(onSpeak, mark(FieldPart.SPEAK)) { SymbolIcon(R.drawable.ic_microphone, stringResource(R.string.speak)) } }
        } else null,
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onSubmit() }),
    )
    FilledIconButton(onSubmit, mark(FieldPart.SAVE), enabled = text.isNotBlank()) {
        SymbolIcon(R.drawable.ic_check, stringResource(R.string.add))
    }
}

/** What the text typed so far would add, with the district map; nothing is stored until it is confirmed. */
@Composable
private fun LivePreview(vm: AtlasViewModel, text: String, onPick: (Hit) -> Unit, onCountry: (Country) -> Unit) {
    val hits = vm.suggestAll(text)
    val formats = vm.formatCountries(text, hits)
    val named = vm.namedCountries(text)
    if (hits.isEmpty() && formats.isEmpty() && named.isEmpty()) return
    // The flag only where more than one country is in the list.
    val several = hits.any { it.country.code != vm.selected?.code } || (hits.isNotEmpty() && (formats.isNotEmpty() || named.isNotEmpty()))
    // The rows are buttons of their own, so they stand on the page, not in a card (their gap is their own padding).
    Column {
        FormatCountries(vm, named, onCountry)
        hits.forEach { (country, r) ->
            FindRow(
                r.code, r.title, vm.atlas.isFound(country.code, r.code), { onPick(Hit(country, r)) },
                overline = if (several) flag(country.code) + "  " + country.name else null,
                supporting = placeLine(r), subtitle = r.abbreviation,
            )
        }
        FormatCountries(vm, formats, onCountry)
    }
}

/**
 * Countries whose plates are written like the text ("1-ABC-123": Belgium): one without regions is counted with a tap,
 * one with regions is chosen so its code can be typed.
 */
@Composable
private fun FormatCountries(vm: AtlasViewModel, countries: List<Country>, onPick: (Country) -> Unit) {
    countries.forEach { c ->
        FindRow(
            c.code, c.name, !c.hasRegions && vm.atlas.isFound(c.code, null), { onPick(c) },
            supporting = { Text(stringResource(if (c.hasRegions) R.string.format_regional else R.string.format_whole)) },
            thumb = { FlagThumb(c.code) },
        )
    }
}

@Composable
private fun CountryOnly(vm: AtlasViewModel) {
    val country = vm.selected ?: return
    val seen = vm.atlas.isFound(country.code, null)
    AppCard {
        Column(Modifier.fillMaxWidth().padding(Spacing.large), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Text(flag(country.code), style = MaterialTheme.typography.displayMedium)
            Text(country.name, style = MaterialTheme.typography.headlineSmall)
            androidx.compose.material3.Button({ vm.markCountry() }) {
                SymbolIcon(R.drawable.ic_check_circle, null, size = 18.dp)
                Text(stringResource(if (seen) R.string.seen_again else R.string.mark_seen), Modifier.padding(start = Spacing.small))
            }
            // An extra with plates of its own (Åland, ÅL) is marked here, with its parent.
            vm.extrasOf(country).forEach { extra ->
                androidx.compose.material3.FilledTonalButton({ vm.markCountry(extra) }) {
                    Text(stringResource(R.string.mark_extra, flag(extra.code) + " " + extra.name))
                }
            }
        }
    }
}

/**
 * What a new find says in the snackbar: "RO Rosenheim · 4 of 151 in Bavaria" (the region's state, or the whole country
 * if it has none), and "Bavaria complete!" when it was the last one of the group. Bonus entries count towards nothing.
 */
private fun foundMessage(resources: android.content.res.Resources, vm: AtlasViewModel, country: Country, region: Region): String {
    val name = "${region.code} ${region.title}"
    if (region.bonus) return name
    val groups = vm.atlas.byState(country)
    // Find the group by code: the parser may return the region with its state in another language.
    val group = groups.firstOrNull { g -> g.state != null && g.entries.any { it.region.code == region.code } }
    val p = group?.progress ?: vm.atlas.progress(country)
    if (p.total <= 1) return name
    val where = group?.state ?: country.name
    val progress = if (p.found == p.total) resources.getString(R.string.group_complete, where) else resources.getString(R.string.group_progress, p.found, p.total, where)
    return "$name · $progress"
}

/** The latest finds and the way to all of them, sorted by day. */
@Composable
private fun RecentFinds(vm: AtlasViewModel, onDays: () -> Unit, onOpen: (Region, String) -> Unit) {
    val recent = vm.recent(RECENT_FINDS)
    if (recent.isEmpty()) return
    val today = remember(vm.atlas, vm.countries) { vm.findsToday() }
    Text(stringResource(R.string.recent), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    Column(Modifier.fillMaxWidth()) {
        recent.forEach { find -> RecentFindRow(vm, find, find.millis?.let { since(it) } ?: stringResource(R.string.reached_undated), onOpen) }
    }
    ProgressLink(
        R.drawable.ic_calendar_outline, stringResource(R.string.finds_by_day),
        if (today == 0) stringResource(R.string.finds_today_none) else pluralStringResource(R.plurals.finds_today, today, today), onDays,
    )
}

/** How many finds the capture page lists; all others are on [FindDaysPage]. */
private const val RECENT_FINDS = 5

/** A find in a list that mixes countries: its origin and [note] (when it was seen), and the flag on the small map. */
@Composable
internal fun RecentFindRow(vm: AtlasViewModel, find: RecentFind, note: String?, onOpen: (Region, String) -> Unit) {
    val region = find.region
    // The map data of a country is big: the row stands at once, its map follows in the room kept for it.
    var mapRead by remember(find.country.code) { mutableStateOf(vm.isGeoRead(find.country)) }
    if (region != null) LaunchedEffect(find.country.code) { vm.readGeo(find.country); mapRead = true }
    FindRow(
        region?.code ?: find.country.code, region?.title ?: find.country.name, true,
        region?.let { { onOpen(it, find.country.code) } },
        supporting = if (region?.origin == null && note == null) null else { {
            Column {
                if (region?.origin != null) OriginLabel(region)
                note?.let { Text(it) }
            }
        } },
        thumb = {
            if (region == null) FlagThumb(find.country.code)
            else Crossfade(mapRead, animationSpec = if (rememberMotion()) tween(Motion.FADE_IN) else snap(), label = "map") { read ->
                val geo = if (read) vm.geo(find.country) else null
                when {
                    !read -> Spacer(Modifier.size(ThumbSize))
                    geo == null -> FlagThumb(find.country.code)
                    else -> RegionThumb(geo, region, find.country.codesOfStateOf(region), country = find.country.code)
                }
            }
        },
    )
}

/** The origin town, or else the state: the second line of a region in a list of matches. */
private fun placeLine(r: Region): (@Composable () -> Unit)? =
    if (r.origin != null) { { OriginLabel(r) } } else r.stateLabel?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } }

/** "just now", "5 minutes ago", "3 hours ago", and after a day the date, as everywhere else. */
@Composable
private fun since(millis: Long): String = when (val age = io.github.alexschmitz222.platequest.core.Dates.age(millis, System.currentTimeMillis())) {
    io.github.alexschmitz222.platequest.core.Dates.Age.JustNow -> stringResource(R.string.just_now)
    is io.github.alexschmitz222.platequest.core.Dates.Age.Minutes -> pluralStringResource(R.plurals.ago_minutes, age.count, age.count)
    is io.github.alexschmitz222.platequest.core.Dates.Age.Hours -> pluralStringResource(R.plurals.ago_hours, age.count, age.count)
    null -> formatDate(millis)
}

/** The hidden code that opens the design gallery from the capture field ("#galerie" or "#gallery"). */
internal fun isGalleryCode(text: String): Boolean = text.trim().lowercase() in setOf("#galerie", "#gallery")
