// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.alexschmitz222.platequest.core.Achievement
import io.github.alexschmitz222.platequest.core.AchievementKind
import io.github.alexschmitz222.platequest.core.Achievements
import io.github.alexschmitz222.platequest.core.CollectionGoal
import io.github.alexschmitz222.platequest.core.CollectionGoals
import io.github.alexschmitz222.platequest.core.GoalKind
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Stats

/** "Fortschritt": how far along each country is. A tap on a country opens its collection. */
@Composable
fun ProgressScreen(vm: AtlasViewModel, onOpen: (Country) -> Unit, modifier: Modifier = Modifier) {
    val progress = vm.countries.associateWith { vm.atlas.progress(it) }
    val found = progress.values.sumOf { it.found }
    val total = progress.values.sumOf { it.total }
    val stats = remember(vm.atlas, vm.countries, vm.defaultCode) { Achievements.stats(vm.atlas, vm.countries, System.currentTimeMillis(), vm.defaultCode) }
    val goals = remember(stats) { Achievements.all(stats) }
    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { if (total == 0) 0f else found.toFloat() / total },
                            Modifier.size(96.dp), strokeWidth = 10.dp,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                        )
                        Text(
                            "%.1f%%".format(LocalConfiguration.current.locales[0], if (total == 0) 0.0 else found * 100.0 / total),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(found.toString(), style = MaterialTheme.typography.displayMedium)
                        Text(stringResource(R.string.overall, total), style = MaterialTheme.typography.bodyLarge)
                    }
                    val context = LocalContext.current
                    val shareTitle = stringResource(R.string.share_progress)
                    androidx.compose.material3.FilledTonalIconButton({
                        val lines = vm.countries.map { c -> progress.getValue(c).let { ShareImage.CountryLine(flag(c.code), c.name, it.found, it.total) } }
                        ShareImage.shareProgress(
                            context, ShareImage.renderOverall(lines, "${stats.countries} ${context.getString(R.string.stat_countries)} · ${stats.sightings} ${context.getString(R.string.stat_sightings)}", reachedTitles(context, goals)),
                            "plate-quest-progress", shareTitle,
                        )
                    }) { SymbolIcon(R.drawable.ic_share_variant_outline, shareTitle) }
                }
            }
        }
        item { StatsRow(stats) }
        items(vm.countries, key = { it.code }) { country ->
            val p = progress.getValue(country)
            ElevatedCard(Modifier.fillMaxWidth().clickable { onOpen(country) }, shape = MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(flag(country.code), style = MaterialTheme.typography.headlineMedium)
                        Text(country.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.progress_format, p.found, p.total), style = MaterialTheme.typography.titleMedium)
                    }
                    LinearProgressIndicator(
                        progress = { p.fraction.toFloat() },
                        Modifier.fillMaxWidth().height(8.dp),
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                    if (p.bonus > 0) SuggestionChip(onClick = {}, label = { Text(stringResource(R.string.bonus_format, p.bonus)) })
                }
            }
        }
        item { AchievementsCard(goals) }
        item { CollectionGoalsCard(vm) }
    }
}

@Composable
private fun StatsRow(stats: Stats) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stats.countries.toString(), stringResource(R.string.stat_countries), Modifier.weight(1f))
            StatTile(stats.sightings.toString(), stringResource(R.string.stat_sightings), Modifier.weight(1f))
            StatTile(stats.lastWeek.toString(), stringResource(R.string.stat_week), Modifier.weight(1f))
        }
        stats.mostSeen?.let { s ->
            Text(
                stringResource(R.string.most_seen, s.regionCode ?: s.countryCode, s.count),
                Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        modifier, shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun AchievementsCard(goals: List<Achievement>) {
    val context = LocalContext.current
    val unlocked = goals.count { it.unlocked }
    ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SymbolIcon(R.drawable.ic_medal_outline, null)
                Text(stringResource(R.string.achievements), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.progress_format, unlocked, goals.size), style = MaterialTheme.typography.titleMedium)
            }
            var showAll by rememberSaveable { mutableStateOf(false) }
            // Collapsed: the next open goal of every kind; expanded: all, finished ones first.
            val shown = if (showAll) goals.sortedByDescending { it.unlocked }
            else goals.groupBy { it.kind }.values.mapNotNull { list -> list.firstOrNull { !it.unlocked } ?: list.last() }
            shown.forEach { g ->
                val title = achievementTitle(context, g.kind, g.target)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SymbolIcon(
                        if (g.unlocked) R.drawable.ic_check_circle else R.drawable.ic_medal_outline, null,
                        tint = if (g.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.bodyLarge)
                        if (!g.unlocked) AnimatedBar(g.fraction, Modifier.fillMaxWidth().height(6.dp))
                    }
                    if (!g.unlocked) Text("${g.current}/${g.target}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            androidx.compose.material3.OutlinedButton({ showAll = !showAll }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(if (showAll) R.string.show_less else R.string.show_all))
            }
        }
    }
}

internal fun achievementTitle(context: android.content.Context, kind: AchievementKind, target: Int): String =
    context.resources.getQuantityString(kind.titleRes(), target, target)

internal fun goalTitle(context: android.content.Context, kind: GoalKind, state: String?, countryCode: String): String = when (kind) {
    GoalKind.STATE -> context.getString(R.string.goal_state, state.orEmpty(), countryCode)
    GoalKind.SHORT_CODES -> context.getString(R.string.goal_short_codes, countryCode)
}

internal fun AchievementKind.titleRes(): Int = when (this) {
    AchievementKind.FOUND -> R.plurals.goal_found
    AchievementKind.COUNTRIES -> R.plurals.goal_countries
    AchievementKind.COMPLETED_COUNTRIES -> R.plurals.goal_completed_countries
    AchievementKind.COMPLETED_STATES -> R.plurals.goal_completed_states
    AchievementKind.BONUS -> R.plurals.goal_bonus
    AchievementKind.SIGHTINGS -> R.plurals.goal_sightings
    AchievementKind.FIRST_ABROAD -> R.plurals.goal_first_abroad
    AchievementKind.FIRST_PLACE -> R.plurals.goal_first_place
    AchievementKind.SEEN_AGAIN -> R.plurals.goal_seen_again
}

/** Titles of the highest goal reached in each kind, at most four, for the share pictures. */
internal fun reachedTitles(context: android.content.Context, goals: List<Achievement>): List<String> =
    goals.filter { it.unlocked }.groupBy { it.kind }.values.map { it.last() }
        .sortedByDescending { it.target }.take(4)
        .map { context.resources.getQuantityString(it.kind.titleRes(), it.target, it.target) }

/** Named goals: a state or the one-character codes of a country; the unfinished ones closest to done come first. */
@Composable
private fun CollectionGoalsCard(vm: AtlasViewModel) {
    val all = remember(vm.atlas, vm.countries) { CollectionGoals.all(vm.atlas, vm.countries) }
    if (all.isEmpty()) return
    val done = all.count { it.complete }
    var showAll by rememberSaveable { mutableStateOf(false) }
    // Collapsed: the unfinished goals that are started, closest to done first; expanded: every goal, finished ones first.
    val shown = if (showAll) all.sortedWith(compareByDescending<CollectionGoal> { it.complete }.thenByDescending { it.fraction })
    else all.filter { !it.complete && it.found > 0 }.sortedByDescending { it.fraction }.take(5)
    val context = LocalContext.current
    ElevatedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SymbolIcon(R.drawable.ic_medal_outline, null)
                Text(stringResource(R.string.collection_goals), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.progress_format, done, all.size), style = MaterialTheme.typography.titleMedium)
            }
            if (shown.isEmpty()) Text(stringResource(R.string.collection_goals_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            shown.forEach { g ->
                val title = goalTitle(context, g.kind, g.state, g.country.code)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (g.complete) SymbolIcon(R.drawable.ic_check_circle, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row {
                            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            if (!g.complete) Text("${g.found}/${g.total}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!g.complete) AnimatedBar(g.fraction, Modifier.fillMaxWidth().height(6.dp))
                    }
                }
            }
            androidx.compose.material3.OutlinedButton({ showAll = !showAll }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(if (showAll) R.string.show_less else R.string.show_all_goals))
            }
        }
    }
}

/** A progress bar that glides to its value instead of jumping. */
@Composable
internal fun AnimatedBar(fraction: Float, modifier: Modifier) {
    val shown by animateFloatAsState(fraction, label = "bar")
    LinearProgressIndicator(progress = { shown }, modifier, gapSize = 0.dp, drawStopIndicator = {})
}
