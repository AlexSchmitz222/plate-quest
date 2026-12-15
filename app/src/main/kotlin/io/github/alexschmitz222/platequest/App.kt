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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource

private enum class Tab(@DrawableRes val icon: Int, @StringRes val label: Int) {
    CAPTURE(R.drawable.ic_plus_circle, R.string.nav_capture),
    COLLECTION(R.drawable.ic_book_open_page_variant, R.string.nav_collection),
    PROGRESS(R.drawable.ic_trophy, R.string.nav_progress),
}

private enum class Page { SETTINGS, BACKUP, LICENCES, CHANGELOG, COUNTRIES, BADGES, RANKS, PASSPORT }

private fun Page.progress(): ProgressPage? = when (this) {
    Page.COUNTRIES -> ProgressPage.COUNTRIES
    Page.BADGES -> ProgressPage.BADGES
    Page.RANKS -> ProgressPage.RANKS
    Page.PASSPORT -> ProgressPage.PASSPORT
    else -> null
}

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
    var page: Page? by rememberSaveable { mutableStateOf(null) }

    // A shortcut or shared text always lands on the capture page.
    androidx.compose.runtime.LaunchedEffect(vm.voiceRequested, vm.sharedText) {
        if (vm.voiceRequested || vm.sharedText != null) { tab = Tab.CAPTURE; page = null }
    }

    // Existing installs (with finds) skip the first-start screen.
    if (vm.onboardingOpen || vm.tourSince != null || (!vm.onboarded && vm.atlas.all.isEmpty())) { Onboarding(vm); return }
    val paradeHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.foundation.layout.Box(Modifier.swipeCode { if (vm.haptics) paradeHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); vm.parade() }) {
    BackHandler(page != null) { page = if (page == Page.SETTINGS || page?.progress() != null) null else Page.SETTINGS }
    // Settings and its pages slide in from the right, back out to the left; the main screens are depth 0.
    val motion = rememberMotion()
    androidx.compose.animation.AnimatedContent(page, transitionSpec = slideTransition(motion) { p: Page? -> if (p == null) 0 else if (p == Page.SETTINGS || p.progress() != null) 1 else 2 }, label = "page") { shownPage ->
    when (shownPage) {
        Page.SETTINGS -> SettingsPage(vm, { page = null }, { page = Page.BACKUP }, { page = Page.LICENCES }, { page = Page.CHANGELOG })
        Page.BACKUP -> BackupPage(vm) { page = Page.SETTINGS }
        Page.LICENCES -> LicencesPage(vm) { page = Page.SETTINGS }
        Page.CHANGELOG -> ChangelogPage { page = Page.SETTINGS }
        Page.COUNTRIES -> AllCountriesPage(vm, { vm.select(it); tab = Tab.COLLECTION; page = null }) { page = null }
        Page.BADGES -> BadgesPage(vm) { page = null }
        Page.RANKS -> RanksPage(vm) { page = null }
        Page.PASSPORT -> PassportPage(vm) { page = null }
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
        // The bar leaves with a scroll down and returns with the first scroll up, as the header of the list does.
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
        val scrollBehavior = androidx.compose.material3.TopAppBarDefaults.enterAlwaysScrollBehavior()
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            snackbarHost = { androidx.compose.material3.SnackbarHost(snackbar) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(if (tab == Tab.CAPTURE) R.string.app_name else tab.label)) },
                    scrollBehavior = scrollBehavior,
                    actions = {
                        IconButton({ page = Page.SETTINGS }) { SymbolIcon(R.drawable.ic_cog, stringResource(R.string.settings)) }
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
                        Tab.CAPTURE -> CaptureScreen(vm, modifier)
                        Tab.COLLECTION -> CollectionScreen(vm, modifier)
                        Tab.PROGRESS -> ProgressScreen(vm, { vm.select(it); tab = Tab.COLLECTION }, { page = it.page() }, modifier)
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
    Confetti(vm.celebrations, vm.celebrated, vm.celebrationSound, vm.confetti) { vm.celebrated = it }
    Confetti(vm.smallCelebrations, vm.smallCelebrated, sound = false, enabled = vm.confetti, small = true) { vm.smallCelebrated = it }
    Rides(vm.rides, vm.ridePlayed, { id -> vm.rideRequests[id]?.let { it.vehicle to (it.sound && vm.vehicleSound) } ?: (null to vm.vehicleSound) }) { vm.ridePlayed = it }
    ReachedDialog(vm)
    WhatsNewDialog(vm) { page = Page.CHANGELOG }
    }
}
