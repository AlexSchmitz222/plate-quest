// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * A country with its collectable origins. [regions] is empty for countries whose plates carry
 * no region (NL, BE); those are collected as a whole through [Atlas.markCountry].
 * [description] says in a few sentences how a plate of the country is built; [plate] is a sample of it.
 */
data class Country(
    val code: String,
    val name: String,
    val regions: List<Region>,
    val description: String? = null,
    val plate: PlateSample? = null,
) {
    val hasRegions: Boolean get() = regions.isNotEmpty()
}
