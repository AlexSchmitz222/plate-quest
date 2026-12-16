// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.animation.togetherWith
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Modifier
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
fun CaptureScreen(vm: AtlasViewModel, onVoice: () -> Unit, onGuide: () -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    var sheet: Pair<Region, String>? by remember { mutableStateOf(null) }
    val country = vm.selected
    Column(modifier.softSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        UpdateBanner(vm, Modifier.padding(horizontal = 16.dp))
        CountryRow(vm)
        Column(Modifier.padding(horizontal = 16.dp).softSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (country == null) { Text(stringResource(R.string.no_packs)); return@Column }
            if (!country.hasRegions) {
                CountryOnly(vm)
            } else {
                val submit = { vm.enter(text); text = "" }
                val context = LocalContext.current
                val speakPrompt = stringResource(R.string.speak_prompt)
                val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                    val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrEmpty()) vm.enterSpoken(spoken)
                }
                val speechIntent = remember {
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    }
                }
                val canSpeak = remember { speechIntent.resolveActivity(context.packageManager) != null }
                LaunchedEffect(vm.voiceRequested) {
                    if (vm.voiceRequested) {
                        vm.voiceHandled()
                        if (canSpeak) {
                            speechIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, speakPrompt)
                            speech.launch(speechIntent)
                        }
                    }
                }
                LaunchedEffect(vm.sharedText) { vm.sharedText?.let { text = it; vm.sharedTextHandled() } }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        text, { text = it; if (it.isNotEmpty()) vm.dismissOutcome() }, Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.plate_hint)) },
                        leadingIcon = { SymbolIcon(R.drawable.ic_magnify, null) },
                        trailingIcon = if (canSpeak) {
                            {
                                IconButton({
                                    speechIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, speakPrompt)
                                    speech.launch(speechIntent)
                                }) { SymbolIcon(R.drawable.ic_microphone, stringResource(R.string.speak)) }
                            }
                        } else null,
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) submit() }),
                    )
                    FilledIconButton(submit, enabled = text.isNotBlank()) {
                        SymbolIcon(R.drawable.ic_check, stringResource(R.string.add))
                    }
                }
                androidx.compose.material3.TextButton(onVoice, Modifier.align(Alignment.End)) {
                    SymbolIcon(R.drawable.ic_microphone, null, size = 18.dp)
                    Text(stringResource(R.string.voice_open), Modifier.padding(start = 8.dp))
                }
                Reveal(text.isNotBlank() && vm.outcome == null) { LivePreview(vm, text) { vm.chooseHit(it); text = "" } }
            QuipCard(vm, text)
                // The result card is a confirmation, not a page: it goes away by itself.
                val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                val motion = rememberMotion()
                LaunchedEffect(vm.outcome) {
                    if (vm.outcome is Outcome.Added) {
                        if (vm.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                        delay(8000); vm.dismissOutcome()
                    }
                }
                androidx.compose.animation.AnimatedContent(
                    vm.outcome,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220, delayMillis = 40)) togetherWith
                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(110))) using
                            androidx.compose.animation.SizeTransform(clip = false)
                    },
                    label = "outcome",
                ) { o -> when (o) {
                    is Outcome.Added -> ResultCard(vm, o.region)
                    is Outcome.Missing -> AppCard(Modifier.fillMaxWidth()) {
                        EmptyState(R.drawable.ic_magnify_close, stringResource(R.string.not_found, o.input))
                    }
                    is Outcome.Choose -> AppCard {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Text(stringResource(R.string.pick_one), Modifier.padding(16.dp, 8.dp), style = MaterialTheme.typography.titleMedium)
                            val geo = country?.let { vm.geo(it) }
                            o.options.forEach { r ->
                                FindRow(
                                    r.code, r.name, country != null && vm.atlas.isFound(country.code, r.code), { vm.choose(r) },
                                    supporting = placeLine(r),
                                    showCheck = true,
                                    thumb = geo?.let { { RegionThumb(it, r) } },
                                )
                            }
                        }
                    }
                    null -> {}
                } }
            }
            TripCard(vm)
            // How a plate is built sits next to the place where plates are typed.
            PlateInfo(country, onGuide)
            // Easy to find without opening the settings: the voice message for the car.
            ShowCarMessageButton(vm)
            RecentFinds(vm) { region, code -> sheet = region to code }
        }
    }
    sheet?.let { (region, code) ->
        vm.countries.firstOrNull { it.code == code }?.let { c -> RegionSheet(vm, c, region) { sheet = null } }
    }
}

/** What the text typed so far would add, with the district map; nothing is stored until it is confirmed. */
@Composable
private fun LivePreview(vm: AtlasViewModel, text: String, onPick: (Hit) -> Unit) {
    val hits = vm.suggestAll(text)
    if (hits.isEmpty()) return
    // The flag only where more than one country is in the list.
    val several = hits.any { it.country.code != vm.selected?.code }
    AppCard {
        Column(Modifier.padding(vertical = 4.dp)) {
            hits.forEach { (country, r) ->
                val geo = vm.geo(country)
                FindRow(
                    r.code, r.name, vm.atlas.isFound(country.code, r.code), { onPick(Hit(country, r)) },
                    overline = if (several) flag(country.code) + "  " + country.name else null,
                    supporting = placeLine(r),
                    showCheck = true,
                    thumb = geo?.let { { RegionThumb(it, r) } },
                )
            }
        }
    }
}

@Composable
private fun CountryOnly(vm: AtlasViewModel) {
    val country = vm.selected ?: return
    val seen = vm.atlas.isFound(country.code, null)
    AppCard {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(flag(country.code), style = MaterialTheme.typography.displayMedium)
            Text(country.name, style = MaterialTheme.typography.headlineSmall)
            androidx.compose.material3.Button({ vm.markCountry() }) {
                SymbolIcon(R.drawable.ic_check_circle, null, size = 18.dp)
                Text(stringResource(if (seen) R.string.seen_again else R.string.mark_seen), Modifier.padding(start = 8.dp))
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

@Composable
private fun ResultCard(vm: AtlasViewModel, region: Region) {
    val country = vm.selected ?: return
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RegionMap(region, vm.geo(country), online = vm.onlineMaps)
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CodeBadge(region.code, true, large = true)
                RegionFacts(region, Modifier.weight(1f))
                IconButton({ vm.toggle(region) }) { SymbolIcon(R.drawable.ic_delete_outline, stringResource(R.string.remove_seen)) }
            }
            GroupProgress(vm, country, region)
        }
    }
}

/**
 * Where the find leaves the user: "3 of 26 in Bavaria" (the region's state, or the whole country if it
 * has none), and a cheer when the last one of the group was found. Bonus entries count towards nothing.
 */
@Composable
private fun GroupProgress(vm: AtlasViewModel, country: Country, region: Region) {
    if (region.bonus) return
    val groups = remember(vm.atlas, country) { vm.atlas.byState(country) }
    // Find the group by code: the parser may return the region with its state in another language.
    val group = groups.firstOrNull { g -> g.state != null && g.entries.any { it.region.code == region.code } }
    val p = group?.progress ?: vm.atlas.progress(country)
    if (p.total <= 1) return
    val where = group?.state ?: country.name
    val complete = p.found == p.total
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (complete) stringResource(R.string.group_complete, where)
            else stringResource(R.string.group_progress, p.found, p.total, where),
            style = if (complete) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (complete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProgressBar(p.found.toFloat() / p.total, Modifier.fillMaxWidth())
    }
}

@Composable
private fun RecentFinds(vm: AtlasViewModel, onOpen: (Region, String) -> Unit) {
    val recent = vm.recent(5)
    if (recent.isEmpty()) return
    Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleMedium)
    Column(Modifier.fillMaxWidth()) {
        recent.forEach { find ->
            val region = find.region
            val geo = if (region != null) vm.geo(find.country) else null
            FindRow(
                region?.code ?: find.country.code, region?.name ?: find.country.name, true,
                region?.let { { onOpen(it, find.country.code) } },
                supporting = {
                    Column {
                        if (region?.origin != null) OriginLabel(region)
                        Text(since(find.millis))
                    }
                },
                thumb = if (geo != null && region != null) { { RegionThumb(geo, region, country = find.country.code) } } else { { FlagThumb(find.country.code) } },
            )
        }
    }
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
