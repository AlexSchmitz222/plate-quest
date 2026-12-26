// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import java.time.LocalDate
import java.time.ZoneId

/** Every find under the day it was seen on, newest first, across all countries. */
@Composable
fun FindDaysPage(vm: AtlasViewModel, onBack: () -> Unit, snackbar: SnackbarHostState? = null) {
    val days = remember(vm.atlas, vm.countries) { vm.findDays() }
    val sheet = rememberOpenFind()
    val title = stringResource(R.string.finds_by_day)
    Page(title, onBack, snackbar, info = { InfoButton(title, stringResource(R.string.finds_by_day_hint)) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.medium)) {
            if (days.isEmpty()) item(key = "empty") { EmptyState(R.drawable.ic_calendar_outline, stringResource(R.string.finds_today_none)) }
            days.forEach { day ->
                item(key = "day-${day.date}") { DayTitle(day) }
                items(day.finds, key = { "${day.date}-${it.country.code}-${it.region?.code}" }) { find ->
                    RecentFindRow(vm, find, if (find.again) stringResource(R.string.seen_again) else null) { region, code -> sheet.open(code, region) }
                }
            }
        }
    }
    RegionSheet(vm, sheet)
}

/** "Today", "Yesterday" or the date, and how many finds the day has. */
@Composable
private fun DayTitle(day: DayOfFinds) {
    val today = LocalDate.now()
    Column(Modifier.padding(top = Spacing.large, bottom = Spacing.small).semantics(mergeDescendants = true) { heading() }) {
        Text(
            when (day.date) {
                null -> stringResource(R.string.reached_undated)
                today -> stringResource(R.string.today)
                today.minusDays(1) -> stringResource(R.string.yesterday)
                else -> formatDate(day.date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
            },
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            pluralStringResource(R.plurals.import_details_finds, day.finds.size, day.finds.size),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
