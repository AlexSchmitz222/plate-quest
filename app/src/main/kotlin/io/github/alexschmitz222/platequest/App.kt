// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.alexschmitz222.platequest

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

private enum class Tab(@DrawableRes val icon: Int, @StringRes val label: Int) {
    CAPTURE(R.drawable.ic_plus_circle, R.string.nav_capture),
    COLLECTION(R.drawable.ic_book_open_page_variant, R.string.nav_collection),
    PROGRESS(R.drawable.ic_trophy, R.string.nav_progress),
}

private enum class Page { SETTINGS, BACKUP, LICENCES, CHANGELOG, VOICE, GUIDE, COUNTRIES, BADGES, RANKS, PASSPORT }

/** The open pages are saved by name, so a stack survives rotation and process death. */
private val stackSaver = listSaver<androidx.compose.runtime.MutableState<List<Page>>, String>(
    save = { state -> state.value.map { it.name } },
    restore = { names -> mutableStateOf(names.map(Page::valueOf)) },
)

/** Key of a page's saved state; the same page opened at another depth starts fresh. */
private fun stateKey(stack: List<Page>): String = stack.lastOrNull()?.let { "${stack.size}-${it.name}" } ?: "main"

private fun ProgressPage.page(): Page = when (this) {
    ProgressPage.COUNTRIES -> Page.COUNTRIES
    ProgressPage.BADGES -> Page.BADGES
    ProgressPage.RANKS -> Page.RANKS
    ProgressPage.PASSPORT -> Page.PASSPORT
}

/** Three main screens behind a bottom bar; settings and its sub-pages replace them. */
@Composable
fun PlateQuestApp(vm: AtlasViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.CAPTURE) }
    // Pages lie on a stack above the main screens; "back" always returns to the page (and its state) it came from.
    var stack by rememberSaveable(saver = stackSaver) { mutableStateOf(emptyList<Page>()) }
    val pageStates = rememberSaveableStateHolder()
    fun open(page: Page) { stack = stack + page }
    fun back() { pageStates.removeState(stateKey(stack)); stack = stack.dropLast(1) }
    fun home() { while (stack.isNotEmpty()) back() }

    // A shortcut or shared text always lands on the capture page.
    androidx.compose.runtime.LaunchedEffect(vm.voiceRequested, vm.sharedText) {
        if (vm.voiceRequested || vm.sharedText != null) { tab = Tab.CAPTURE; home() }
    }

    // Existing installs (with finds) skip the first-start screen.
    // Decided once at the start: an import inside the introduction fills the collection, which must not end it.
    val freshStart = androidx.compose.runtime.remember { !vm.onboarded && vm.atlas.all.isEmpty() }
    if (vm.onboardingOpen || vm.tourSince != null || (!vm.onboarded && freshStart)) { Onboarding(vm); return }
    val paradeHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.foundation.layout.Box(Modifier.swipeCode { if (vm.haptics) paradeHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); vm.parade() }) {
    BackHandler(stack.isNotEmpty()) { back() }
    // A deeper page slides in from the right, back out to the left; the main screens are depth 0.
    val motion = rememberMotion()
    androidx.compose.animation.AnimatedContent(stack, transitionSpec = slideTransition(motion) { s: List<Page> -> s.size }, label = "page") { shown ->
    pageStates.SaveableStateProvider(stateKey(shown)) {
    when (shown.lastOrNull()) {
        Page.SETTINGS -> SettingsPage(vm, ::back, { open(Page.BACKUP) }, { open(Page.LICENCES) }, { open(Page.CHANGELOG) }, { open(Page.VOICE) })
        Page.BACKUP -> BackupPage(vm, ::back)
        Page.LICENCES -> LicencesPage(vm, ::back)
        Page.CHANGELOG -> ChangelogPage(::back)
        Page.VOICE -> VoiceCheck(vm, ::back)
        Page.GUIDE -> vm.selected?.let { PlateGuide(it, ::back) }
        Page.COUNTRIES -> AllCountriesPage(vm, { vm.select(it); tab = Tab.COLLECTION; home() }, ::back)
        Page.BADGES -> BadgesPage(vm, ::back)
        Page.RANKS -> RanksPage(vm, ::back)
        Page.PASSPORT -> PassportPage(vm, ::back)
        null -> {
        val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
        val removed = vm.removedFind
        val message = removed?.let { stringResource(R.string.find_removed, it.second) }
        val undoLabel = stringResource(R.string.undo)
        androidx.compose.runtime.LaunchedEffect(removed) {
            if (message != null) {
                try {
                    val result = snackbar.showSnackbar(message, undoLabel, withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Long)
                    if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.undoRemove() else vm.clearRemoved()
                } finally {
                    // Leaving the page cancels this; the message must not come back stale (a newer removal stays).
                    if (vm.removedFind === removed) vm.clearRemoved()
                }
            }
        }
        // The bar stays in place on every screen, so the title and the settings are always where they were.
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
        Scaffold(
            snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(if (tab == Tab.CAPTURE) R.string.app_name else tab.label)) },
                    actions = {
                        IconButton({ open(Page.SETTINGS) }) { SymbolIcon(R.drawable.ic_cog, stringResource(R.string.settings)) }
                    },
                )
            },
            bottomBar = {
                if (!wide) NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { SymbolIcon(t.icon, null) },
                            label = { Text(stringResource(t.label)) },
                        )
                    }
                }
            },
        ) { padding ->
            val screen: @Composable (Modifier) -> Unit = { modifier ->
                androidx.compose.animation.AnimatedContent(tab, transitionSpec = slideTransition(motion) { t: Tab -> t.ordinal }, label = "tab") { shown ->
                    when (shown) {
                        Tab.CAPTURE -> CaptureScreen(vm, { open(Page.VOICE) }, { open(Page.GUIDE) }, modifier)
                        Tab.COLLECTION -> CollectionScreen(vm, modifier)
                        Tab.PROGRESS -> ProgressScreen(vm, { vm.select(it); tab = Tab.COLLECTION }, { open(it.page()) }, modifier)
                    }
                }
            }
            if (!wide) screen(Modifier.padding(padding)) else androidx.compose.foundation.layout.Row(Modifier.padding(padding)) {
                // Material 3: from 600 dp wide the bottom bar becomes a navigation rail.
                androidx.compose.material3.NavigationRail {
                    Tab.entries.forEach { t ->
                        androidx.compose.material3.NavigationRailItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { SymbolIcon(t.icon, null) },
                            label = { Text(stringResource(t.label)) },
                        )
                    }
                }
                // Capture and progress are narrow columns and stay readable; the collection list uses the width for list and detail.
                androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    screen(if (tab == Tab.COLLECTION) Modifier else Modifier.widthIn(max = 720.dp))
                }
            }
        }
        }
    }
    }
    }
    Confetti(vm.celebrations, vm.celebrated, vm.celebrationSound, vm.confetti) { vm.celebrated = it }
    Confetti(vm.smallCelebrations, vm.smallCelebrated, sound = false, enabled = vm.confetti, small = true) { vm.smallCelebrated = it }
    Rides(vm.rides, vm.ridePlayed, { id -> vm.rideRequests[id]?.let { it.vehicle to (it.sound && vm.vehicleSound) } ?: (null to vm.vehicleSound) }) { vm.ridePlayed = it }
    ReachedDialog(vm)
    }
}
