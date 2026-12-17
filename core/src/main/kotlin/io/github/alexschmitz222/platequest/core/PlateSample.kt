// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * A sample plate of a country, drawn by the app: colours as `#RRGGBB`, the letters of the blue
 * European strip ([euLetters], none on Swiss plates), the [parts] from left to right and, for
 * France, the département number of the regional band ([territorial]).
 */
data class PlateSample(
    val background: String,
    val ink: String,
    val euLetters: String?,
    val parts: List<PlatePart>,
    val territorial: String? = null,
    /** False for a blue strip of a country outside the EU (Norway): the letters without the circle of stars. */
    val stars: Boolean = true,
) {
    /** The part that is collected, for the caption: the marked characters or the regional number. */
    val collected: String? get() = territorial ?: parts.firstOrNull { it.collected }?.text

    /** The plain text of the sample, for screen readers ("1A2 3456": joined parts without a space). */
    val text: String get() = buildString {
        parts.filter { it.kind == PlatePart.Kind.TEXT }.forEach { if (isNotEmpty() && !it.joined) append(' '); append(it.text) }
        territorial?.let { if (isNotEmpty()) append(' '); append(it) }
    }
}

/**
 * One piece of a sample plate: characters, the seals of a German plate or a coat of arms. A [joined]
 * part follows the one before without a gap, so that a code inside a group can be marked ("1A2").
 */
data class PlatePart(val kind: Kind, val text: String = "", val collected: Boolean = false, val joined: Boolean = false) {
    enum class Kind { TEXT, SEALS, CREST }
}
