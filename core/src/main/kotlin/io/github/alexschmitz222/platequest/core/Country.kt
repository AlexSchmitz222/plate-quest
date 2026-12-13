// SPDX-License-Identifier: GPL-2.0-or-later
package io.github.alexschmitz222.platequest.core

/**
 * A country with its collectable origins. [regions] is empty for countries whose plates carry
 * no region (NL, BE); those are collected as a whole through [Atlas.markCountry].
 */
data class Country(val code: String, val name: String, val regions: List<Region>) {
    val hasRegions: Boolean get() = regions.isNotEmpty()
}
