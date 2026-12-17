// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * One collectable origin on a licence plate, e.g. the code `MB` for Miesbach.
 * A [retired] code is no longer issued but still seen on old vehicles: it is recognised and can
 * be collected, but does not count towards the progress of its country. The same holds for a
 * [special] code (army, police, diplomats, ...): it is a bonus, not a place.
 *
 * [states] are the federal states or regions the code's districts lie in: usually one, none if the
 * country has no such level, several for a code shared across a border (`BK`: Baden-Württemberg
 * and Sachsen-Anhalt). [origin] is the town the code was first issued for, as in `KÖT` = Köthen in
 * the district Anhalt-Bitterfeld. Both are optional. [sources] are the ids of the pack's sources the
 * entry comes from (see [Source]).
 */
data class Region(
    val code: String,
    val name: String,
    val retired: Boolean = false,
    val special: Boolean = false,
    val states: List<String> = emptyList(),
    val origin: String? = null,
    val sources: List<String> = emptyList(),
) {
    /** A region with at most one state, the usual case. */
    constructor(code: String, name: String, retired: Boolean = false, special: Boolean = false, state: String?, origin: String? = null) :
        this(code, name, retired, special, listOfNotNull(state), origin)

    /** All states for display ("Baden-Württemberg / Sachsen-Anhalt"), null without any. */
    val stateLabel: String? get() = states.joinToString(" / ").ifEmpty { null }

    /**
     * [name] without a leading "<state>: " (a special plate of one state repeats the state, which the
     * list already shows), for lists and headers. Search, sharing and speech keep using [name].
     */
    val title: String get() = states.singleOrNull()?.let { name.removePrefix("$it: ").ifBlank { name } } ?: name

    /** The short form in the last bracket of [name] ("... (UNOOSA/UN-SPIDER)"), if it is one short word starting in capitals (a special plate only: "(Westerwald)" is a place). */
    val abbreviation: String? get() {
        if (!special || !name.endsWith(")")) return null
        val open = name.lastIndexOf('(')
        if (open < 0) return null
        return name.substring(open + 1, name.length - 1).trim()
            .takeIf { it.length in 1..20 && it.none(Char::isWhitespace) && it.take(2).all(Char::isUpperCase) }
    }

    /** Retired and special codes are collected as a bonus and do not count towards the total. */
    val bonus: Boolean get() = retired || special

    /**
     * Positions of the code letters inside [origin], for highlighting: `KÖT` in Köthen -> 0, 1, 2;
     * `SLE` in Schleiden -> 0, 3, 4; an S may match ß. Empty if there is no origin or the letters do not occur in order.
     */
    fun originHighlight(): List<Int> {
        val town = origin ?: return emptyList()
        var from = 0
        val positions = mutableListOf<Int>()
        for (ch in code) {
            var at = town.indexOf(ch, from, ignoreCase = true)
            if (ch.equals('s', ignoreCase = true)) {  // the S of a code may stand for ß (Haßfurt)
                val sharp = town.indexOf('ß', from)
                if (sharp >= 0 && (at < 0 || sharp < at)) at = sharp
            }
            if (at < 0) return emptyList()
            positions += at
            from = at + 1
        }
        return positions
    }
}
