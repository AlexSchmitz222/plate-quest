// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * One collectable origin on a licence plate, e.g. the code `MB` for Miesbach.
 * A [retired] code is no longer issued but still seen on old vehicles: it is recognised and can
 * be collected, but does not count towards the progress of its country. The same holds for a
 * [special] code (army, police, diplomats, ...): it is a bonus, not a place.
 *
 * [state] is the federal state or region the district lies in; [origin] the town the code was
 * first issued for, as in `KÖT` = Köthen in the district Anhalt-Bitterfeld. Both are optional.
 */
data class Region(
    val code: String,
    val name: String,
    val retired: Boolean = false,
    val special: Boolean = false,
    val state: String? = null,
    val origin: String? = null,
) {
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
