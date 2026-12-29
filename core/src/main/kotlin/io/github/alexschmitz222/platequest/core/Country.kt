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
    val sources: List<Source> = emptyList(),
    val plateTypes: List<PlateType> = emptyList(),
    /**
     * The country this one belongs to (Åland: FI). Such an extra has its own plates and finds (stored under its own
     * code), but is shown with its parent and counts like a bonus of it, never as a country of its own.
     */
    val partOf: String? = null,
    /** Where the map shapes come from, in the app language; null keeps the shapes file's own attribution. */
    val outline: String? = null,
    /** How a whole plate is written (see [PlateFormat]); empty where the pack names none. */
    val formats: List<PlateFormat> = emptyList(),
) {
    /** Whether [text] is written like a whole plate of this country. */
    fun matchesFormat(text: String): Boolean = formats.any { it.matches(text) }

    val hasRegions: Boolean get() = regions.isNotEmpty()
    val isExtra: Boolean get() = partOf != null

    /** The sources an entry names, in the order of the country's list. */
    fun sourcesOf(region: Region): List<Source> = sources.filter { it.id in region.sources }

    /**
     * The regular codes of the one state a [region] lies in (NRW 5: the codes of North Rhine-Westphalia), to draw that
     * state for a special plate without a district of its own; empty for a region of several or no states, or a state
     * without regular codes (nationwide).
     */
    fun codesOfStateOf(region: Region): Set<String> {
        val state = region.states.singleOrNull() ?: return emptySet()
        return regions.filter { !it.bonus && state in it.states }.map { it.code }.toSet()
    }
}

/** The countries that stand on their own: chips, country cards, totals and country counts use only these. */
fun List<Country>.main(): List<Country> = filter { !it.isExtra }

/** The extras that belong to [parent] (Åland for Finland). */
fun List<Country>.extrasOf(parent: Country): List<Country> = filter { it.partOf == parent.code }

/**
 * The country the app starts on: the first of [hints] that is in the list (the home country, then the regions of the
 * device's languages), else the one with the most regular regions; the name only decides between equals. Never an
 * extra such as Åland. A country that is switched off is not in the list in the first place (see [enabled]).
 */
fun List<Country>.startCountry(hints: List<String?>, byName: Comparator<String>): Country? {
    val candidates = main()
    return hints.firstNotNullOfOrNull { code -> candidates.firstOrNull { it.code == code } }
        ?: candidates.sortedWith { a, b -> byName.compare(a.name, b.name) }.maxByOrNull { c -> c.regions.count { !it.bonus } }
}

/**
 * The packs that are switched on: a country the user turned off is left out together with its extras (Åland with
 * Finland). Never empty: if everything was turned off (a damaged setting), all packs stay on.
 */
fun List<CountryPack>.enabled(disabled: Set<String>): List<CountryPack> =
    filter { isOn(it.code, it.partOf, disabled) }.ifEmpty { this }

/** The same for countries already read from their packs. */
@JvmName("enabledCountries")
fun List<Country>.enabled(disabled: Set<String>): List<Country> =
    filter { isOn(it.code, it.partOf, disabled) }.ifEmpty { this }

private fun isOn(code: String, partOf: String?, disabled: Set<String>) = code !in disabled && (partOf == null || partOf !in disabled)
