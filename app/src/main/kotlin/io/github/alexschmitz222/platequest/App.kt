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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

private enum class Tab(@DrawableRes val icon: Int, @StringRes val label: Int) {
    CAPTURE(R.drawable.ic_plus_circle, R.string.nav_capture),
    COLLECTION(R.drawable.ic_book_open_page_variant, R.string.nav_collection),
    PROGRESS(R.drawable.ic_trophy, R.string.nav_progress),
}

private enum class Page { SETTINGS, BACKUP, LICENCES, CHANGELOG }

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
    if (vm.onboardingOpen || (!vm.onboarded && vm.atlas.all.isEmpty())) { Onboarding(vm); return }
    androidx.compose.foundation.layout.Box {
    BackHandler(page != null) { page = if (page == Page.SETTINGS) null else Page.SETTINGS }
    when (page) {
        Page.SETTINGS -> SettingsPage(vm, { page = null }, { page = Page.BACKUP }, { page = Page.LICENCES }, { page = Page.CHANGELOG })
        Page.BACKUP -> BackupPage(vm) { page = Page.SETTINGS }
        Page.LICENCES -> LicencesPage(vm) { page = Page.SETTINGS }
        Page.CHANGELOG -> ChangelogPage { page = Page.SETTINGS }
        null -> Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(stringResource(if (tab == Tab.CAPTURE) R.string.app_name else tab.label)) },
                    actions = {
                        IconButton({ page = Page.SETTINGS }) { SymbolIcon(R.drawable.ic_cog, stringResource(R.string.settings)) }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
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
            val modifier = Modifier.padding(padding)
            when (tab) {
                Tab.CAPTURE -> CaptureScreen(vm, modifier)
                Tab.COLLECTION -> CollectionScreen(vm, modifier)
                Tab.PROGRESS -> ProgressScreen(vm, { vm.select(it); tab = Tab.COLLECTION }, modifier)
            }
        }
    }
    Confetti(vm.celebrations, vm.celebrated, vm.celebrationSound) { vm.celebrated = it }
    ReachedDialog(vm)
    WhatsNewDialog(vm) { page = Page.CHANGELOG }
    }
}
