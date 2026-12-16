// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** What a [CollectionGoal] asks for. */
enum class GoalKind {
    /** Every regular code of one state (Bundesland, canton, ...). */
    STATE,

    /** Every regular code with a single character. */
    SHORT_CODES,
}

/** A named goal inside one country: [found] of [total] regular codes; [state] is the state's name for [GoalKind.STATE]. */
data class CollectionGoal(val country: Country, val kind: GoalKind, val state: String?, val found: Int, val total: Int) {
    val complete: Boolean get() = total > 0 && found == total
    val fraction: Float get() = if (total == 0) 0f else found.toFloat() / total
}

/** Goals derived from the collection; nothing is stored. Bonus codes never count. */
object CollectionGoals {
    fun all(atlas: Atlas, countries: List<Country>): List<CollectionGoal> = countries.main().filter { it.hasRegions }.flatMap { country ->
        val short = country.regions.filter { !it.bonus && it.code.length == 1 }
        val shortGoal = if (short.size >= 2) {
            listOf(CollectionGoal(country, GoalKind.SHORT_CODES, null, short.count { atlas.isFound(country.code, it.code) }, short.size))
        } else emptyList()
        val states = atlas.byState(country).filter { it.state != null }.map { g ->
            CollectionGoal(country, GoalKind.STATE, g.state, g.progress.found, g.progress.total)
        }
        shortGoal + states
    }.filter { it.total > 0 }
}
