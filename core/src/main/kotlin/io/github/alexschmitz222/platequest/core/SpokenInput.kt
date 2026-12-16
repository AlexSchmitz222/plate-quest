// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.text.Normalizer
import java.util.Locale

/** What a spoken sentence is read as: a plate text, with the country when the sentence named one. */
data class Spoken(val countryCode: String?, val text: String, val byCode: Boolean = false)

/**
 * The names a country can be called (in every language of the app, as in its pack, a few spoken
 * variants) and its codes (ISO and the letters of the European strip), folded for comparison.
 */
class CountryAliases(private val names: Map<String, Set<String>>, private val codes: Map<String, Set<String>>) {
    fun byName(folded: String): Set<String> = names[folded].orEmpty()
    fun byCode(folded: String): Set<String> = codes[folded].orEmpty()

    companion object {
        /** Spoken variants that no language file lists. */
        private val EXTRA = mapOf(
            "NL" to listOf("holland", "nederland", "niederlande", "pays-bas"),
            "CZ" to listOf("czech republic", "tschechische republik", "tschechei", "cesko", "ceska republika"),
            "DE" to listOf("deutschland", "germany", "allemagne", "bundesrepublik"),
            "AT" to listOf("oesterreich", "osterreich", "austria"),
            "CH" to listOf("schweiz", "suisse", "svizzera", "switzerland"),
            "LU" to listOf("luxemburg", "luxembourg", "letzebuerg"),
            "IE" to listOf("irland", "ireland", "eire"),
            "ES" to listOf("spanien", "espana", "espagne", "spain"),
            "GR" to listOf("griechenland", "greece"),
        )

        fun of(packs: Collection<CountryPack>, texts: Map<String, LanguageTexts>): CountryAliases {
            val names = HashMap<String, MutableSet<String>>()
            val codes = HashMap<String, MutableSet<String>>()
            fun name(alias: String?, code: String) { alias?.let { SpokenInput.fold(it) }?.takeIf { it.length >= 3 }?.let { names.getOrPut(it) { mutableSetOf() } += code } }
            fun code(alias: String?, code: String) { alias?.let { SpokenInput.fold(it) }?.takeIf { it.isNotEmpty() }?.let { codes.getOrPut(it) { mutableSetOf() } += code } }
            for (pack in packs) {
                name(pack.name, pack.code)
                texts.values.forEach { name(it.countries[pack.code]?.name, pack.code) }
                EXTRA[pack.code]?.forEach { name(it, pack.code) }
                code(pack.code, pack.code)
                code(pack.plate?.euLetters, pack.code)
            }
            return CountryAliases(names, codes)
        }
    }
}

/**
 * Makes sense of a sentence from a speech recogniser or a typed one before a plate is looked up:
 * leaves out the words around the plate ("Kennzeichen", "the plate is") and finds a country in it
 * ("Luxemburg AB 1234", "AB 1234 Luxembourg", "in Österreich W", "D M AB 123").
 */
object SpokenInput {
    /** Words in front of or behind the plate that are no part of it. */
    private val FILLER = setOf(
        // German
        "kennzeichen", "autokennzeichen", "nummernschild", "nummer", "kfz", "auto", "wagen", "fahrzeug", "das", "der", "die", "ein", "eine", "einen",
        "ist", "war", "bitte", "von", "fuer", "mit", "dem", "zeichen", "also", "und", "hier", "gerade", "gesehen", "ich", "sehe", "habe",
        // English
        "plate", "plates", "licence", "license", "number", "registration", "car", "the", "an", "is", "its", "for", "of", "with", "please", "just", "saw", "seen", "see", "got", "have",
        // French, Spanish, Italian, Dutch
        "plaque", "immatriculation", "numero", "voiture", "les", "une", "est", "pour", "matricula", "placa", "coche", "targa", "macchina", "kenteken", "nummerbord", "auto",
    )

    /** Words that may stand in front of a country ("in Luxemburg", "from Austria"). */
    private val BEFORE_COUNTRY = setOf("in", "aus", "from", "nach", "en", "au", "de", "uit", "z")

    /** Lower case, no diacritics (ö is o and oe both reachable through the aliases), no punctuation: one space between the words. */
    fun fold(text: String): String {
        val plain = Normalizer.normalize(text.lowercase(Locale.ROOT).replace("ß", "ss").replace("æ", "ae"), Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        return plain.split(TOKEN_SPLIT).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** The readings of [input], best first: with a country named in it, without one, as it was said. */
    fun interpret(input: String, aliases: CountryAliases): List<Spoken> {
        val original = input.trim()
        val tokens = original.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return listOf(Spoken(null, original))
        val readings = mutableListOf<Spoken>()
        val trimmed = trimFiller(tokens)
        val body = trimmed.ifEmpty { tokens }
        // A country named in full comes first; one named only by its code ("B", "L", "DE") comes after the plain reading,
        // because "B AB 1234" is a plate of Berlin before it is a Belgian one.
        val withCountry = withCountry(body, aliases)
        readings += withCountry.filterNot { it.byCode }
        if (trimmed.isNotEmpty() && trimmed.size < tokens.size) readings += Spoken(null, trimmed.joinToString(" "))
        readings += Spoken(null, original)
        readings += withCountry.filter { it.byCode }
        return readings.distinct()
    }

    private fun trimFiller(tokens: List<String>): List<String> {
        var from = 0
        var to = tokens.size
        while (from < to && fold(tokens[from]) in FILLER) from++
        while (to > from && fold(tokens[to - 1]) in FILLER) to--
        return tokens.subList(from, to)
    }

    private fun withCountry(tokens: List<String>, aliases: CountryAliases): List<Spoken> {
        val found = mutableListOf<Spoken>()
        val folded = tokens.map { fold(it) }
        // A name at the start (after "in"/"from") or at the end; longest first.
        for (skip in listOf(0, 1)) {
            if (skip == 1 && (tokens.size < 3 || folded[0] !in BEFORE_COUNTRY)) continue
            for (n in minOf(3, tokens.size - skip - 1) downTo 1) {
                val codes = aliases.byName(folded.subList(skip, skip + n).joinToString(" "))
                if (codes.size == 1) found += Spoken(codes.single(), trimFiller(tokens.drop(skip + n)).joinToString(" "))
            }
        }
        for (n in minOf(3, tokens.size - 1) downTo 1) {
            val codes = aliases.byName(folded.takeLast(n).joinToString(" "))
            if (codes.size == 1) found += Spoken(codes.single(), trimFiller(tokens.dropLast(n)).joinToString(" "))
        }
        // A code ("DE", "L") only counts in front of something that has digits, so that spelled letters stay letters.
        val rest = tokens.drop(1)
        if (rest.any { t -> t.any { it.isDigit() } }) aliases.byCode(folded[0]).singleOrNull()?.let { found += Spoken(it, rest.joinToString(" "), byCode = true) }
        val restEnd = tokens.dropLast(1)
        if (restEnd.any { t -> t.any { it.isDigit() } } && tokens.size > 1 && tokens.last().all { it.isLetter() }) {
            aliases.byCode(folded.last()).singleOrNull()?.let { found += Spoken(it, restEnd.joinToString(" "), byCode = true) }
        }
        return found.filter { it.text.isNotBlank() }
    }

    private val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")
}

/** One try of the resolver: what was heard, how it was read and what the parser made of it (for the voice check page). */
data class Attempt(val heard: String, val reading: Spoken, val countryCode: String, val result: ParseResult?, val wholeCountry: Boolean = false)

/** The outcome of a spoken sentence with every try that led to it. */
data class Resolution(val attempts: List<Attempt>, val chosen: Attempt?, val ambiguous: Attempt?) {
    val match: Region? get() = (chosen?.result as? ParseResult.Match)?.region
}

object SpokenResolver {
    /**
     * Tries every alternative of the recogniser in turn, each in its readings of [SpokenInput.interpret]; a clear match
     * wins, else the first ambiguous one, else nothing. [selected] is the country used when the sentence names none;
     * a country named in it that has no regions is taken as a whole.
     */
    fun resolve(
        alternatives: List<String>, selected: String, aliases: CountryAliases,
        parsers: Map<String, PlateParser>, fuzzy: Boolean = true, hasRegions: (String) -> Boolean,
    ): Resolution {
        val attempts = mutableListOf<Attempt>()
        for (heard in alternatives.filter { it.isNotBlank() }) for (reading in SpokenInput.interpret(heard, aliases)) {
            val code = reading.countryCode ?: selected
            val parser = parsers[code] ?: continue
            if (reading.countryCode != null && !hasRegions(code)) { attempts += Attempt(heard, reading, code, null, wholeCountry = true); continue }
            attempts += Attempt(heard, reading, code, parser.parse(reading.text, fuzzy))
        }
        val chosen = attempts.firstOrNull { it.wholeCountry } ?: attempts.firstOrNull { it.result is ParseResult.Match }
        // A whole country only wins when no plate matched before it.
        val firstMatch = attempts.firstOrNull { it.result is ParseResult.Match }
        val firstWhole = attempts.firstOrNull { it.wholeCountry }
        val best = when {
            firstMatch != null && firstWhole != null -> if (attempts.indexOf(firstMatch) < attempts.indexOf(firstWhole)) firstMatch else firstWhole
            else -> firstMatch ?: firstWhole
        }
        return Resolution(attempts, best ?: chosen, attempts.firstOrNull { it.result is ParseResult.Ambiguous })
    }
}
