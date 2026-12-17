// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * A kind of plate of a country (electric, seasonal, diplomatic, ...) as the pack states it: a stable [id] and how a
 * plate of this kind looks. Titles and explanations are texts and live in the language files, by the same id.
 */
data class PlateKind(
    val id: String,
    /** Colours (`#RRGGBB`) of a plate of this kind, null where it looks like the standard plate; [stripe] is a bar at the right edge. */
    val background: String? = null, val ink: String? = null, val stripe: String? = null,
    /** Characters after the serial of the sample plate (E, H, the months of a seasonal plate); a leading space leaves a gap. */
    val suffix: String? = null,
    /** The text of the sample plate where this kind looks different (a code such as EA or CD-12-34); null keeps the standard text. */
    val sample: String? = null,
    /** True where this kind has no blue European strip. */
    val noEu: Boolean = false,
    /** The letters every plate of this kind starts with (CD for diplomats); [sample] must start with them. */
    val prefix: String? = null,
)

/** A [PlateKind] with its texts in the app language, as the plate guide shows it. */
data class PlateType(val kind: PlateKind, val title: String, val text: String) {
    val background get() = kind.background
    val ink get() = kind.ink
    val stripe get() = kind.stripe
    val suffix get() = kind.suffix
    val sample get() = kind.sample
    val noEu get() = kind.noEu
}
