// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * How a whole plate of a country is written, as a pattern from the pack's `"formats"`: `@` is a letter, `#` a digit,
 * `{m,n}` after one of them repeats it m to n times, a space, `-` or `.` is a separator, anything else stands for
 * itself ("ÅL #####"). Any separator stands for any other ("1 ABC 123", "1.ABC.123" for the Belgian "1-ABC-123"), and a
 * plate typed without any ("1ABC123") is compared without them. Separators typed only in some places must sit where
 * the format has them all: otherwise "AB 1234" would also fit the Dutch "AB-12-34".
 */
class PlateFormat(val pattern: String) {
    private val separated: Regex = Regex(toRegex(pattern, " "))
    private val compact: Regex = Regex(toRegex(pattern, ""))

    fun matches(input: String): Boolean = normalise(input).let { if (' ' in it) separated.matches(it) else compact.matches(it) }

    override fun toString() = pattern

    companion object {
        private const val SEPARATORS = " -.·"
        private const val MAX_GROUP = 8

        /** Whether [input] has the shape of a plate, whatever the country: short groups of letters and a number. */
        fun isShaped(input: String): Boolean = normalise(input).split(' ').let { groups ->
            groups.any { g -> g.any { it.isDigit() } } && groups.all { g -> g.length <= if (g.any { it.isDigit() }) MAX_GROUP else PlateParser.MAX_CODE }
        }

        /** Upper case, one space for any run of separators, none at the ends. */
        fun normalise(input: String): String =
            input.uppercase().map { if (it in SEPARATORS || it.isWhitespace()) ' ' else it }.joinToString("")
                .trim().replace(Regex(" +"), " ")

        private fun toRegex(pattern: String, separator: String): String {
            val out = StringBuilder()
            var i = 0
            while (i < pattern.length) {
                val c = pattern[i]
                when {
                    c == '@' || c == '#' -> {
                        out.append(if (c == '@') "\\p{Lu}" else "[0-9]")
                        if (pattern.getOrNull(i + 1) == '{') {
                            val end = pattern.indexOf('}', i)
                            if (end < 0) throw JsonException("unclosed count in plate format \"$pattern\"")
                            val count = pattern.substring(i + 2, end)
                            if (!Regex("\\d+(,\\d+)?").matches(count)) throw JsonException("invalid count in plate format \"$pattern\"")
                            out.append("{$count}")
                            i = end
                        }
                    }
                    c in SEPARATORS -> out.append(separator)
                    c == '{' || c == '}' -> throw JsonException("a count must follow @ or # in plate format \"$pattern\"")
                    else -> out.append(Regex.escape(c.uppercaseChar().toString()))
                }
                i++
            }
            if (!pattern.any { it == '@' || it == '#' }) throw JsonException("plate format \"$pattern\" has no letters or digits")
            return out.toString()
        }
    }
}

/** What a plate is that the selected country does not know. */
sealed interface Elsewhere {
    /** A code, or a choice of them, of the only other country that knows it. */
    data class Known(val country: Country, val result: ParseResult) : Elsewhere

    /**
     * Not known for sure: written the way these write their plates ("1-ABC-123": Belgium), or a code of several, or a
     * code of one with a number in the form of another ("SAB 12": Germany or Finland).
     */
    data class Written(val countries: List<Country>) : Elsewhere {
        /** The country if there is only one and it has no regions: then nothing is left to ask. */
        val wholeCountry: Country? get() = countries.singleOrNull()?.takeIf { !it.hasRegions }
    }
}

/** The search by format over a list of countries (the capture field). */
object FormatSearch {
    /**
     * Whether codes of [country] may be read from [text]: always, unless the text is written like a whole plate of one
     * of [countries] and not like one of [country]; otherwise the Czech reading (second character "A") would take the
     * Belgian "1-ABC-123" for Prague.
     */
    fun mayRead(country: Country, text: String, countries: List<Country>): Boolean =
        country.matchesFormat(text) || countries.none { it.matchesFormat(text) }

    /** Whether [text] can be a plate of [country], which has no regions: written like one, or at least no plate of another country. */
    fun isPlateOf(country: Country, text: String, countries: List<Country>): Boolean =
        PlateFormat.isShaped(text) && mayRead(country, text, countries)

    /**
     * What the countries other than [selected] make of a text the selected one does not know, in one of its [readings]:
     * a clear match, else a choice. A country with a choice is in the list too: left out, the last one would look like
     * the only one and be taken.
     */
    fun others(
        readings: List<String>, countries: List<Country>, selected: String, spoken: Boolean, parserOf: (Country) -> PlateParser,
    ): List<Pair<Country, ParseResult>> = countries.filter { it.hasRegions && it.code != selected }.mapNotNull { c ->
        val results = readings.filter { mayRead(c, it, countries) }.map { parserOf(c).parse(it, spoken = spoken) }
        (results.firstOrNull { it is ParseResult.Match } ?: results.firstOrNull { it is ParseResult.Ambiguous })?.let { c to it }
    }

    /**
     * The countries that have the code in front of a mere number ("SAB 12", "B 1234"), though their whole plates look
     * different: [mayRead] leaves them out where another country writes its plates like that, but they may be meant.
     */
    fun knowingCode(text: String, countries: List<Country>, selected: String?, home: String?, parserOf: (Country) -> PlateParser): List<Country> =
        countries.filter { it.hasRegions && parserOf(it).isCodeWithNumber(text) }.sortedWith(order(selected, home))

    /** Where the plate in one of its [readings] is from if the [selected] country does not know it; null if no country fits. */
    fun elsewhere(
        readings: List<String>, countries: List<Country>, selected: String, home: String?, spoken: Boolean, parserOf: (Country) -> PlateParser,
    ): Elsewhere? {
        val written = readings.flatMap { countries(it, countries, selected, home) }.distinct()
        val knowing = readings.flatMap { knowingCode(it, countries, selected, home, parserOf) }.distinct()
        // The selected country has no code to know it by, but the plate is written like its own.
        written.firstOrNull { it.code == selected && readings.any(parserOf(it)::mayBeWithoutCode) }?.let { own ->
            return Elsewhere.Written(if (written.size == 1) written else (listOf(own) + knowing + written).distinct())
        }
        val others = others(readings, countries, selected, spoken, parserOf)
        others.singleOrNull()?.let { (country, result) -> if (written.none { it != country } || !isNumber(result)) return Elsewhere.Known(country, result) }
        return (others.map { it.first } + knowing + written).distinct().takeIf { it.isNotEmpty() }?.let { Elsewhere.Written(it) }
    }

    /** Nearly every number is a French code ("93-TC-69" is Dutch or Portuguese as well), so it does not tell the country. */
    private fun isNumber(result: ParseResult) = result is ParseResult.Match && result.region.code[0].isDigit()

    /**
     * The countries whose plates are written like [text], without those in [except] (a code of theirs is already
     * offered): [selected] first, then [home] (and its extras), then by name.
     */
    fun countries(text: String, countries: List<Country>, selected: String?, home: String?, except: Set<String> = emptySet()): List<Country> {
        if (text.isBlank()) return emptyList()
        return countries.filter { it.code !in except && it.matchesFormat(text) }.sortedWith(order(selected, home))
    }

    private fun order(selected: String?, home: String?): Comparator<Country> =
        compareBy({ if (it.code == selected) 0 else 1 }, { if (it.code == home || it.partOf == home) 0 else 1 }, { it.name })
}
