// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.alexschmitz222.platequest

import androidx.compose.animation.AnimatedContent
import android.app.Activity
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.platequest.core.Changelog
import io.github.alexschmitz222.platequest.core.ChangelogRelease
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** Page frame with a back arrow. */
@Composable
internal fun Page(
    @StringRes title: Int,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit,
) = Scaffold(
    topBar = {
        TopAppBar(
            title = { Text(stringResource(title)) },
            navigationIcon = { IconButton(onBack) { SymbolIcon(R.drawable.ic_arrow_left, stringResource(R.string.back)) } },
        )
    },
    snackbarHost = { snackbar?.let { SnackbarHost(it) } },
    content = content,
)

@Composable
private fun SectionTitle(@StringRes text: Int) =
    Text(
        stringResource(text),
        Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )

/** A row that does something at once or asks first; a destructive one is drawn in the error colour. */
@Composable
private fun ActionRow(@DrawableRes icon: Int, @StringRes title: Int, destructive: Boolean = false, onClick: () -> Unit) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified
    ListItem(
        headlineContent = { Text(stringResource(title), color = tint) },
        leadingContent = { SymbolIcon(icon, null, tint = if (destructive) tint else androidx.compose.material3.LocalContentColor.current) },
        colors = rowColors(),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun LinkRow(@DrawableRes icon: Int, @StringRes title: Int, onClick: () -> Unit) = ListItem(
    headlineContent = { Text(stringResource(title)) },
    leadingContent = { SymbolIcon(icon, null) },
    trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) },
    modifier = Modifier.clickable(onClick = onClick),
)

/** Opens the project's GitHub issue page with the versions filled in; the app itself sends nothing. */
@Composable
private fun ReportProblemRow() {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val context = LocalContext.current
    ListItem(
        headlineContent = { Text(stringResource(R.string.report_problem)) },
        supportingContent = { Text(stringResource(R.string.report_problem_note)) },
        leadingContent = { SymbolIcon(R.drawable.ic_bug_outline, null) },
        trailingContent = { SymbolIcon(R.drawable.ic_open_in_new, null) },
        modifier = Modifier.clickable {
            val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            val info = "Plate Quest $version, Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
            uriHandler.openUri(UpdateCheck.NEW_ISSUE + "?body=" + android.net.Uri.encode("\n\n---\n$info"))
        },
    )
}

private enum class SettingsGroup(@StringRes val title: Int, @DrawableRes val icon: Int) {
    LOOK(R.string.settings_look, R.drawable.ic_palette),
    COLLECTING(R.string.settings_collecting, R.drawable.ic_flag_outline),
    ONLINE(R.string.settings_online, R.drawable.ic_map_marker_outline),
    EFFECTS(R.string.settings_effects, R.drawable.ic_bell_outline),
    CAR(R.string.settings_car, R.drawable.ic_car),
    ABOUT(R.string.settings_about, R.drawable.ic_information_outline),
}

/** "Einstellungen": a short list of groups; each group opens its own page, so none of them is long. */
@Composable
fun SettingsPage(vm: AtlasViewModel, onBack: () -> Unit, onBackup: () -> Unit, onLicences: () -> Unit, onChangelog: () -> Unit, onVoice: () -> Unit) {
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    var group by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<SettingsGroup?>(null) }
    BackHandler(group != null) { group = null }
    val current = group
    Page(current?.title ?: R.string.settings, { if (current == null) onBack() else group = null }) { padding ->
        val motion = rememberMotion()
        AnimatedContent(current, transitionSpec = slideTransition(motion) { g: SettingsGroup? -> g?.ordinal?.plus(1) ?: 0 }, label = "settings") { shown ->
        LazyColumn(Modifier.padding(padding)) {
            when (shown) {
                null -> {
                    SettingsGroup.entries.forEach { g -> item { LinkRow(g.icon, g.title) { group = g } } }
                    item { SectionTitle(R.string.feedback_section) }
                    item { ReportProblemRow() }
                    item { SectionTitle(R.string.introduction) }
            item {
                ActionRow(R.drawable.ic_play_circle_outline, R.string.repeat_welcome) { vm.repeatOnboarding() }
            }
            item { SectionTitle(R.string.reset_section) }
            item {
                var confirm by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                ActionRow(R.drawable.ic_cog_refresh_outline, R.string.reset_settings) { confirm = true }
                if (confirm) androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirm = false },
                    title = { Text(stringResource(R.string.reset_settings_title)) },
                    text = { Text(stringResource(R.string.reset_settings_text)) },
                    confirmButton = { androidx.compose.material3.TextButton({ confirm = false; vm.resetSettings() }) { Text(stringResource(R.string.reset_settings_confirm)) } },
                    dismissButton = { androidx.compose.material3.TextButton({ confirm = false }) { Text(stringResource(R.string.reset_cancel)) } },
                )
            }
            item {
                var confirm by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                ActionRow(R.drawable.ic_delete_outline, R.string.reset_app, destructive = true) { confirm = true }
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
                    item { ThemeChoice(vm, Modifier.padding(horizontal = 16.dp)) }
                    item { DynamicColorsToggle(vm) }
                    if (vm.gamification) item { RankIconToggle(vm) }
                    item { SectionTitle(R.string.language_label) }
                    item { LanguageChoice(vm, Modifier.padding(horizontal = 16.dp)) }
                }
                SettingsGroup.COLLECTING -> {
                    item { SectionTitle(R.string.start_country) }
                    item { CountryChoice(vm, Modifier.padding(horizontal = 16.dp)) }
                    item { CountryNamesToggle(vm) }
                    item { TripModeToggle(vm) }
                    item { GamificationToggle(vm) }
                    if (vm.gamification && language == "de") item { FeminineToggle(vm) }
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
                    item { ShowCarMessageButton(vm, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), always = true) }
                }
                SettingsGroup.ABOUT -> {
            item { LinkRow(R.drawable.ic_file_arrow_up_down_outline, R.string.import_export, onBackup) }
            item { LinkRow(R.drawable.ic_scale_balance, R.string.licences, onLicences) }
            item { LinkRow(R.drawable.ic_history, R.string.changelog, onChangelog) }
            item {
                val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                ListItem(
                    headlineContent = { Text(stringResource(R.string.github_link)) },
                    leadingContent = { SymbolIcon(R.drawable.ic_open_in_new, null) },
                    modifier = Modifier.clickable { uriHandler.openUri(UpdateCheck.REPO) },
                )
            }
            item {
                val context = LocalContext.current
                val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
                var taps by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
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
    var open by remember(report) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton({ open = !open }) { Text(stringResource(if (open) R.string.import_details_hide else R.string.import_details_show)) }
        if (open) {
            report.countries.forEach { c ->
                Column {
                    Text(flag(c.code) + " " + c.name + " · " + stringResource(R.string.import_details_finds, c.finds), style = MaterialTheme.typography.titleSmall)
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
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(vm::exportTo) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(vm::importFrom) }
    val notice = vm.notice?.let { stringResource(it.res, *it.args) }
    LaunchedEffect(notice) {
        notice?.let { snackbar.showSnackbar(it); vm.dismissNotice() }
    }
    Page(R.string.import_export, onBack, snackbar) { padding ->
        Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SymbolIcon(R.drawable.ic_export, null)
                        Text(stringResource(R.string.export_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(stringResource(R.string.export_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalButton({ export.launch("plate-quest-backup.json") }) { Text(stringResource(R.string.export_button)) }
                }
            }
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SymbolIcon(R.drawable.ic_import, null)
                        Text(stringResource(R.string.import_title), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(stringResource(R.string.import_text), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalButton({ import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                        Text(stringResource(R.string.import_button))
                    }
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
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(stringResource(R.string.changelog_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(releases, key = { it.version }) { r ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            listOfNotNull(r.version, releaseDate(r.date)).joinToString("  ·  "),
                            Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                        )
                        r.sections.forEach { section ->
                            Text(section.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                            section.items.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }
}

/** "Lizenzen": the app's own licences and the source and licence of every data set. */
@Composable
fun LicencesPage(vm: AtlasViewModel, onBack: () -> Unit) {
    Page(R.string.licences, onBack) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.licence_app), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            // An extra (Åland) is listed in the card of its parent, under its own name.
            items(vm.packs.filter { it.partOf == null }, key = { it.code }) { main ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf(main) + vm.packs.filter { it.partOf == main.code }).forEach { pack ->
                        val country = vm.countries.first { it.code == pack.code }
                        Text(flag(pack.code) + "  " + country.name, style = if (pack === main) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
                        if (pack.sources.isEmpty()) {
                            Text(stringResource(R.string.no_external_data), style = MaterialTheme.typography.bodyMedium)
                        }
                        pack.sources.forEach { source ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(source.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    stringResource(R.string.source_covers, source.covers),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    listOfNotNull(source.license, source.version, source.url).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(pack.license, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        vm.geo(country)?.let { Text(it.attribution, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    }
                }
            }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.online_maps), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.licence_maps), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.licence_icons), Modifier.padding(20.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// The choices below are shared by the settings page and the first-start steps (Onboarding.kt).

/** System, light or dark. */
@Composable
internal fun ThemeChoice(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    val modes = listOf(
        ThemeMode.SYSTEM to R.string.theme_system,
        ThemeMode.LIGHT to R.string.theme_light,
        ThemeMode.DARK to R.string.theme_dark,
    )
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        modes.forEachIndexed { i, (mode, label) ->
            SegmentedButton(
                selected = vm.themeMode == mode,
                onClick = { vm.chooseTheme(mode) },
                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
            ) { Text(stringResource(label)) }
        }
    }
}

/** System language, German or English; the activity is recreated so that every text follows. */
@Composable
internal fun LanguageChoice(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    val activity = androidx.activity.compose.LocalActivity.current
    val options = listOf<Pair<String?, Int>>(null to R.string.language_system, "de" to R.string.language_de, "en" to R.string.language_en)
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (code, label) ->
            SegmentedButton(
                selected = vm.language == code,
                onClick = { if (vm.language != code) { vm.chooseLanguage(code); activity?.recreate() } },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(stringResource(label)) }
        }
    }
}

/** The home country as chips: flag and name (sorted by name) or flag and code, as chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CountryChoice(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    val names = vm.countryNames
    val countries = if (names) remember(vm.countries) { vm.mainCountries.sortedWith(compareBy(java.text.Collator.getInstance()) { it.name }) } else vm.mainCountries
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        countries.forEach { c ->
            var peek by remember { mutableStateOf(false) }
            FilterChip(vm.defaultCode == c.code, { vm.toggleDefault(c) }, label = { CountryChipLabel(c, names, peek) }, modifier = Modifier.peekOnLongPress { peek = it })
        }
    }
}

/** Country names (Germany) or codes (DE) on the chips. */
@Composable
internal fun CountryNamesToggle(vm: AtlasViewModel, compact: Boolean = false) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.country_names)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.country_names_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_format_letter_case, null) },
        trailingContent = { Switch(vm.countryNames, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.countryNames, role = Role.Switch, onValueChange = vm::chooseCountryNames),
    )
}

@Composable
internal fun DynamicColorsToggle(vm: AtlasViewModel, compact: Boolean = false) {
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ListItem(
        headlineContent = { Text(stringResource(R.string.dynamic_colors)) },
        supportingContent = if (compact && supported) null else { { Text(stringResource(if (supported) R.string.dynamic_colors_hint else R.string.dynamic_unsupported)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_palette_swatch, null) },
        trailingContent = { Switch(vm.dynamicColors && supported, null, enabled = supported) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.dynamicColors && supported, enabled = supported, role = Role.Switch, onValueChange = vm::chooseDynamicColors),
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
    ListItem(
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.rememberLocation, role = Role.Switch, onValueChange = onLocation),
        headlineContent = { Text(stringResource(R.string.remember_location)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.remember_location_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_map_marker_outline, null) },
        trailingContent = { Switch(vm.rememberLocation, null) },
    )
}

@Composable
internal fun OnlineMapsToggle(vm: AtlasViewModel, compact: Boolean = false) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.online_maps)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.online_maps_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_map, null) },
        trailingContent = { Switch(vm.onlineMaps, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.onlineMaps, role = Role.Switch, onValueChange = { vm.chooseOnlineMaps(it) }),
    )
}

@Composable
internal fun FeminineToggle(vm: AtlasViewModel) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.feminine)) },
        supportingContent = { Text(stringResource(R.string.feminine_hint)) },
        trailingContent = { Switch(vm.feminine, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.feminine, role = Role.Switch, onValueChange = { vm.chooseFeminine(it) }),
    )
}

@Composable
internal fun VoiceCheckRow(onOpen: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.voice_title)) },
        supportingContent = { Text(stringResource(R.string.voice_help_title) + " · " + stringResource(R.string.voice_log_title)) },
        leadingContent = { SymbolIcon(R.drawable.ic_microphone, null) },
        modifier = Modifier.clickable(onClick = onOpen),
    )
}

@Composable
internal fun GamificationToggle(vm: AtlasViewModel) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.gamification)) },
        supportingContent = { Text(stringResource(R.string.gamification_hint)) },
        leadingContent = { SymbolIcon(R.drawable.ic_gamepad_variant_outline, null) },
        trailingContent = { Switch(vm.gamification, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.gamification, role = Role.Switch, onValueChange = { vm.chooseGamification(it) }),
    )
}

@Composable
internal fun ConfettiToggle(vm: AtlasViewModel) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.confetti)) },
        supportingContent = { Text(stringResource(R.string.confetti_hint)) },
        leadingContent = { SymbolIcon(R.drawable.ic_party_popper, null) },
        trailingContent = { Switch(vm.confetti, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.confetti, role = Role.Switch, onValueChange = { vm.chooseConfetti(it) }),
    )
}

@Composable
internal fun HapticsToggle(vm: AtlasViewModel) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.haptics)) },
        supportingContent = { Text(stringResource(R.string.haptics_hint)) },
        leadingContent = { SymbolIcon(R.drawable.ic_vibrate, null) },
        trailingContent = { Switch(vm.haptics, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.haptics, role = Role.Switch, onValueChange = { vm.chooseHaptics(it) }),
    )
}

@Composable
internal fun CelebrationSoundToggle(vm: AtlasViewModel) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.celebration_sound)) },
        supportingContent = { Text(stringResource(R.string.celebration_sound_hint)) },
        leadingContent = { SymbolIcon(R.drawable.ic_music_note_outline, null) },
        trailingContent = { Switch(vm.celebrationSound, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.celebrationSound, role = Role.Switch, onValueChange = { vm.chooseCelebrationSound(it) }),
    )
}

@Composable
internal fun VehicleSoundToggle(vm: AtlasViewModel) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.vehicle_sound)) },
        supportingContent = { Text(stringResource(R.string.vehicle_sound_hint)) },
        leadingContent = { SymbolIcon(R.drawable.ic_car_side, null) },
        trailingContent = { Switch(vm.vehicleSound, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.vehicleSound, role = Role.Switch, onValueChange = { vm.chooseVehicleSound(it) }),
    )
}

@Composable
internal fun ChillModeToggle(vm: AtlasViewModel, compact: Boolean = false) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.chill_mode)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.chill_mode_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_fire, null) },
        trailingContent = { Switch(!vm.chillMode, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(!vm.chillMode, role = Role.Switch, onValueChange = { vm.chooseChillMode(!it) }),
    )
}

@Composable
internal fun RankIconToggle(vm: AtlasViewModel, compact: Boolean = false) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.rank_icon)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.rank_icon_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_medal_outline, null) },
        trailingContent = { Switch(vm.rankIcon, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.rankIcon, role = Role.Switch, onValueChange = { vm.chooseRankIcon(it) }),
    )
}

@Composable
internal fun TripModeToggle(vm: AtlasViewModel, compact: Boolean = false) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.trip_mode)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.trip_mode_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_bag_suitcase_outline, null) },
        trailingContent = { Switch(vm.tripMode, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.tripMode, role = Role.Switch, onValueChange = { vm.chooseTripMode(it) }),
    )
}

/** "Check for updates now": asks GitHub at once and says what it found; an update is only linked, never installed. */
@Composable
internal fun UpdateNow(vm: AtlasViewModel, modifier: Modifier = Modifier) {
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val status = vm.updateStatus
    androidx.compose.foundation.layout.Column(modifier.softSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton({ vm.checkUpdateNow() }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = status != AtlasViewModel.UpdateStatus.Checking) {
            SymbolIcon(R.drawable.ic_update, null, size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.update_now))
        }
        val message = when (status) {
            AtlasViewModel.UpdateStatus.None -> null
            AtlasViewModel.UpdateStatus.Checking -> stringResource(R.string.update_checking)
            AtlasViewModel.UpdateStatus.UpToDate -> stringResource(R.string.update_up_to_date)
            AtlasViewModel.UpdateStatus.Failed -> stringResource(R.string.update_failed)
            is AtlasViewModel.UpdateStatus.Newer -> stringResource(R.string.update_available, status.version.removePrefix("v"))
        }
        if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        Reveal(status is AtlasViewModel.UpdateStatus.Newer) {
            androidx.compose.material3.TextButton({ uriHandler.openUri(UpdateCheck.RELEASES_PAGE) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.update_open))
            }
        }
    }
}

@Composable
internal fun UpdateCheckToggle(vm: AtlasViewModel, compact: Boolean = false) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.update_check)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.update_check_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_update, null) },
        trailingContent = { Switch(vm.updateCheck, null) },
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.updateCheck, role = Role.Switch, onValueChange = { vm.chooseUpdateCheck(it) }),
    )
}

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
    Reveal(vm.carVoice && (always || connected), modifier) {
        Column {
            androidx.compose.material3.FilledTonalButton({ vm.showCarMessage() }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                SymbolIcon(R.drawable.ic_message_text_outline, null, size = 20.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.car_show_now))
            }
            if (!connected) Text(
                stringResource(R.string.car_show_now_hint), Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    ListItem(
        colors = rowColors(),
        modifier = Modifier.toggleable(vm.carVoice, role = Role.Switch, onValueChange = onCarVoice),
        headlineContent = { Text(stringResource(R.string.car_voice)) },
        supportingContent = if (compact) null else { { Text(stringResource(R.string.car_voice_hint)) } },
        leadingContent = { SymbolIcon(R.drawable.ic_message_text_outline, null) },
        trailingContent = { Switch(vm.carVoice, null) },
    )
}
