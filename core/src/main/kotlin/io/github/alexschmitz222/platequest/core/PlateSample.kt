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
) {
    /** The part that is collected, for the caption: the marked characters or the regional number. */
    val collected: String? get() = territorial ?: parts.firstOrNull { it.collected }?.text

    /** The plain text of the sample, for screen readers. */
    val text: String get() = (parts.filter { it.kind == PlatePart.Kind.TEXT }.map { it.text } + listOfNotNull(territorial)).joinToString(" ")
}

/** One piece of a sample plate: characters, the seals of a German plate or a coat of arms. */
data class PlatePart(val kind: Kind, val text: String = "", val collected: Boolean = false) {
    enum class Kind { TEXT, SEALS, CREST }
}
