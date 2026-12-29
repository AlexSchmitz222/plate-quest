// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import io.github.alexschmitz222.platequest.core.Ranks
import io.github.alexschmitz222.platequest.core.CollectionGoal
import io.github.alexschmitz222.platequest.core.CollectionGoals
import io.github.alexschmitz222.platequest.core.GoalKind
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.Stats

/** "Fortschritt": how far along each country is. A tap on a country opens its collection. */
@Composable
fun ProgressScreen(vm: AtlasViewModel, onOpen: (Country) -> Unit, onPage: (ProgressPage) -> Unit, modifier: Modifier = Modifier) {
    val progress = vm.mainCountries.associateWith { vm.progressWithExtras(it) }
    val found = progress.values.sumOf { it.found }
    val total = progress.values.sumOf { it.total }
    val stats = remember(vm.atlas, vm.countries, vm.defaultCode) { vm.stats() }
    val goals = remember(stats) { vm.goals(stats) }
    val streak = if (vm.chillMode || !vm.gamification) 0 else remember(vm.atlas, vm.countries) {
        val days = io.github.alexschmitz222.platequest.core.Streaks.days(vm.atlas.within(vm.countries), java.time.ZoneId.systemDefault())
        io.github.alexschmitz222.platequest.core.Streaks.current(days, java.time.LocalDate.now().toEpochDay())
    }
    val nextGoal = if (vm.gamification) remember(vm.atlas, vm.countries) {
        CollectionGoals.all(vm.atlas, vm.mainCountries).filter { !it.complete && it.found > 0 }.maxByOrNull { it.fraction }
    } else null
    LazyColumn(modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        item {
            val context = LocalContext.current
            val shareTitle = stringResource(R.string.share_progress)
            val countries = formatCount(stats.countries)
            val sightings = formatCount(stats.sightings)
            val countriesLabel = androidx.compose.ui.res.pluralStringResource(R.plurals.stat_countries, stats.countries)
            val sightingsLabel = stringResource(R.string.stat_sightings)
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                        Box(contentAlignment = Alignment.Center) {
                            val ring = animatedFraction(if (total == 0) 0f else found.toFloat() / total)
                            androidx.compose.material3.CircularWavyProgressIndicator(
                                progress = { ring }, Modifier.size(88.dp).clearAndSetSemantics {},
                                trackColor = MaterialTheme.colorScheme.outline, waveSpeed = 0.dp,
                            )
                            val percent = "%.1f%%".format(LocalConfiguration.current.locales[0], if (total == 0) 0.0 else found * 100.0 / total)
                            FixedTextSize { Text(percent, style = MaterialTheme.typography.titleMedium) }
                        }
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                            Text(formatCount(found), style = MaterialTheme.typography.displayMedium)
                            Text(stringResource(R.string.overall, total), style = MaterialTheme.typography.bodyLarge)
                        }
                        // Share is always the last tool button at the top right of what it shares.
                        ToolButton(R.drawable.ic_share_variant_outline, shareTitle, {
                            val lines = vm.mainCountries.map { c -> progress.getValue(c).let { ShareImage.CountryLine(flag(c.code), c.name + if (it.total > 0 && it.found >= it.total) " ★" else "", it.found, it.total) } }
                            ShareImage.shareProgress(
                                context, ShareImage.renderOverall(lines, "$countries $countriesLabel · $sightings $sightingsLabel", if (vm.gamification) reachedTitles(context, goals) else emptyList()),
                                "plate-quest-progress", shareTitle,
                            )
                        }, Modifier.align(Alignment.Top))
                    }
                    if (vm.gamification) RankBlock(found) { onPage(ProgressPage.RANKS) }
                }
            }
        }
        item { StatsRow(stats, streak) }
        // Only the selected country here; everything else is one tap away.
        vm.selected?.let { country ->
            item(key = "country-${country.code}") { CountryCard(country, progress.getValue(country), onOpen) }
        }
        nextGoal?.let { g -> item(key = "next-goal") { NextGoalCard(g) { onPage(ProgressPage.BADGES) } } }
        item(key = "links") {
            val stickers = rememberStickers(vm)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    ProgressLink(R.drawable.ic_earth, stringResource(R.string.link_all_countries), stringResource(R.string.progress_format, stats.countries, vm.mainCountries.size)) { onPage(ProgressPage.COUNTRIES) }
                    if (vm.selected?.hasRegions == true) ProgressLink(R.drawable.ic_book_open_page_variant, stringResource(R.string.passport_title), vm.selected?.name ?: "") { onPage(ProgressPage.PASSPORT) }
                    if (vm.gamification) {
                        ProgressLink(R.drawable.ic_medal_outline, stringResource(R.string.badges_title), stringResource(R.string.progress_format, stickers.earned, stickers.total)) { onPage(ProgressPage.BADGES) }
                        ProgressLink(R.drawable.ic_trophy, stringResource(R.string.ranks_title), stringResource(rankRes(Ranks.of(found)))) { onPage(ProgressPage.RANKS) }
                    }
            }
        }
    }
}

@Composable
private fun StatsRow(stats: Stats, streak: Int) {
    // Three numbers in one card; the streak (once it is running) is its own narrow card beside it, so nothing is squeezed.
    val largeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > MAX_THUMB_FONT_SCALE
    val numbers: @Composable (Modifier) -> Unit = { m ->
        AppCard(m) {
            // With a large font three columns split words ("Coun-tries"): then one per row.
            val tiles = listOf<@Composable (Modifier) -> Unit>(
                { t -> StatTile(formatCount(stats.countries), androidx.compose.ui.res.pluralStringResource(R.plurals.stat_countries, stats.countries), t) },
                { t -> StatTile(formatCount(stats.sightings), stringResource(R.string.stat_sightings), t) },
                { t -> StatTile(formatCount(stats.lastWeek), stringResource(R.string.stat_week), t) },
            )
            Column(Modifier.fillMaxWidth().padding(vertical = Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                tiles.chunked(if (largeFont) 1 else 3).forEach { row -> Row(Modifier.fillMaxWidth()) { row.forEach { it(Modifier.weight(1f)) } } }
            }
        }
    }
    val streakCard: @Composable (Modifier) -> Unit = { m ->
        AppCard(m) {
            val spoken = androidx.compose.ui.res.pluralStringResource(R.plurals.goal_streak, streak, streak)
            Box(Modifier.fillMaxWidth().padding(vertical = Spacing.medium), contentAlignment = Alignment.Center) {
                StatTile("🔥 " + formatCount(streak), stringResource(R.string.stat_streak), Modifier.clearAndSetSemantics { contentDescription = spoken })
            }
        }
    }
    if (streak < 2) numbers(Modifier.fillMaxWidth())
    else if (largeFont) Column(verticalArrangement = Arrangement.spacedBy(Spacing.medium)) { numbers(Modifier.fillMaxWidth()); streakCard(Modifier.fillMaxWidth()) }
    else Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        numbers(Modifier.weight(3f).fillMaxHeight()); streakCard(Modifier.weight(1f).fillMaxHeight())
    }
}

/** The rank as a title, the way to the next one as a bar, and how many finds are still missing; a tap opens the ranks. */
@Composable
private fun RankBlock(found: Int, onOpen: () -> Unit) {
    val rank = Ranks.of(found)
    val missing = Ranks.missing(found)
    Column(Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.ranks_title), role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(stringResource(R.string.rank_current, stringResource(rankRes(rank))), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        if (missing == null) Text(stringResource(R.string.rank_top_short), style = MaterialTheme.typography.bodyMedium)
        else {
            val from = Ranks.thresholds[rank]
            val to = Ranks.thresholds[rank + 1]
            ProgressBar((found - from).toFloat() / (to - from))
            Text(stringResource(R.string.rank_left, missing, stringResource(rankRes(rank + 1))), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The collection goal that is furthest along but not done, with how many codes are still missing. */
@Composable
private fun NextGoalCard(goal: CollectionGoal, onOpen: () -> Unit) {
    val context = LocalContext.current
    AppCard(Modifier.fillMaxWidth().softSize(), onClick = onOpen, onClickLabel = stringResource(R.string.badges_all)) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.next_goal), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(goalTitle(context, goal.kind, goal.state, goal.country.code), style = MaterialTheme.typography.bodyLarge)
            ProgressBar(goal.fraction)
            Text(stringResource(R.string.goal_left, goal.total - goal.found), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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
    AchievementKind.STREAK -> R.plurals.goal_streak
}

/** Titles of the highest goal reached in each kind, at most four, for the share pictures. */
internal fun reachedTitles(context: android.content.Context, goals: List<Achievement>): List<String> =
    goals.filter { it.unlocked }.groupBy { it.kind }.values.map { it.last() }
        .sortedByDescending { it.target }.take(4)
        .map { context.resources.getQuantityString(it.kind.titleRes(), it.target, it.target) }
