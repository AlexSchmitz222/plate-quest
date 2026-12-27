// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/** One try of the resolver: what was heard, how it was read and what the parser made of it (for the voice check page). */
data class Attempt(val heard: String, val reading: Spoken, val countryCode: String, val result: ParseResult?, val wholeCountry: Boolean = false)

/**
 * The outcome of a spoken sentence with every try that led to it: [chosen] is what it says, [ambiguous] a choice to
 * offer. [question] is the country whose plates the sentence asks about ("Wie funktionieren Kennzeichen in
 * Österreich?"); such a sentence names no plate.
 */
data class Resolution(val attempts: List<Attempt>, val chosen: Attempt?, val ambiguous: Attempt?, val question: String? = null) {
    val match: Region? get() = (chosen?.result as? ParseResult.Match)?.region
}

object SpokenResolver {
    /**
     * Reads every alternative of the recogniser in turn (see [Sentence]); the first clear hit wins, else the first
     * choice, else nothing. [selected] is the country used when the sentence names none; a country named in it that
     * has no regions is taken as a whole.
     */
    fun resolve(
        alternatives: List<String>, selected: String, aliases: CountryAliases,
        parsers: Map<String, PlateParser>, fuzzy: Boolean = true, hasRegions: (String) -> Boolean,
    ): Resolution {
        alternatives.firstNotNullOfOrNull { SpokenInput.plateQuestion(it, selected, aliases) }?.let { return Resolution(emptyList(), null, null, it) }
        if (alternatives.any { SpokenInput.isPlateQuestion(it) }) return Resolution(emptyList(), null, null)
        val search = Search(selected, aliases, parsers, fuzzy, hasRegions)
        val sentences = alternatives.filter { it.isNotBlank() }.map { Sentence(it, aliases, parsers.values, parsers[selected].takeIf { _ -> !hasRegions(selected) }) }
        val found = sentences.mapNotNull { search.find(it) }.ifEmpty { if (fuzzy) sentences.mapNotNull { search.guess(it) } else emptyList() }
        val chosen = found.firstOrNull { it.wholeCountry || it.result is ParseResult.Match }
        return Resolution(search.attempts.distinct(), chosen, found.firstOrNull { it.result is ParseResult.Ambiguous })
    }

    private class Search(
        private val selected: String, private val aliases: CountryAliases, private val parsers: Map<String, PlateParser>,
        private val spoken: Boolean, private val hasRegions: (String) -> Boolean,
    ) {
        val attempts = mutableListOf<Attempt>()

        private inner class Hit(val attempt: Attempt, val strength: Int) {
            fun recorded() = attempt.also { attempts += it }
        }

        /** The plate of [sentence]: of the country it is said to be from, else of the one the car is in or the selected one, else of one named by its code. */
        fun find(sentence: Sentence): Attempt? {
            sentence.withCountries?.let { hit(sentence, it, selected, null) }?.let { return it.recorded() }
            sentence.origins.firstNotNullOfOrNull { inCountry(sentence, it, isOrigin = true) }?.let { return it.recorded() }
            // "Das Auto in Österreich hat das Kennzeichen M AB 123": where the car is does not say whose plate it has.
            val near = sentence.locations.mapNotNull { inCountry(sentence, it, isOrigin = false) } + listOfNotNull(inCountry(sentence, selected, isOrigin = false))
            return (near.maxByOrNull { it.strength } ?: byCode(sentence))?.recorded()
        }

        private fun inCountry(sentence: Sentence, code: String, isOrigin: Boolean): Hit? {
            if (code != selected && !hasRegions(code)) return wholeCountry(sentence, code, isOrigin)
            var offered: Hit? = null
            for (segment in sentence.segments) {
                val hit = hit(sentence, segment, code, code.takeIf { it in sentence.origins || it in sentence.locations }) ?: continue
                // After a doubtful hit only a plate with its number is better.
                if (hit.strength > DOUBTFUL && (offered == null || segment.looksLikePlate)) return hit
                if (offered == null) offered = hit
            }
            return offered
        }

        private fun hit(sentence: Sentence, segment: Segment, code: String, named: String?): Hit? {
            val parser = parsers[code] ?: return null
            val (result, how) = parser.read(segment.text, spoken = spoken)
            val attempt = Attempt(sentence.heard, Spoken(named, segment.text), code, result)
            if (how == null) { if (segment.standsAlone) attempts += attempt; return null }
            return when (segment.verdict(how)) {
                Verdict.LEAVE -> null
                Verdict.TAKE -> Hit(attempt, if (how == How.WHOLE) SURE else if (how == How.TOGETHER || how == How.SERIES || how == How.PART_OF_NAME) LIKELY - 1 else LIKELY)
                Verdict.OFFER -> Hit(attempt.copy(result = ParseResult.Ambiguous((result as? ParseResult.Ambiguous)?.candidates ?: listOf((result as ParseResult.Match).region))), DOUBTFUL)
            }
        }

        /** A country without regions: a plate that is said to be from there, or one written like its plates in a car that is there. */
        private fun wholeCountry(sentence: Sentence, code: String, isOrigin: Boolean): Hit? {
            val parser = parsers[code] ?: return null
            val plate = sentence.segments.firstOrNull { it.mayBeAnyPlate && (isOrigin || parser.matchesFormat(it.text)) } ?: return null
            return Hit(Attempt(sentence.heard, Spoken(code, plate.text), code, null, wholeCountry = true), if (parser.matchesFormat(plate.text)) SURE else LIKELY)
        }

        /** "D M AB 123", "AB 1234 L": the letters of the country in front of or behind a plate. Only where the text is no plate without them. */
        private fun byCode(sentence: Sentence): Hit? {
            for (segment in sentence.wholeTexts) {
                val words = segment.words
                for ((letters, rest) in listOf(words.first() to words.drop(1), words.last() to words.dropLast(1))) {
                    if (rest.none { w -> w.any { it.isDigit() } }) continue
                    val code = aliases.byCode(SpokenInput.fold(letters)).singleOrNull() ?: continue
                    val parser = parsers[code] ?: continue
                    // "DE M AB 123" names Germany, but "DE AB 123" is a plate of Dessau.
                    val text = (if (parser.isWholePlate(words)) words else rest).joinToString(" ")
                    if (!hasRegions(code)) {
                        if (parser.matchesFormat(text)) return Hit(Attempt(sentence.heard, Spoken(code, text), code, null, wholeCountry = true), SURE)
                        continue
                    }
                    val result = parser.read(text, spoken = spoken)
                    val isElsewhere = result.how == How.TOGETHER && !parser.matchesFormat(text) && parsers.values.any { it.matchesFormat(text) }
                    if (result.how != null && !isElsewhere) return Hit(Attempt(sentence.heard, Spoken(code, text), code, result.result), LIKELY)
                }
            }
            return null
        }

        /** Nothing fits: maybe a place was heard slightly wrong, or the code was spelled with words no alphabet has. Only offered. */
        fun guess(sentence: Sentence): Attempt? {
            val codes = (sentence.origins + sentence.locations + selected).filter { hasRegions(it) }.distinct()
            val spelling = SpokenInput.announcesSpelling(sentence.heard)
            for (isSpelled in listOf(false, true)) for (code in codes) for (segment in sentence.wholeTexts) {
                if (!segment.standsAlone || isSpelled && !segment.maySpell) continue
                val parser = parsers[code] ?: continue
                val result = (if (isSpelled) parser.parseInitials(segment.text, spelling) else parser.parse(segment.text, fuzzy = true)) as? ParseResult.Ambiguous ?: continue
                return Attempt(sentence.heard, Spoken(code.takeIf { it != selected }, segment.text), code, result).also { attempts += it }
            }
            return null
        }
    }

    private const val SURE = 3
    private const val LIKELY = 2
    private const val DOUBTFUL = 0
}
