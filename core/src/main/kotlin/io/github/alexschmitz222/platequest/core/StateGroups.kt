// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.text.Collator
import java.util.Locale

/** A region together with whether it has been found. */
data class Entry(val region: Region, val found: Boolean)

/**
 * The regions of one state (or, for [state] `null`, those without one) with its own progress.
 * [entries] list the regular regions first in pack order, then the bonus ones (retired, special).
 */
data class StateGroup(val state: String?, val entries: List<Entry>) {
    val progress: Progress
        get() = Progress(
            entries.count { it.found && !it.region.bonus },
            entries.count { !it.region.bonus },
            entries.count { it.found && it.region.bonus },
        )
}

private const val STATE_SEPARATOR = " / "

/**
 * Groups the regions of [country] by state for a browsable list. States are sorted by name;
 * states that only hold bonus entries ("Bundesweit" = nationwide) and the group without a state
 * come last.
 */
fun Atlas.byState(country: Country, locale: Locale = Locale.GERMAN): List<StateGroup> {
    val collator = Collator.getInstance(locale)
    // A code shared by two states ("Baden-Württemberg / Sachsen-Anhalt") is listed in both.
    val byState = country.regions.flatMap { r -> (r.state?.split(STATE_SEPARATOR) ?: listOf(null)).map { it to r } }
        .groupBy({ it.first }, { it.second })
    val groups = byState.map { (state, regions) ->
        val entries = regions.map { Entry(it, isFound(country.code, it.code)) }
        StateGroup(state, entries.filterNot { it.region.bonus } + entries.filter { it.region.bonus })
    }
    return groups.sortedWith(
        compareBy<StateGroup> { it.state == null }
            .thenBy { g -> g.entries.all { it.region.bonus } }
            .thenComparator { a, b -> collator.compare(a.state.orEmpty(), b.state.orEmpty()) },
    )
}
