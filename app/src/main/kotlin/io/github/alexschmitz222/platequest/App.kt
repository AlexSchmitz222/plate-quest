// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.alexschmitz222.platequest

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.graphicsLayer
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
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

private enum class Page { SETTINGS, COUNTRY_SWITCH, BACKUP, LICENCES, CHANGELOG, VOICE, GUIDE, COUNTRIES, BADGES, RANKS, PASSPORT, GALLERY, STATE, SOURCES, DAYS, CRASHES }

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
    // The state whose codes the state page lists (see CollectionScreen).
    var stateKey by rememberSaveable { mutableStateOf<String?>(null) }
    // The find whose sources the sources page lists: "country|code".
    var sourcesKey by rememberSaveable { mutableStateOf<String?>(null) }
    // The country of the plate guide, when it is not the selected one (a question named it).
    var guideCode by rememberSaveable { mutableStateOf<String?>(null) }
    fun open(page: Page) { stack = stack + page }
    fun back() { pageStates.removeState(stateKey(stack)); stack = stack.dropLast(1) }
    fun home() { while (stack.isNotEmpty()) back() }

    // A shortcut or shared text always lands on the capture page.
    androidx.compose.runtime.LaunchedEffect(vm.voiceRequested, vm.sharedText) {
        if (vm.voiceRequested || vm.sharedText != null) { tab = Tab.CAPTURE; home() }
    }

    androidx.compose.runtime.LaunchedEffect(vm.guideRequest) { vm.guideRequest?.let { guideCode = it; open(Page.GUIDE); vm.guideOpened() } }

    androidx.compose.runtime.LaunchedEffect(tab, stack) { CrashLog.mark("screen " + (stack.lastOrNull()?.name ?: tab.name)) }

    // Existing installs (with finds) skip the first-start screen.
    // Decided once at the start: an import inside the introduction fills the collection, which must not end it.
    val freshStart = androidx.compose.runtime.remember { !vm.onboarded && vm.atlas.all.isEmpty() }
    if (vm.onboardingOpen || vm.tourSince != null || (!vm.onboarded && freshStart)) { Onboarding(vm); StorageDialog(vm); return }
    val paradeHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.runtime.CompositionLocalProvider(LocalOpenSources provides { c, r -> sourcesKey = c.code + "|" + r.code; open(Page.SOURCES) }) {
    androidx.compose.foundation.layout.Box(Modifier.swipeCode { if (vm.haptics) paradeHaptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); vm.parade() }) {
    // One snackbar for the main screens and the pages that offer Undo (the state page).
    val snackbar = androidx.compose.runtime.remember { androidx.compose.material3.SnackbarHostState() }
    val removed = vm.removedFind
    val message = removed?.let { stringResource(R.string.find_removed, it.label) }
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
    val found = vm.foundNotice
    val detailsLabel = stringResource(R.string.details)
    androidx.compose.runtime.LaunchedEffect(found) {
        if (found != null) {
            try {
                val result = snackbar.showSnackbar(found.text, detailsLabel, withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Long)
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) { tab = Tab.CAPTURE; home(); vm.requestDetail(found) }
            } finally {
                if (vm.foundNotice === found) vm.clearFoundNotice()
            }
        }
    }
    val counted = vm.countryFound
    val countedText = counted?.let { stringResource(if (it.before == null) R.string.country_found else R.string.found_again, flag(it.country.code) + " " + it.country.name) }
    androidx.compose.runtime.LaunchedEffect(counted) {
        if (countedText != null) {
            try {
                val result = snackbar.showSnackbar(countedText, undoLabel, withDismissAction = true, duration = androidx.compose.material3.SnackbarDuration.Long)
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.undoCountryFound()
            } finally {
                if (vm.countryFound === counted) vm.clearCountryFound()
            }
        }
    }
    // A deeper page slides in from the right, back out to the left; the main screens are depth 0.
    val motion = rememberMotion()
    // Predictive back: while the gesture runs the page shrinks and follows the finger; cancelling springs it back.
    var backProgress by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    // On the other two tabs "back" leads to Capture before it leaves the app.
    androidx.activity.compose.PredictiveBackHandler(stack.isNotEmpty() || tab != Tab.CAPTURE) { progress ->
        try {
            progress.collect { if (motion) backProgress = it.progress }
            if (stack.isNotEmpty()) back() else tab = Tab.CAPTURE
        } finally { backProgress = 0f }
    }
    androidx.compose.animation.AnimatedContent(stack, Modifier.graphicsLayer {
        scaleX = 1f - 0.1f * backProgress; scaleY = scaleX; translationX = size.width * 0.05f * backProgress
    }, transitionSpec = slideTransition(motion) { s: List<Page> -> s.size }, label = "page") { shown ->
    pageStates.SaveableStateProvider(stateKey(shown)) {
    when (shown.lastOrNull()) {
        Page.SETTINGS -> SettingsPage(vm, ::back, { open(Page.COUNTRY_SWITCH) }, { open(Page.BACKUP) }, { open(Page.LICENCES) }, { open(Page.CHANGELOG) }, { open(Page.VOICE) }, { open(Page.CRASHES) }, if (BuildConfig.DEBUG) { { open(Page.GALLERY) } } else null)
        Page.COUNTRY_SWITCH -> CountriesPage(vm, ::back)
        Page.BACKUP -> BackupPage(vm, ::back)
        Page.LICENCES -> LicencesPage(vm, ::back)
        Page.CHANGELOG -> ChangelogPage(::back)
        Page.VOICE -> VoiceCheck(vm, ::back)
        Page.GALLERY -> DesignGallery(::back)
        Page.CRASHES -> CrashReportsPage(::back)
        Page.GUIDE -> (vm.countries.firstOrNull { it.code == guideCode } ?: vm.selected)?.let { PlateGuide(it, ::back) }
        Page.COUNTRIES -> AllCountriesPage(vm, { vm.select(it); tab = Tab.COLLECTION; home() }, ::back)
        Page.BADGES -> BadgesPage(vm, ::back)
        Page.RANKS -> RanksPage(vm, ::back)
        Page.PASSPORT -> PassportPage(vm, ::back)
        Page.SOURCES -> {
            val (cc, rc) = (sourcesKey ?: "|").split("|")
            val c = vm.countries.firstOrNull { it.code == cc }
            val r = c?.regions?.firstOrNull { it.code == rc }
            if (c != null && r != null) SourcesPage(vm, c, r, ::back) { open(Page.LICENCES) }
        }
        Page.DAYS -> FindDaysPage(vm, ::back, snackbar)
        Page.STATE -> { val c = vm.selected; val k = stateKey; if (c != null && k != null) StatePage(vm, c, k, ::back, snackbar) }
        null -> {
        // The bar stays in place on every screen, so the title and the settings are always where they were.
        val wide = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() } >= WideWidth
        var typing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        var barPx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val imeOpen = androidx.compose.foundation.layout.WindowInsets.isImeVisible
        Scaffold(
            // Above the keyboard when it is open: the host sits above the (covered) bar, so the bar's height is taken back.
            snackbarHost = {
                // Above the keyboard; the navigation bar it normally sits on is behind the keyboard then (and gone while typing,
                // when it has no height to make up for, or the message would sit under the keyboard).
                androidx.compose.material3.SnackbarHost(snackbar, Modifier.imePadding().offset { androidx.compose.ui.unit.IntOffset(0, if (imeOpen && !typing && !wide) barPx else 0) })
            },
            topBar = {
                Reveal(!typing) { CenterAlignedTopAppBar(
                    title = { Text(stringResource(if (tab == Tab.CAPTURE) R.string.app_name else tab.label)) },
                    actions = {
                        ToolButton(R.drawable.ic_cog, stringResource(R.string.settings), { open(Page.SETTINGS) }, Modifier.padding(end = Spacing.small))
                    },
                ) }
            },
            bottomBar = {
                Reveal(!wide && !typing) { NavigationBar(Modifier.onSizeChanged { barPx = it.height }) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { SymbolIcon(t.icon, null) },
                            // One line always: with a large font the label shrinks a little instead of splitting a word ("Collec-tion").
                            label = {
                                Text(
                                    stringResource(t.label), maxLines = 1, softWrap = false,
                                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = MaterialTheme.typography.labelSmall.fontSize, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
                                )
                            },
                        )
                    }
                } }
            },
        ) { padding ->
            val screen: @Composable (Modifier) -> Unit = { modifier ->
                androidx.compose.animation.AnimatedContent(tab, transitionSpec = slideTransition(motion) { t: Tab -> t.ordinal }, label = "tab") { shown ->
                    when (shown) {
                        Tab.CAPTURE -> CaptureScreen(vm, { guideCode = null; open(Page.GUIDE) }, { open(Page.DAYS) }, modifier, onTyping = { typing = it }, onGallery = { open(Page.GALLERY) })
                        Tab.COLLECTION -> CollectionScreen(vm, { stateKey = it; open(Page.STATE) }, modifier)
                        Tab.PROGRESS -> ProgressScreen(vm, { vm.select(it); tab = Tab.COLLECTION }, { open(it.page()) }, modifier)
                    }
                }
            }
            // One place for the screen in both layouts: what it remembers (typed text, search, list or map) is kept by place, and
            // with a branch of its own for wide windows it was gone after turning the phone.
            androidx.compose.foundation.layout.Row(Modifier.padding(padding)) {
                // Material 3: from 600 dp wide the bottom bar becomes a navigation rail.
                if (wide) androidx.compose.material3.NavigationRail {
                    Tab.entries.forEach { t ->
                        androidx.compose.material3.NavigationRailItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { SymbolIcon(t.icon, null) },
                            // One line always: with a large font the label shrinks a little instead of splitting a word ("Collec-tion").
                            label = {
                                Text(
                                    stringResource(t.label), maxLines = 1, softWrap = false,
                                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = MaterialTheme.typography.labelSmall.fontSize, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
                                )
                            },
                        )
                    }
                }
                // Capture and progress are narrow columns and stay readable; the collection list uses the width for list and detail.
                androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    screen(if (!wide || tab == Tab.COLLECTION) Modifier else Modifier.widthIn(max = 720.dp))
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
    RecoveryDialog(vm)
    StorageDialog(vm)
    }
    }
}
