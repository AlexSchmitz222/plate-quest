// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * Every building block of the app on one page, in the current theme, language and font size: the place to see whether
 * things that should look alike do. A tool for checking the design on a phone: the debug build lists it in the settings,
 * any build opens it by typing "#galerie" or "#gallery" into the capture field. Not translated on purpose.
 */
@Composable
internal fun DesignGallery(vm: AtlasViewModel, onBack: () -> Unit) {
    Page(R.string.design_gallery, onBack) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Section("Buttons") {
                PillButton("Primary", {}, kind = PillKind.Primary, icon = R.drawable.ic_check)
                PillButton("Tonal", {}, icon = R.drawable.ic_share_variant_outline)
                PillButton("Danger", {}, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    ToolButton(R.drawable.ic_magnify, "Search", {})
                    ToolButton(R.drawable.ic_filter_variant, "Filter (active)", {}, active = true)
                    ToolButton(R.drawable.ic_share_variant_outline, "Share", {})
                    InfoButton("Info", "The (i) button stays a plain icon and opens this sheet everywhere.")
                }
            }
            Section("Navigation and switch rows") {
                LinkRow(R.drawable.ic_scale_balance, R.string.licences) {}
                var on by remember { mutableStateOf(true) }
                SettingToggle(R.drawable.ic_vibrate, R.string.haptics, on, { on = it }, short = R.string.haptics_short, more = R.string.haptics_hint)
                ProblemRow(R.drawable.ic_bell_off_outline, R.string.car_silent, R.string.car_silent_short) {}
                StateTile("Bayern", io.github.alexschmitz222.platequest.core.Progress(8, 151), 151) {}
                StateTile("Bremen", io.github.alexschmitz222.platequest.core.Progress(2, 2), 2) {}
            }
            Section("Choice groups") {
                var a by remember { mutableStateOf("list") }
                ChoiceGroup(listOf(Choice("list", "List", R.drawable.ic_format_list_bulleted), Choice("map", "Map", R.drawable.ic_map)), a, { a = it })
                var b by remember { mutableStateOf("system") }
                ChoiceGroup(listOf(Choice("system", "System"), Choice("de", "Deutsch"), Choice("en", "English")), b, { b = it })
            }
            Section("Info") {
                InfoChip("+2 bonus", "Bonus", "Special and retired codes count as bonus: they never count towards the total.")
                InfoRow(R.drawable.ic_check_circle, "3 times seen", trailing = { InfoButton("Seen", "How often you saw this code. A long explanation goes behind the (i) button and opens in this sheet.") })
                InfoRow(R.drawable.ic_calendar_outline, "First on 12 Dec 2026 · last on 15 Dec 2026")
                InfoRow(R.drawable.ic_pencil_outline, "Add a note", onClick = {})
            }
            Section("Code badges") {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    CodeBadge("M", true); CodeBadge("KR", false); CodeBadge("MÜL", true); CodeBadge("NRW 5", false)
                }
                CodeBadge("BWL 4", true, large = true)
            }
            Section("Rows") {
                FindRow("M", "München", true, {})
                FindRow("NRW 5", "Nordrhein-Westfalen: Innenministerium (mit Katastrophenschutz)", false, {})
                FindRow("0-300", "Plattform der Vereinten Nationen für raumfahrtgestützte Informationen für Katastrophenmanagement und Notfallmaßnahmen", false, {}, subtitle = "UNOOSA/UN-SPIDER")
                // With a small map: a long name stacks under the badge, and above a font scale of 1.15 the map is left out.
                FindRow("M", "München", true, {}, supporting = { Text("Stadt München") }, thumb = { FlagThumb("DE") })
                FindRow("NRW 5", "Innenministerium (mit Katastrophenschutz)", true, {}, supporting = { Text("vor 5 Minuten") }, thumb = { FlagThumb("DE") })
                // Fits next to the badge in two lines; a word that would be split stacks the name under badge and map.
                FindRow("MÜ", "Mühldorf am Inn / Rosenheim", false, {}, supporting = { Text("Bayern") }, thumb = { FlagThumb("DE") })
                FindRow("TÖL", "Bad Tölz-Wolfratshausen (Wolfratshausen, Bad Tölz)", false, {}, supporting = { Text("Bayern") }, thumb = { FlagThumb("DE") })
                // A country found by the format of a typed plate ("1-ABC-123").
                FindRow("BE", "Belgien", false, {}, supporting = { Text("Ganzes Land: ein Fund") }, thumb = { FlagThumb("BE") })
            }
            Section("Crash report") {
                CrashCard(
                    io.github.alexschmitz222.platequest.core.CrashReport(
                        0, io.github.alexschmitz222.platequest.core.CrashReport.Kind.CRASH, "0.0.0", "Android", listOf("start"),
                        "java.lang.IllegalStateException: example",
                    ),
                )
            }
            Section("Pictures of the guide") {
                val sample = rememberHowToSample(vm)
                HowToStep.entries.forEach { HowToPicture(sample, it, playing = true) }
            }
            Section("Progress") {
                ProgressBar(0f); ProgressBar(0.35f); ProgressBar(1f)
            }
            Section("Spacing ladder (tiny 4, small 8, medium 16, large 24)") {
                listOf("tiny" to Spacing.tiny, "small" to Spacing.small, "medium" to Spacing.medium, "large" to Spacing.large).forEach { (name, size) ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        androidx.compose.foundation.layout.Box(Modifier.width(size).height(Spacing.medium).background(MaterialTheme.colorScheme.primary))
                        Text(name)
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(title, Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}
