// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * Where data comes from: one entry of a pack's source list. Entries refer to it by [id].
 * [license] is the licence or terms the source allows reuse under, [covers] says what was taken
 * from it, [version] how old it is (one of the phrases of [SourceVersion]), [url] where to find it.
 */
data class Source(
    val id: String,
    val name: String,
    val license: String,
    val covers: String,
    val url: String? = null,
    val version: String? = null,
) {
    /** The part of the name before the colon: "BKG: Verwaltungsgebiete ..." gives "BKG". */
    val shortName: String get() = name.substringBefore(": ")
}
