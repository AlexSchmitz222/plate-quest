// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * Reads sentences with the real packs and to the end, as the capture field does: also the look into the other
 * countries. A result is "DE M" (stored), "NL" (a whole country stored), "DE? M MU" (offered), "? BE NL" (asks for the
 * country) or "-".
 */
internal object ShippedReading {
    val packs = ShippedAssets.packs.values.toList()
    val parsers = packs.associate { it.code to it.parser("de", ShippedAssets.texts) }
    val countries = packs.map { it.toCountry("de", ShippedAssets.texts) }
    private val aliases = CountryAliases.of(packs, ShippedAssets.texts)
    private val regional = packs.filter { it.regions.isNotEmpty() }.map { it.code }.toSet()

    private fun shown(country: String, result: ParseResult?): String = when (result) {
        is ParseResult.Match -> "$country ${result.region.code}"
        is ParseResult.Ambiguous -> "$country? " + result.candidates.joinToString(" ") { it.code }
        else -> country
    }

    fun read(text: String, selected: String = "DE", spoken: Boolean = true): String {
        val r = SpokenResolver.resolve(listOf(text), selected, aliases, parsers, spoken) { it in regional }
        (r.chosen ?: r.ambiguous)?.let { return shown(it.countryCode, it.result) }
        return when (val e = r.elsewhere(countries, selected, null, spoken) { parsers.getValue(it.code) }) {
            is Elsewhere.Known -> shown(e.country.code, e.result)
            is Elsewhere.Written -> if (e.countries.size == 1 && !e.countries.single().hasRegions) e.countries.single().code else "? " + e.countries.joinToString(" ") { it.code }
            null -> "-"
        }
    }

    /** Whether a result of [read] puts something into the collection. */
    fun isStored(found: String) = found != "-" && '?' !in found
}
