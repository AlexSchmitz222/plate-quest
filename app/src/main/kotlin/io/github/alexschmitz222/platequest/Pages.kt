// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.alexschmitz222.platequest

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.platequest.core.Changelog
import io.github.alexschmitz222.platequest.core.ChangelogRelease
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.Source
import io.github.alexschmitz222.platequest.core.SourceVersion
import java.time.ZoneId

/** Page frame with a back arrow. */
@Composable
internal fun Page(
    @StringRes title: Int,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    info: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) = Page(stringResource(title), onBack, snackbar, info, content)

/** The same frame with a title that is not a string resource (the name of a state). */
@Composable
internal fun Page(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    /** The explanation of the page as an (i) button at the top right ([InfoButton]), instead of a loose text on the page. */
    info: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) = Scaffold(
    topBar = {
        TopAppBar(
            title = { Text(title, Modifier.semantics { heading() }) },
            navigationIcon = { ToolButton(R.drawable.ic_arrow_left, stringResource(R.string.back), onBack, Modifier.padding(start = Spacing.small)) },
            actions = { info?.invoke() },
        )
    },
    snackbarHost = { snackbar?.let { SnackbarHost(it) } },
    content = content,
)

@Composable
private fun SectionTitle(@StringRes text: Int) =
    Text(
        stringResource(text),
        Modifier.padding(top = Spacing.medium).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )

@Composable
internal fun LinkRow(@DrawableRes icon: Int, @StringRes title: Int, onClick: () -> Unit) = FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) { m ->
    ListItem(
        modifier = m,
        headlineContent = { Text(stringResource(title)) },
        leadingContent = { SymbolIcon(icon, null) },
        trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) },
        colors = rowColors(),
    )
}

/** Opens the project's GitHub issue page with the versions filled in; the app itself sends nothing. */
@Composable
private fun ReportProblemRow() {
    val context = LocalContext.current
    FilledRow(Modifier.clickable(role = Role.Button) {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        val info = "Plate Quest $version, Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
        context.openLink(UpdateCheck.NEW_ISSUE + "?body=" + android.net.Uri.encode("\n\n---\n$info"))
    }) { m ->
        ListItem(
            modifier = m,
            headlineContent = { Text(stringResource(R.string.report_problem)) },
            supportingContent = { Text(stringResource(R.string.report_problem_short)) },
            leadingContent = { SymbolIcon(R.drawable.ic_bug_outline, null) },
            trailingContent = { SymbolIcon(R.drawable.ic_open_in_new, null) },
            colors = rowColors(),
        )
    }
}

private enum class SettingsGroup(@StringRes val title: Int, @DrawableRes val icon: Int) {
    LOOK(R.string.settings_look, R.drawable.ic_palette),
    COLLECTING(R.string.settings_collecting, R.drawable.ic_flag_outline),
    ONLINE(R.string.settings_online, R.drawable.ic_map_marker_outline),
    EFFECTS(R.string.settings_effects, R.drawable.ic_bell_outline),
    CAR(R.string.settings_car, R.drawable.ic_microphone),
    ABOUT(R.string.settings_about, R.drawable.ic_information_outline),
}

/** "Einstellungen": a short list of groups; each group opens its own page, so none of them is long. */
@Composable
fun SettingsPage(vm: AtlasViewModel, onBack: () -> Unit, onCountries: () -> Unit, onBackup: () -> Unit, onLicences: () -> Unit, onChangelog: () -> Unit, onVoice: () -> Unit, onCrashes: () -> Unit, onGallery: (() -> Unit)? = null) {
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    var group by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<SettingsGroup?>(null) }
    BackHandler(group != null) { group = null }
    val current = group
    Page(current?.title ?: R.string.settings, { if (current == null) onBack() else group = null }) { padding ->
        val motion = rememberMotion()
        AnimatedContent(current, transitionSpec = slideTransition(motion) { g: SettingsGroup? -> g?.ordinal?.plus(1) ?: 0 }, label = "settings") { shown ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(horizontal = Spacing.medium, vertical = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            when (shown) {
                null -> {
                    SettingsGroup.entries.forEach { g -> item { LinkRow(g.icon, g.title) { group = g } } }
                    item { SectionTitle(R.string.feedback_section) }
                    item { ReportProblemRow() }
                    item { LinkRow(R.drawable.ic_bug_outline, R.string.crash_reports, onCrashes) }
                    item { SectionTitle(R.string.introduction) }
            item { PillButton(stringResource(R.string.repeat_welcome), { vm.repeatOnboarding() }, Modifier.fillMaxWidth().padding(vertical = Spacing.small), icon = R.drawable.ic_play_circle_outline) }
            item { SectionTitle(R.string.reset_section) }
            item {
                val activity = androidx.activity.compose.LocalActivity.current
                var confirm by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                PillButton(stringResource(R.string.reset_settings), { confirm = true }, Modifier.fillMaxWidth().padding(vertical = Spacing.small), icon = R.drawable.ic_cog_refresh_outline)
                if (confirm) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text(stringResource(R.string.reset_settings_title)) },
                    text = { Text(stringResource(R.string.reset_settings_text)) },
                    confirmButton = { androidx.compose.material3.TextButton({
                        confirm = false
                        val chosenLanguage = vm.language
                        vm.resetSettings()
                        // Back to the system language: every text has to follow, as in LanguageChoice.
                        if (chosenLanguage != null) activity?.recreate()
                    }) { Text(stringResource(R.string.reset_settings_confirm)) } },
                    dismissButton = { androidx.compose.material3.TextButton({ confirm = false }) { Text(stringResource(R.string.reset_cancel)) } },
                )
            }
            item {
                var confirm by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                PillButton(stringResource(R.string.reset_app), { confirm = true }, Modifier.fillMaxWidth().padding(vertical = Spacing.small), kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
                if (confirm) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirm = false },
                    icon = { SymbolIcon(R.drawable.ic_delete_outline, null, tint = MaterialTheme.colorScheme.error) },
                    title = { Text(stringResource(R.string.reset_title)) },
                    text = { Text(stringResource(R.string.reset_text)) },
                    confirmButton = {
                        androidx.compose.material3.TextButton({ confirm = false; vm.resetApp() }) {
                            Text(stringResource(R.string.reset_confirm), color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = { androidx.compose.material3.TextButton({ confirm = false }) { Text(stringResource(R.string.reset_cancel)) } },
                )
            }
                }
                SettingsGroup.LOOK -> {
                    item { ThemeChoice(vm, Modifier.padding(vertical = Spacing.small)) }
                    item { DynamicColorsToggle(vm) }
                    if (vm.gamification) item { RankIconToggle(vm) }
                    item { SectionTitle(R.string.language_label) }
                    item { LanguageChoice(vm, Modifier.padding(vertical = Spacing.small)) }
                    if (vm.gamification && language == "de") item { FeminineToggle(vm) }
                }
                SettingsGroup.COLLECTING -> {
                    item { LinkRow(R.drawable.ic_earth, R.string.countries_to_collect, onCountries) }
                    item { SectionTitle(R.string.start_country) }
                    item { CountryChoice(vm, Modifier.padding(vertical = Spacing.small)) }
                    item { CountryNamesToggle(vm) }
                    item { TripModeToggle(vm) }
                    item { GamificationToggle(vm) }
                    if (vm.gamification) item { ChillModeToggle(vm) }
                }
                SettingsGroup.ONLINE -> {
                    item { LocationToggle(vm) }
                    item { OnlineMapsToggle(vm) }
                    item { UpdateCheckToggle(vm) }
                    item { UpdateNow(vm) }
                }
                SettingsGroup.EFFECTS -> {
                    if (vm.gamification) {
                        item { ConfettiToggle(vm) }
                        item { CelebrationSoundToggle(vm) }
                    }
                    item { HapticsToggle(vm) }
                    if (vm.gamification) item { VehicleSoundToggle(vm) }
                }
                SettingsGroup.CAR -> {
                    item { VoiceCheckRow(onVoice) }
                    item { CarVoiceToggle(vm) }
                    item { ShowCarMessageButton(vm, Modifier.padding(vertical = Spacing.small), always = true) }
                }
                SettingsGroup.ABOUT -> {
            item { LinkRow(R.drawable.ic_file_arrow_up_down_outline, R.string.import_export, onBackup) }
            item { LinkRow(R.drawable.ic_scale_balance, R.string.licences, onLicences) }
            item { LinkRow(R.drawable.ic_history, R.string.changelog, onChangelog) }
            if (onGallery != null) item { LinkRow(R.drawable.ic_palette_swatch, R.string.design_gallery, onGallery) }
            item {
                val context = LocalContext.current
                FilledRow(Modifier.clickable(role = Role.Button, onClick = { context.openLink(UpdateCheck.REPO) })) { m ->
                    ListItem(
                        modifier = m,
                        headlineContent = { Text(stringResource(R.string.github_link)) },
                        leadingContent = { SymbolIcon(R.drawable.ic_open_in_new, null) },
                        colors = rowColors(),
                    )
                }
            }
            item {
                val context = LocalContext.current
                val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
                var taps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
                val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                Column {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.app_name)) },
                        supportingContent = { Text(stringResource(R.string.version, version)) },
                        leadingContent = { SymbolIcon(R.drawable.ic_information_outline, null) },
                        // A hidden surprise; it is not announced as a button.
                        modifier = Modifier.clickable(role = null) {
                            taps++
                            if (taps >= 5) {
                                taps = 0; vm.startRide()
                                if (vm.haptics) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                vm.earn(io.github.alexschmitz222.platequest.core.Badge.RALLY)
                            }
                        },
                    )
                }
            }
                }
            }
        }
        }
    }
}

/** After an import: a button that unfolds what came in, by country, and what could not be matched. Optional to look at. */
@Composable
fun ImportDetails(vm: AtlasViewModel) {
    val report = vm.importReport ?: return
    var open by androidx.compose.runtime.saveable.rememberSaveable(report) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        PillButton(stringResource(if (open) R.string.import_details_hide else R.string.import_details_show), { open = !open })
        if (open) {
            report.countries.forEach { c ->
                Column {
                    Text(flag(c.code) + " " + c.name + " · " + pluralStringResource(R.plurals.import_details_finds, c.finds, c.finds), style = MaterialTheme.typography.titleSmall)
                    if (c.codes.isNotEmpty()) Text(c.codes.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (report.skipped.isNotEmpty()) {
                Text(stringResource(R.string.import_details_skipped, report.skipped.size), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                Text(report.skipped.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** "Import / Export": the only way data leaves the app, or comes back. */
@Composable
fun BackupPage(vm: AtlasViewModel, onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(vm::exportTo) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importFrom) }
    val notice = vm.notice?.let { noticeText(it) }
    LaunchedEffect(notice) {
        notice?.let { snackbar.showSnackbar(it); vm.dismissNotice() }
    }
    Page(R.string.import_export, onBack, snackbar) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                        SymbolIcon(R.drawable.ic_export, null)
                        Text(stringResource(R.string.export_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(stringResource(R.string.export_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PillButton(stringResource(R.string.export_button), { export.launchSafely(context, "plate-quest-backup.json") }, enabled = !vm.backupBusy)
                }
            }
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                        SymbolIcon(R.drawable.ic_import, null)
                        Text(stringResource(R.string.import_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(stringResource(R.string.import_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PillButton(stringResource(R.string.import_button), { import.launchSafely(context, arrayOf("application/json", "text/plain", "text/csv", "text/comma-separated-values", "application/csv", "application/octet-stream")) }, enabled = !vm.backupBusy)
                    ImportDetails(vm)
                }
            }
        }
    }
}

/** "Neuigkeiten": the changelog of the app, as written in CHANGELOG.md (English). */
/** German has a short summary of its own; every other language gets the full English list. */
fun loadChangelog(context: android.content.Context, language: String): List<ChangelogRelease> =
    runCatching { Changelog.parse(context.assets.open(if (language == "de") "CHANGELOG.de.md" else "CHANGELOG.md").use { it.readBytes().decodeToString() }) }.getOrDefault(emptyList())

/** "2026-12-15" as a date in the language of the app ("15. Dezember 2026"); anything else is shown as it is. */
@Composable
fun releaseDate(date: String?): String? {
    date ?: return null
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return runCatching {
        java.time.LocalDate.parse(date).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG).withLocale(locale))
    }.getOrDefault(date)
}

@Composable
fun ChangelogPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    val releases = remember(language) { loadChangelog(context, language) }
    Page(R.string.changelog, onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            item { Text(stringResource(R.string.changelog_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(releases, key = { it.version }) { r ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(
                            listOfNotNull(r.version, releaseDate(r.date)).joinToString("  ·  "),
                            Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                        )
                        r.sections.forEach { section ->
                            Text(section.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.tiny))
                            section.items.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }
}

/** "Lizenzen": the app's own licences and the source and licence of every data set. */
/** How old the data of a source is, in the app's language; a text that is none of the known phrases is shown as it is. */
@Composable
private fun sourceVersion(source: Source): String? {
    val text = source.version ?: return null
    val version = SourceVersion.parse(text) ?: return text
    val value = version.day?.let { formatDate(it.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()) } ?: version.value
    return when (version.kind) {
        SourceVersion.Kind.RETRIEVED -> stringResource(R.string.source_retrieved, value)
        SourceVersion.Kind.CHECKED -> stringResource(R.string.source_checked, value)
        SourceVersion.Kind.STATUS -> stringResource(R.string.source_status, value)
        SourceVersion.Kind.REVISION -> stringResource(R.string.source_revision, value)
        SourceVersion.Kind.NOT_RECORDED -> stringResource(R.string.source_no_date)
    }
}

/** "Sources and licences" of one find: where its data, its outline and the map come from, and the way to all licences. */
@Composable
fun SourcesPage(vm: AtlasViewModel, country: Country, region: Region, onBack: () -> Unit, onAllLicences: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Page(R.string.sources_title, onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            item { Text(region.code + " · " + region.title, style = MaterialTheme.typography.titleMedium) }
            val sources = country.sourcesOf(region)
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.sources_data), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        if (sources.isEmpty()) Text(stringResource(R.string.no_external_data), style = MaterialTheme.typography.bodyMedium)
                        sources.forEach { source ->
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                                Text(source.name, style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.source_covers, source.covers), style = MaterialTheme.typography.bodySmall, color = muted)
                                Text(listOfNotNull(source.license, sourceVersion(source), source.url).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = muted)
                            }
                        }
                    }
                }
            }
            vm.geo(country)?.let { geo ->
                item {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                            Text(stringResource(R.string.sources_outline), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(country.outline ?: geo.attribution, style = MaterialTheme.typography.bodySmall, color = muted)
                        }
                    }
                }
            }
            if (vm.onlineMaps) item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.online_maps), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.licence_maps), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                }
            }
            item {
                FilledRow(Modifier.clickable(role = Role.Button, onClick = onAllLicences)) { m ->
                    ListItem(
                        modifier = m,
                        headlineContent = { Text(stringResource(R.string.licences_all)) },
                        leadingContent = { SymbolIcon(R.drawable.ic_scale_balance, null) },
                        trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) },
                        colors = rowColors(),
                    )
                }
            }
        }
    }
}

@Composable
fun LicencesPage(vm: AtlasViewModel, onBack: () -> Unit) {
    Page(R.string.licences, onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.licence_app), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            // An extra (Åland) is listed in the card of its parent, under its own name.
            items(vm.packs.filter { it.partOf == null }, key = { it.code }) { main ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    (listOf(main) + vm.packs.filter { it.partOf == main.code }).forEach { pack ->
                        val country = vm.everyCountry.first { it.code == pack.code }
                        Text(flag(pack.code) + "  " + country.name, style = if (pack === main) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
                        // The country's sources, not the pack's: they carry what they are used for in the app language.
                        if (country.sources.isEmpty()) {
                            Text(stringResource(R.string.no_external_data), style = MaterialTheme.typography.bodyMedium)
                        }
                        country.sources.forEach { source ->
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                                Text(source.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    stringResource(R.string.source_covers, source.covers),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    listOfNotNull(source.license, sourceVersion(source), source.url).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(pack.license, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        vm.geo(country)?.let { Text(country.outline ?: it.attribution, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    }
                }
            }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(R.string.online_maps), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.licence_maps), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.licence_icons), Modifier.padding(Spacing.medium), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// The choices below are shared by the settings page and the first-start steps (Onboarding.kt).

/** System, light or dark. */
@Composable
internal fun ThemeChoice(vm: AtlasViewModel, modifier: Modifier = Modifier) = ChoiceGroup(
    listOf(
        Choice(ThemeMode.SYSTEM, stringResource(R.string.theme_system), R.drawable.ic_theme_light_dark),
        Choice(ThemeMode.LIGHT, stringResource(R.string.theme_light), R.drawable.ic_white_balance_sunny),
        Choice(ThemeMode.DARK, stringResource(R.string.theme_dark), R.drawable.ic_weather_night),
    ),
    vm.themeMode, { vm.chooseTheme(it) }, modifier.fillMaxWidth(),
)

/** System language, German or English; the activity is recreated so that every text follows. */
@Composable
internal fun LanguageChoice(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    val activity = androidx.activity.compose.LocalActivity.current
    ChoiceGroup(
        listOf(
            Choice<String?>(null, stringResource(R.string.language_system)),
            Choice("de", stringResource(R.string.language_de)),
            Choice("en", stringResource(R.string.language_en)),
        ),
        vm.language, { code -> if (vm.language != code) { vm.chooseLanguage(code); activity?.recreate() } }, modifier.fillMaxWidth(),
    )
}

/** The home country as chips: flag and name (sorted by name) or flag and code, as chosen; [first] leads the row. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CountryChoice(vm: AtlasViewModel, modifier: Modifier = Modifier, first: String? = null) {
    val names = vm.countryNames
    val countries = remember(vm.countries, names, first) {
        val sorted = if (names) vm.mainCountries.sortedWith(compareBy(java.text.Collator.getInstance()) { it.name }) else vm.mainCountries
        sorted.sortedBy { it.code != first }
    }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        countries.forEach { c ->
            var peek by remember { mutableStateOf(false) }
            FilterChip(vm.defaultCode == c.code, { vm.toggleDefault(c) }, label = { CountryChipLabel(c, names, peek) }, modifier = Modifier.peekOnLongPress { peek = it }.semantics { contentDescription = c.name })
        }
    }
}

/**
 * "Zu sammelnde Länder": one switch per country. A country that is off disappears from the chips, the collection, the
 * progress, the widget and the car; its finds stay saved. The last country that is on cannot be switched off.
 */
@Composable
fun CountriesPage(vm: AtlasViewModel, onBack: () -> Unit) {
    val title = stringResource(R.string.countries_to_collect)
    val collator = remember { java.text.Collator.getInstance() }
    val all = remember(vm.countries, vm.disabledCountries) { vm.switchableCountries.sortedWith { a, b -> collator.compare(a.name, b.name) } }
    val onCount = all.count { vm.isCountryOn(it) }
    Page(title, onBack, info = { InfoButton(title, stringResource(R.string.countries_to_collect_info)) }) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            items(all, key = { it.code }) { country ->
                val on = vm.isCountryOn(country)
                val last = on && onCount == 1
                FilledRow(Modifier.toggleable(on, enabled = !last, role = Role.Switch) { vm.setCountryOn(country, it) }) { m ->
                    ListItem(
                        modifier = m,
                        headlineContent = { Text(country.name) },
                        supportingContent = if (last) { { Text(stringResource(R.string.country_stays_on)) } } else null,
                        leadingContent = { Text(flag(country.code), Modifier.clearAndSetSemantics {}) },
                        trailingContent = { Switch(on, null, enabled = !last) },
                        colors = rowColors(),
                    )
                }
            }
        }
    }
}

/** Country names (Germany) or codes (DE) on the chips. */
@Composable
internal fun CountryNamesToggle(vm: AtlasViewModel, compact: Boolean = false) =
    SettingToggle(R.drawable.ic_format_letter_case, R.string.country_names, vm.countryNames, vm::chooseCountryNames, R.string.country_names_short, R.string.country_names_hint, compact = compact)

@Composable
internal fun DynamicColorsToggle(vm: AtlasViewModel, compact: Boolean = false) {
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SettingToggle(
        R.drawable.ic_palette_swatch, R.string.dynamic_colors, vm.dynamicColors && supported, vm::chooseDynamicColors,
        short = if (supported) R.string.dynamic_colors_hint else R.string.dynamic_unsupported, enabled = supported, compact = compact && supported,
    )
}

/** Turning it on asks for the approximate location permission first. */
@Composable
internal fun LocationToggle(vm: AtlasViewModel, compact: Boolean = false) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.chooseRememberLocation(granted)
    }
    val onLocation = { on: Boolean ->
        if (!on) vm.chooseRememberLocation(false)
        else if (LocationHelper.hasPermission(context)) vm.chooseRememberLocation(true)
        else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    SettingToggle(R.drawable.ic_map_marker_outline, R.string.remember_location, vm.rememberLocation, onLocation, R.string.remember_location_short, R.string.remember_location_hint, compact = compact)
}

@Composable
internal fun OnlineMapsToggle(vm: AtlasViewModel, compact: Boolean = false) =
    SettingToggle(R.drawable.ic_map, R.string.online_maps, vm.onlineMaps, { vm.chooseOnlineMaps(it) }, R.string.online_maps_short, R.string.online_maps_hint, compact = compact)

@Composable
internal fun FeminineToggle(vm: AtlasViewModel) =
    SettingToggle(R.drawable.ic_gender_female, R.string.feminine, vm.feminine, { vm.chooseFeminine(it) }, R.string.feminine_short, R.string.feminine_hint)

@Composable
internal fun VoiceCheckRow(onOpen: () -> Unit) {
    FilledRow(Modifier.clickable(role = Role.Button, onClick = onOpen)) { m ->
        ListItem(
            modifier = m,
            headlineContent = { Text(stringResource(R.string.voice_help_title)) },
            supportingContent = { Text(stringResource(R.string.voice_try_title) + " · " + stringResource(R.string.voice_log_title)) },
            leadingContent = { SymbolIcon(R.drawable.ic_microphone, null) },
            trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) },
            colors = rowColors(),
        )
    }
}

@Composable
internal fun GamificationToggle(vm: AtlasViewModel) =
    SettingToggle(R.drawable.ic_gamepad_variant_outline, R.string.gamification, vm.gamification, { vm.chooseGamification(it) }, R.string.gamification_short, R.string.gamification_hint)

@Composable
internal fun ConfettiToggle(vm: AtlasViewModel) =
    SettingToggle(R.drawable.ic_party_popper, R.string.confetti, vm.confetti, { vm.chooseConfetti(it) }, R.string.confetti_short, R.string.confetti_hint)

@Composable
internal fun HapticsToggle(vm: AtlasViewModel) =
    SettingToggle(R.drawable.ic_vibrate, R.string.haptics, vm.haptics, { vm.chooseHaptics(it) }, R.string.haptics_short, R.string.haptics_hint)

@Composable
internal fun CelebrationSoundToggle(vm: AtlasViewModel) =
    SettingToggle(R.drawable.ic_music_note_outline, R.string.celebration_sound, vm.celebrationSound, { vm.chooseCelebrationSound(it) }, R.string.celebration_sound_short, R.string.celebration_sound_hint)

@Composable
internal fun VehicleSoundToggle(vm: AtlasViewModel) =
    SettingToggle(R.drawable.ic_car_side, R.string.vehicle_sound, vm.vehicleSound, { vm.chooseVehicleSound(it) }, R.string.vehicle_sound_short, R.string.vehicle_sound_hint)

@Composable
internal fun ChillModeToggle(vm: AtlasViewModel, compact: Boolean = false) =
    SettingToggle(R.drawable.ic_fire, R.string.chill_mode, !vm.chillMode, { vm.chooseChillMode(!it) }, R.string.chill_mode_short, R.string.chill_mode_hint, compact = compact)

@Composable
internal fun RankIconToggle(vm: AtlasViewModel, compact: Boolean = false) =
    SettingToggle(R.drawable.ic_medal_outline, R.string.rank_icon, vm.rankIcon, { vm.chooseRankIcon(it) }, R.string.rank_icon_short, formRes(R.string.rank_icon_hint, R.string.rank_icon_hint_f), compact = compact)

@Composable
internal fun TripModeToggle(vm: AtlasViewModel, compact: Boolean = false) =
    SettingToggle(R.drawable.ic_bag_suitcase_outline, R.string.trip_mode, vm.tripMode, { vm.chooseTripMode(it) }, R.string.trip_mode_short, R.string.trip_mode_hint, compact = compact)

/** "Check for updates now": asks GitHub at once and says what it found; an update is only linked, never installed. */
@Composable
internal fun UpdateNow(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val status = vm.updateStatus
    androidx.compose.foundation.layout.Column(modifier.softSize().padding(vertical = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        PillButton(stringResource(R.string.update_now), { vm.checkUpdateNow() }, icon = R.drawable.ic_update, enabled = status != AtlasViewModel.UpdateStatus.Checking)
        val message = when (status) {
            AtlasViewModel.UpdateStatus.None -> null
            AtlasViewModel.UpdateStatus.Checking -> stringResource(R.string.update_checking)
            AtlasViewModel.UpdateStatus.UpToDate -> stringResource(R.string.update_up_to_date)
            AtlasViewModel.UpdateStatus.Failed -> stringResource(R.string.update_failed)
            is AtlasViewModel.UpdateStatus.Newer -> stringResource(R.string.update_available, status.version.removePrefix("v"))
        }
        if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        Reveal(status is AtlasViewModel.UpdateStatus.Newer) {
            PillButton(stringResource(R.string.update_open), { context.openLink(UpdateCheck.RELEASES_PAGE) })
        }
    }
}

@Composable
internal fun UpdateCheckToggle(vm: AtlasViewModel, compact: Boolean = false) =
    SettingToggle(R.drawable.ic_update, R.string.update_check, vm.updateCheck, { vm.chooseUpdateCheck(it) }, R.string.update_check_short, R.string.update_check_hint, compact = compact)

/** True while Android Auto projects to a car; asked again every few seconds while the page is shown. */
@Composable
private fun rememberCarConnected(): Boolean {
    val context = LocalContext.current
    val connected = androidx.compose.runtime.produceState(CarVoice.projectionActive(context)) {
        while (true) { value = CarVoice.projectionActive(context); kotlinx.coroutines.delay(3000) }
    }
    return connected.value
}

/**
 * A big button that puts the Android Auto voice message on screen right now; only there while the feature is on.
 * On the capture page ([always] false) it only shows while a car is connected; in the settings it is always there,
 * with a note when no car is connected.
 */
@Composable
internal fun ShowCarMessageButton(vm: AtlasViewModel, modifier: Modifier = Modifier, always: Boolean = false) {
    val connected = rememberCarConnected()
    // Turning it on again posts the message, and asks for the notification permission if Android took it away.
    val show = rememberCarVoiceSwitch(vm)
    Reveal(vm.carVoice && (always || connected), modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillButton(stringResource(R.string.car_show_now), { show(true) }, Modifier.weight(1f), icon = R.drawable.ic_message_text_outline)
            if (!connected) InfoButton(stringResource(R.string.car_show_now), stringResource(R.string.car_show_now_hint))
        }
    }
}

/** The switch logic shared by the toggle and the buttons: turning on asks for the notification permission when it is missing. */
@Composable
internal fun rememberCarVoiceSwitch(vm: AtlasViewModel): (Boolean) -> Unit {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> vm.chooseCarVoice(granted) }
    return { on: Boolean ->
        if (!on) vm.chooseCarVoice(false)
        else if (CarVoice.canNotify(context)) vm.chooseCarVoice(true)
        else permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Turning it on asks for the notification permission first (Android 13 and newer). */
@Composable
internal fun CarVoiceToggle(vm: AtlasViewModel, compact: Boolean = false) {
    val onCarVoice = rememberCarVoiceSwitch(vm)
    SettingToggle(R.drawable.ic_message_text_outline, R.string.car_voice, vm.carVoice, onCarVoice, R.string.car_voice_short, R.string.car_voice_hint, compact = compact)
}

/** The text of a [Notice], in the app language. */
@Composable
fun noticeText(n: Notice): String {
    val first = if (n.count != null) pluralStringResource(n.res, n.count, *n.args) else stringResource(n.res, *n.args)
    return n.then?.let { first + " " + noticeText(it) } ?: first
}
