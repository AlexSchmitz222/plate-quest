// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** The steps of the first start: one decision on each page, with what it means. */
private enum class Step(@DrawableRes val icon: Int, @StringRes val title: Int) {
    WELCOME(R.drawable.ic_launcher_foreground, R.string.welcome_title),
    COUNTRY(R.drawable.ic_home_outline, R.string.onboarding_country_title),
    PLACES(R.drawable.ic_map_marker_outline, R.string.onboarding_places_title),
    MAPS(R.drawable.ic_map, R.string.onboarding_maps_title),
    CAR(R.drawable.ic_microphone, R.string.onboarding_car_title),
    LOOK(R.drawable.ic_palette, R.string.onboarding_look_title),
    DONE(R.drawable.ic_check_circle, R.string.onboarding_done_title),
}

/**
 * Shown after the installation and again from the settings. Every optional feature stays off until it
 * is chosen here; swiping and the buttons both move between the steps, and "Skip" keeps the defaults.
 */
@Composable
fun Onboarding(vm: AtlasViewModel) {
    val steps = Step.entries
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = page == steps.lastIndex
    val go = { to: Int -> scope.launch { pager.animateScrollToPage(to) }; Unit }
    BackHandler(page > 0 || vm.onboarded || vm.onboardingOpen) { if (page > 0) go(page - 1) else vm.finishOnboarding() }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                if (!last) TextButton({ vm.finishOnboarding() }) { Text(stringResource(R.string.onboarding_skip)) }
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { i ->
                StepPage(vm, steps[i])
            }
            StepDots(
                page, steps.size,
                stringResource(R.string.onboarding_step, page + 1, steps.size, stringResource(steps[page].title)),
                Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
            )
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) TextButton({ go(page - 1) }) { Text(stringResource(R.string.back)) }
                Spacer(Modifier.weight(1f))
                Button({ if (last) vm.finishOnboarding() else go(page + 1) }) {
                    Text(stringResource(if (last) R.string.welcome_start else R.string.onboarding_next))
                }
            }
        }
    }
}

@Composable
private fun StepPage(vm: AtlasViewModel, step: Step) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StepIcon(step)
        Text(stringResource(step.title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        when (step) {
            Step.WELCOME -> {
                Body(R.string.welcome_text)
                Details(R.string.onboarding_welcome_privacy)
                Text(stringResource(R.string.language_label), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                LanguageChoice(vm)
            }
            Step.COUNTRY -> {
                Body(R.string.onboarding_country_text)
                CountryChoice(vm, names = true)
            }
            Step.PLACES -> {
                Body(R.string.onboarding_places_text)
                Details(R.string.onboarding_places_details)
                OutlinedCard(Modifier.fillMaxWidth()) { LocationToggle(vm, compact = true) }
            }
            Step.MAPS -> {
                Body(R.string.onboarding_maps_text)
                Details(R.string.onboarding_maps_details)
                OutlinedCard(Modifier.fillMaxWidth()) { OnlineMapsToggle(vm, compact = true) }
            }
            Step.CAR -> {
                Body(R.string.onboarding_car_text)
                Details(R.string.onboarding_car_details)
                OutlinedCard(Modifier.fillMaxWidth()) { CarVoiceToggle(vm, compact = true) }
            }
            Step.LOOK -> {
                Body(R.string.onboarding_look_text)
                ThemeChoice(vm)
                OutlinedCard(Modifier.fillMaxWidth()) { DynamicColorsToggle(vm, compact = true) }
            }
            Step.DONE -> {
                Body(R.string.onboarding_done_text)
                Tip(R.drawable.ic_microphone, stringResource(R.string.tip_shortcut, stringResource(R.string.shortcut_say_short)))
                Tip(R.drawable.ic_share_variant_outline, stringResource(R.string.tip_share))
                Tip(R.drawable.ic_backup_restore, stringResource(R.string.tip_backup))
                Tip(R.drawable.ic_cog, stringResource(R.string.tip_settings))
            }
        }
    }
}

/** The step's symbol in a round tile; the first step shows the app's own icon. */
@Composable
private fun StepIcon(step: Step) {
    if (step == Step.WELCOME) {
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
private fun Details(@StringRes text: Int) =
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Tip(@DrawableRes icon: Int, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    SymbolIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

/** Where in the steps we are: dots for the eye, "Step 2 of 7: ..." for screen readers, read out on each change. */
@Composable
private fun StepDots(page: Int, count: Int, label: String, modifier: Modifier) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == page) 24.dp else 8.dp, label = "dot")
            Box(
                Modifier.height(8.dp).width(width)
                    .background(if (i == page) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
        }
    }
}
