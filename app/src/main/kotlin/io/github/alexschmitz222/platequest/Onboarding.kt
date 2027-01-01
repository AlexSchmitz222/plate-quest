// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.ui.semantics.Role
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch

/** The steps of the first start: one decision on each page, with what it means. */
private enum class Step(@DrawableRes val icon: Int, @StringRes val title: Int, val since: String? = null) {
    /** After an update: greets in the new version and lists what changed; never part of the first start. */
    UPDATED(R.drawable.ic_launcher_foreground, R.string.onboarding_update_title),
    WELCOME(R.drawable.ic_launcher_foreground, R.string.welcome_title),
    COUNTRY(R.drawable.ic_home_outline, R.string.onboarding_country_title),
    PLACES(R.drawable.ic_map_marker_outline, R.string.onboarding_places_title),
    MAPS(R.drawable.ic_map, R.string.onboarding_maps_title),
    UPDATES(R.drawable.ic_update, R.string.onboarding_updates_title),
    /** Since 0.16.0 the message appears by itself, for which a permission is missing where it was turned on before. */
    CAR(R.drawable.ic_car, R.string.onboarding_car_title, since = "0.16.0"),
    LOOK(R.drawable.ic_palette, R.string.onboarding_look_title),
    PLAY(R.drawable.ic_gamepad_variant_outline, R.string.onboarding_play_title, since = "0.7.0"),
    /**
     * After an update to 0.10.0 or later: the update check is now on by default; why, and the switch to turn it off.
     * Never part of the first start (UPDATES asks there). Shown to every updater; the switch shows their own choice.
     */
    UPDATES_ON(R.drawable.ic_update, R.string.onboarding_updates_on_title, since = "0.10.0"),
    /** Only for a collection that is still empty: a backup can be brought in right at the start. */
    IMPORT(R.drawable.ic_import, R.string.onboarding_import_title),
    TIPS(R.drawable.ic_information_outline, R.string.summary_tips),
    DONE(R.drawable.ic_check_circle, R.string.onboarding_done_title),
}

/** True when a version newer than [last] brought steps of its own: after an update only these are shown. */
fun hasNewSteps(last: String): Boolean = Step.entries.any { it.since != null && io.github.alexschmitz222.platequest.core.Versions.isNewer(it.since, last) }

/**
 * Shown after the installation and again from the settings. Every optional feature stays off until it
 * is chosen here, except the update check: it is on, but only for who has seen its step. Swiping and the buttons both move
 * between the steps; "Skip" keeps the defaults.
 */
@Composable
fun Onboarding(vm: AtlasViewModel) {
    // After an update (tourSince is the version that was installed before) only the steps that came later.
    val tour = vm.tourSince
    val steps = remember {
        val update = vm.whatsNew.isNotEmpty()
        if (tour == null) Step.entries.filter { (it != Step.UPDATED || update) && it != Step.UPDATES_ON && (it != Step.IMPORT || vm.atlas.all.isEmpty()) }
        else Step.entries.filter {
            it == Step.UPDATED || (it.since != null && io.github.alexschmitz222.platequest.core.Versions.isNewer(it.since, tour))
        }
    }
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    androidx.compose.runtime.LaunchedEffect(page) { CrashLog.mark("introduction " + steps[page].name)
        if (steps[page] == Step.UPDATES || steps[page] == Step.UPDATES_ON) vm.updateChoiceShown()
    }
    val last = page == steps.lastIndex
    val go = { to: Int -> scope.launch { pager.animateScrollToPage(to) }; Unit }
    BackHandler(page > 0 || vm.onboarded || vm.onboardingOpen) { if (page > 0) go(page - 1) else vm.finishOnboarding() }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.small), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                if (!last) PillButton(stringResource(R.string.onboarding_skip), { vm.finishOnboarding() }, Modifier)
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { i ->
                StepPage(vm, steps[i], tour != null) { target -> steps.indexOf(target).takeIf { it >= 0 }?.let { go(it) } }
            }
            StepDots(
                { page + pager.currentPageOffsetFraction }, steps.size, page,
                stringResource(
                    R.string.onboarding_step, page + 1, steps.size,
                    if (steps[page] == Step.UPDATED) stringResource(R.string.onboarding_update_title, vm.version) else stringResource(steps[page].title),
                ),
                Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.medium),
            )
            Row(Modifier.fillMaxWidth().padding(Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) PillButton(stringResource(R.string.back), { go(page - 1) }, Modifier)
                Spacer(Modifier.weight(1f))
                PillButton(
                    stringResource(if (last) R.string.welcome_start else R.string.onboarding_next),
                    { if (last) vm.finishOnboarding(celebrate = true) else go(page + 1) }, Modifier, PillKind.Primary,
                )
            }
        }
    }
}

@Composable
private fun StepPage(vm: AtlasViewModel, step: Step, tour: Boolean, onJump: (Step) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        StepIcon(step)
        if (tour && step != Step.UPDATED) Text(stringResource(R.string.onboarding_new), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        val stepTitle = if (step == Step.UPDATED) stringResource(R.string.onboarding_update_title, vm.version) else stringResource(step.title)
        // A headline wraps between words; "Kennzeichenat-las" looks wrong in it.
        Text(stepTitle, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall.copy(hyphens = androidx.compose.ui.text.style.Hyphens.None))
        when (step) {
            Step.UPDATED -> {
                Body(R.string.onboarding_update_text)
                vm.whatsNew.forEach { r ->
                    Text(listOfNotNull(r.version, releaseDate(r.date)).joinToString("  ·  "), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    r.sections.forEach { section ->
                        Text(section.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        section.items.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
            Step.IMPORT -> {
                Body(R.string.onboarding_import_text)
                Details(stepTitle, R.string.onboarding_import_details)
                val context = androidx.compose.ui.platform.LocalContext.current
                val import = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importFrom) }
                androidx.compose.material3.FilledTonalButton(
                    { import.launchSafely(context, arrayOf("application/json", "text/plain", "text/csv", "text/comma-separated-values", "application/csv", "application/octet-stream")) },
                    Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = !vm.backupBusy,
                ) {
                    SymbolIcon(R.drawable.ic_import, null, size = 20.dp)
                    Spacer(Modifier.width(Spacing.small))
                    Text(stringResource(R.string.import_button))
                }
                vm.notice?.let { Text(noticeText(it), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary) }
                ImportDetails(vm)
            }
            Step.WELCOME -> {
                Body(R.string.welcome_text)
                Details(stepTitle, R.string.onboarding_welcome_privacy)
                Text(stringResource(R.string.language_label), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                LanguageChoice(vm)
            }
            Step.COUNTRY -> {
                Body(R.string.onboarding_country_text)
                Body(R.string.onboarding_country_off)
                AppCard(Modifier.fillMaxWidth()) { CountryNamesToggle(vm, compact = true) }
                CountryChoice(vm, first = vm.hintedCountry?.code)
            }
            Step.PLACES -> {
                Body(R.string.onboarding_places_text)
                Details(stepTitle, R.string.onboarding_places_details)
                AppCard(Modifier.fillMaxWidth()) { LocationToggle(vm, compact = true) }
            }
            Step.MAPS -> {
                Body(R.string.onboarding_maps_text)
                Details(stepTitle, R.string.onboarding_maps_details)
                AppCard(Modifier.fillMaxWidth()) { OnlineMapsToggle(vm, compact = true) }
            }
            Step.UPDATES_ON -> {
                Body(R.string.onboarding_updates_on_text)
                Details(stepTitle, R.string.onboarding_updates_details)
                AppCard(Modifier.fillMaxWidth()) { UpdateCheckToggle(vm, compact = true) }
            }
            Step.UPDATES -> {
                Body(R.string.onboarding_updates_text)
                Details(stepTitle, R.string.onboarding_updates_details)
                AppCard(Modifier.fillMaxWidth()) { UpdateCheckToggle(vm, compact = true) }
                val context = androidx.compose.ui.platform.LocalContext.current
                PillButton(stringResource(R.string.github_link), { context.openLink(UpdateCheck.REPO) }, Modifier, icon = R.drawable.ic_open_in_new)
            }
            Step.CAR -> {
                Body(R.string.onboarding_car_text)
                Details(stepTitle, R.string.onboarding_car_details)
                AppCard(Modifier.fillMaxWidth()) { CarVoiceToggle(vm, compact = true) }
                CarSetup(vm)
            }
            Step.LOOK -> {
                Body(R.string.onboarding_look_text)
                ThemeChoice(vm)
                AppCard(Modifier.fillMaxWidth()) { DynamicColorsToggle(vm, compact = true) }
            }
            Step.PLAY -> {
                Body(R.string.onboarding_play_text)
                AppCard(Modifier.fillMaxWidth()) {
                    GamificationToggle(vm)
                    if (vm.gamification) ChillModeToggle(vm)
                    TripModeToggle(vm)
                    RankIconToggle(vm)
                }
                Details(stepTitle, R.string.onboarding_play_details)
            }
            Step.TIPS -> {
                Tip(R.drawable.ic_microphone, stringResource(R.string.tip_shortcut, stringResource(R.string.shortcut_say_short)))
                Tip(R.drawable.ic_share_variant_outline, stringResource(R.string.tip_share))
                Tip(R.drawable.ic_file_arrow_up_down_outline, stringResource(R.string.tip_backup))
                Tip(R.drawable.ic_cog, stringResource(R.string.tip_settings))
            }
            Step.DONE -> {
                Body(R.string.onboarding_done_text)
                Summary(vm, onJump)
            }
        }
    }
}

/** What was chosen in the steps, told in plain sentences, so it can be checked once more before starting. */
@Composable
private fun Summary(vm: AtlasViewModel, jump: (Step) -> Unit) {
    val home = vm.countries.firstOrNull { it.code == vm.defaultCode }
    val look = stringResource(when (vm.themeMode) { ThemeMode.LIGHT -> R.string.sum_look_light; ThemeMode.DARK -> R.string.sum_look_dark; else -> R.string.sum_look_system }) +
        if (vm.dynamicColors) " " + stringResource(R.string.sum_dynamic_on) else ""
    val rows = listOf(
        Triple(R.drawable.ic_translate, Step.WELCOME, stringResource(when (vm.language) { "de" -> R.string.sum_lang_de; "en" -> R.string.sum_lang_en; else -> R.string.sum_lang_system })),
        Triple(R.drawable.ic_home_outline, Step.COUNTRY, if (home != null) stringResource(R.string.sum_home_set, flag(home.code) + " " + home.name) else stringResource(R.string.sum_home_none)),
        Triple(R.drawable.ic_format_letter_case, Step.COUNTRY, stringResource(if (vm.countryNames) R.string.sum_names_on else R.string.sum_names_off)),
        Triple(R.drawable.ic_map_marker_outline, Step.PLACES, stringResource(if (vm.rememberLocation) R.string.sum_places_on else R.string.sum_places_off)),
        Triple(R.drawable.ic_map, Step.MAPS, stringResource(if (vm.onlineMaps) R.string.sum_maps_on else R.string.sum_maps_off)),
        Triple(R.drawable.ic_update, Step.UPDATES, stringResource(if (vm.updateCheck) R.string.sum_updates_on else R.string.sum_updates_off)),
        Triple(R.drawable.ic_car, Step.CAR, stringResource(if (vm.carVoice) R.string.sum_car_on else R.string.sum_car_off)),
        Triple(R.drawable.ic_palette, Step.LOOK, look),
        Triple(R.drawable.ic_gamepad_variant_outline, Step.PLAY, stringResource(if (!vm.gamification) R.string.sum_game_off else if (vm.chillMode) R.string.sum_chill_on else R.string.sum_chill_off)),
        Triple(R.drawable.ic_bag_suitcase_outline, Step.PLAY, stringResource(if (vm.tripMode) R.string.sum_trip_on else R.string.sum_trip_off)),
        Triple(R.drawable.ic_medal_outline, Step.PLAY, stringResource(if (vm.rankIcon) R.string.sum_rankicon_on else R.string.sum_rankicon_off)),
    )
    Text(stringResource(R.string.summary_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    // Each row leads back to its step, to change the choice.
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) { rows.forEach { (icon, step, text) ->
        FilledRow(Modifier.clickable(onClickLabel = stringResource(R.string.sum_change), role = Role.Button) { jump(step) }) { m -> Row(
            m.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Spacing.medium, vertical = Spacing.small),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.CenterVertically,
        ) {
            SymbolIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Box(Modifier.weight(1f)) { Marked(text) }
            SymbolIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
    } }
}

/** A sentence with «marked» words in bold and the primary colour (bold, so colour is not the only cue). */
@Composable
private fun Marked(text: String) {
    val parts = Regex("«([^»]*)»|([^«]+)").findAll(text).map { it.groupValues[1].ifEmpty { null } to it.groupValues[2].ifEmpty { null } }.toList()
    Text(buildAnnotatedString {
        parts.forEach { (mark, plain) ->
            if (mark != null) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) { append(mark) } else append(plain)
        }
    }, style = MaterialTheme.typography.bodyMedium)
}

/** The step's symbol in a round tile; the first step shows the app's own icon. */
@Composable
private fun StepIcon(step: Step) {
    if (step == Step.WELCOME || step == Step.UPDATED) {
        Image(
            painterResource(step.icon), null,
            Modifier.size(80.dp).background(colorResource(R.color.ic_launcher_background), CircleShape),
        )
    } else {
        Box(Modifier.size(72.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            SymbolIcon(step.icon, null, size = 36.dp, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun Body(@StringRes text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Details(title: String, @StringRes text: Int) = InfoLink(title, stringResource(text))

@Composable
private fun Tip(@DrawableRes icon: Int, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
    SymbolIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

/** Where in the steps we are: dots for the eye, "Step 2 of 7: ..." for screen readers, read out on each change. */
@Composable
private fun StepDots(position: () -> Float, count: Int, page: Int, label: String, modifier: Modifier) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        repeat(count) { i ->
            // The dot grows and shrinks with the swipe itself (position is the page plus how far it is dragged), not on its own timer.
            val near = (1f - kotlin.math.abs(i - position())).coerceIn(0f, 1f)
            Box(
                Modifier.height(8.dp).width((8f + 16f * near).dp)
                    .background(androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.primary, near), CircleShape),
            )
        }
    }
}
