// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

/**
 * One try of the resolver: what was heard, how it was read and what the parser made of it (for the voice check page).
 * [isUnsure] says that the sentence only talks about a place ("Which plate has Ulm"): then nothing but a whole plate counts.
 */
data class Attempt(
    val heard: String, val reading: Spoken, val countryCode: String, val result: ParseResult?, val wholeCountry: Boolean = false, val isUnsure: Boolean = false,
)

/**
 * The outcome of a spoken sentence with every try that led to it: [chosen] is what it says, [ambiguous] a choice to
 * offer. [question] is the country whose plates the sentence asks about ("Wie funktionieren Kennzeichen in
 * Österreich?"); such a sentence names no plate. [named] are the countries it says the plate is from or the car is in.
 * [country] is one with regions that is all it says ("Österreich"): its place is still to be named.
 */
data class Resolution(
    val attempts: List<Attempt>, val chosen: Attempt?, val ambiguous: Attempt?, val question: String? = null, val named: List<String> = emptyList(),
    val country: String? = null,
) {
    val match: Region? get() = (chosen?.result as? ParseResult.Match)?.region

    /** Whether something was read as a plate that the countries asked so far do not know: [FormatSearch.elsewhere] may. */
    val isOpen: Boolean get() = chosen == null && ambiguous == null && attempts.isNotEmpty()

    /** What was read as a plate; the first is what a message names. */
    val readings: List<String> get() = attempts.map { it.reading.text }.distinct()

    /** Where the plate is from if the countries asked so far do not know it (see [FormatSearch.elsewhere]); null if they do, or if nobody does. */
    fun elsewhere(countries: List<Country>, selected: String, home: String?, spoken: Boolean, parserOf: (Country) -> PlateParser): Elsewhere? {
        if (!isOpen) return null
        if (country != null) return countries.firstOrNull { it.code == country }?.let { Elsewhere.Written(listOf(it)) }
        // "AB-123-CD Frankreich": the country is said, only its plate shows no code.
        countries.firstOrNull { it.code in named && readings.any(parserOf(it)::mayBeWithoutCode) }?.let { return Elsewhere.Written(listOf(it)) }
        val found = FormatSearch.elsewhere(readings, countries, selected, home, spoken, parserOf)
        if (found !is Elsewhere.Known || found.result !is ParseResult.Match || attempts.none { it.isUnsure }) return found
        val isWhole = readings.any { parserOf(found.country).read(it, spoken = spoken).how == How.WHOLE }
        return if (isWhole) found else found.copy(result = ParseResult.Ambiguous(listOf(found.result.region)))
    }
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
        val found = sentences.mapNotNull { search.find(it) }.ifEmpty { if (fuzzy && search.country == null) sentences.mapNotNull { search.guess(it) } else emptyList() }
        val chosen = found.firstOrNull { it.wholeCountry || it.result is ParseResult.Match }
        return Resolution(search.attempts.distinct(), chosen, found.firstOrNull { it.result is ParseResult.Ambiguous }, named = sentences.flatMap { it.origins + it.locations }.distinct(), country = search.country)
    }

    private class Search(
        private val selected: String, private val aliases: CountryAliases, private val parsers: Map<String, PlateParser>,
        private val spoken: Boolean, private val hasRegions: (String) -> Boolean,
    ) {
        val attempts = mutableListOf<Attempt>()

        /** The first country with regions that a sentence says and nothing else. */
        var country: String? = null
            private set

        private inner class Hit(val attempt: Attempt, val strength: Int, val isName: Boolean = false) {
            fun recorded() = attempt.also { attempts += it }
        }

        /** What [sentence] says; a whole plate counts most, then a code beside its own place, then the rest. */
        fun find(sentence: Sentence): Attempt? {
            sentence.seenCountry?.let { code ->
                val attempt = Attempt(sentence.heard, Spoken(code, sentence.heard), code, null, wholeCountry = !hasRegions(code))
                attempts += attempt
                if (!attempt.wholeCountry && country == null) country = code
                return attempt.takeIf { it.wholeCountry }
            }
            val plate = plate(sentence)
            if (plate != null && plate.strength >= SURE) return plate.recorded()
            if (plate != null && plate.strength == DOUBTFUL) withPlaceElsewhere(sentence)?.let { return it.recorded() }
            val here = (sentence.origins + sentence.locations + selected).distinct()
            here.firstNotNullOfOrNull { withItsPlace(sentence, it) }?.takeIf { plate == null || !it.isPartOf(plate) }?.let { return it.recorded() }
            if (plate != null && plate.strength >= LIKELY) return plate.recorded()
            val elsewhere = (parsers.keys - here.toSet()).mapNotNull { withItsPlace(sentence, it) }
            // "FR Freiburg" is one in Germany and one in Switzerland: the code is left to look up, which asks for the country.
            if (elsewhere.size > 1 && plate == null) attempts += elsewhere[0].attempt.copy(result = null)
            return (elsewhere.singleOrNull() ?: plate ?: unlisted(sentence))?.recorded()
        }

        /**
         * "Wien AB 123" is a whole plate in Austria; of the selected country only its end could be one. Null if several
         * countries know such a plate.
         */
        private fun withPlaceElsewhere(sentence: Sentence): Hit? {
            val segments = sentence.segments.filter { (it.place == Place.ALONE || it.place == Place.ANNOUNCED) && it.words[0].length > PlateParser.MAX_CODE }
            return segments.flatMap { s -> (parsers.keys - selected).mapNotNull { hit(sentence, s, it, it) } }.filter { it.strength == SURE }.distinctBy { it.attempt.countryCode }.singleOrNull()
        }

        /** Whether the code is a word of what [other] was read from ("Stadtverband außer Völklingen (VK)"). */
        private fun Hit.isPartOf(other: Hit) = attempt.reading.text in other.attempt.reading.text.split(PlateParser.TOKEN_SPLIT) && other.isName

        /** The plate of [sentence]: of the country it is said to be from, else of the one the car is in or the selected one, else of one named by its code. */
        private fun plate(sentence: Sentence): Hit? {
            sentence.withCountries?.let { hit(sentence, it, selected, null) }?.let { return it }
            val own by lazy { inCountry(sentence, selected, isOrigin = false) }
            sentence.origins.forEach { code ->
                val hit = inCountry(sentence, code, isOrigin = true)
                // "Urlaub Holland M AB 123": without a word like "aus" a whole plate of the selected country is not from there.
                val isOwn = code in sentence.besides && hit != null && hit.strength < SURE && own.let { it != null && it.strength >= SURE }
                if (hit != null && !isOwn) return hit
            }
            // "Das Auto in Österreich hat das Kennzeichen M AB 123": where the car is does not say whose plate it has.
            val near = sentence.locations.map { inCountry(sentence, it, isOrigin = false) } + own + sentence.nearby.filter(hasRegions).map { inCountry(sentence, it, isOrigin = false) }
            return near.filterNotNull().maxByOrNull { it.strength } ?: byCode(sentence)
        }

        private fun withItsPlace(sentence: Sentence, code: String): Hit? {
            val region = parsers[code]?.let { sentence.codeWithItsPlace(it) } ?: return null
            return Hit(Attempt(sentence.heard, Spoken(code.takeIf { it != selected }, region.code), code, ParseResult.Match(region)), LIKELY)
        }

        /** A code of the selected country in a plate that no format lists, if it is no plate of another country either. */
        private fun unlisted(sentence: Sentence): Hit? {
            val parser = parsers[selected] ?: return null
            for (segment in sentence.wholeTexts.filter { it.mayBeUnlisted }) {
                val region = parser.codeOfUnlisted(segment.words) ?: continue
                // Written like the plates of another country, or that and a code behind it ("AB-123-CD 75").
                val front = segment.words.dropLast(1).joinToString(" ")
                if (parsers.values.any { it.matchesFormat(segment.text) || it.matchesFormat(front) && it.isWholePlate(segment.words) }) continue
                // Letters run together are a weak reading: "CBR 7C" is Polish, not C-BR of Chemnitz.
                val isElsewhere = sentence.isQuestion || parsers.values.any { it != parser && it.read(segment.text, spoken = spoken).how.let { how -> how != null && how != How.TOGETHER } }
                val result = if (isElsewhere) ParseResult.Ambiguous(listOf(region)) else ParseResult.Match(region)
                return Hit(Attempt(sentence.heard, Spoken(null, segment.text), selected, result), LIKELY)
            }
            return null
        }

        private fun inCountry(sentence: Sentence, code: String, isOrigin: Boolean): Hit? {
            if (code != selected && !hasRegions(code)) return wholeCountry(sentence, code, isOrigin)
            var offered: Hit? = null
            for (segment in sentence.segments) {
                val hit = hit(sentence, segment, code, code.takeIf { it in sentence.origins || it in sentence.locations || it in sentence.nearby }) ?: continue
                // After a doubtful hit only a plate with its number is better.
                if (hit.strength > DOUBTFUL && (offered == null || segment.looksLikePlate)) return hit
                if (offered == null) offered = hit
            }
            return offered
        }

        private fun hit(sentence: Sentence, segment: Segment, code: String, named: String?): Hit? {
            val parser = parsers[code] ?: return null
            val (result, how) = parser.read(segment.text, spoken = spoken)
            val attempt = Attempt(sentence.heard, Spoken(named, segment.text), code, result, isUnsure = segment.isUnsure)
            if (how == null) { if (segment.standsAlone) attempts += attempt; return null }
            return when (segment.verdict(how)) {
                Verdict.LEAVE -> null
                Verdict.TAKE -> Hit(attempt, if (how == How.WHOLE) SURE else if (how == How.TOGETHER || how == How.SERIES || how == How.PART_OF_NAME) LIKELY - 1 else LIKELY, isName = how == How.NAME)
                Verdict.OFFER -> Hit(attempt.copy(result = ParseResult.Ambiguous((result as? ParseResult.Ambiguous)?.candidates ?: listOf((result as ParseResult.Match).region))), DOUBTFUL)
            }
        }

        /** A country without regions: a plate that is said to be from there, or one written like its plates in a car that is there. */
        private fun wholeCountry(sentence: Sentence, code: String, isOrigin: Boolean): Hit? {
            val parser = parsers[code] ?: return null
            val isUnsure = code in sentence.besides
            val plate = sentence.segments.firstOrNull { s ->
                s.mayBeAnyPlate && (parser.matchesFormat(s.text) || isOrigin && !(isUnsure && parsers.values.any { it.isWholePlate(s.words) }))
            } ?: return null
            return Hit(Attempt(sentence.heard, Spoken(code, plate.text), code, null, wholeCountry = true), if (parser.matchesFormat(plate.text)) SURE else LIKELY)
        }

        /** "D M AB 123", "1-ABC-123 B": the letters of the country in front of or behind a plate. Only where the text is no plate with them. */
        private fun byCode(sentence: Sentence): Hit? {
            for (segment in sentence.wholeTexts) {
                val words = segment.words
                // Where Spain is selected, "A 3816 S" is an old Spanish plate just as well as one of Austria.
                if (parsers[selected]?.mayBeWithoutCode(segment.text) == true) continue
                for ((letters, rest) in listOf(words.first() to words.drop(1), words.last() to words.dropLast(1))) {
                    if (rest.none { w -> w.any { it.isDigit() } }) continue
                    val code = aliases.byCode(SpokenInput.fold(letters)).singleOrNull() ?: continue
                    val parser = parsers[code] ?: continue
                    // "DE M AB 123" names Germany, but "DE AB 123" is a plate of Dessau and "B 123 ABC" one of Bucharest, not of Belgium.
                    val isWhole = parser.isWholePlate(words)
                    if (!isWhole && parsers.values.any { it.isWholePlate(words) }) continue
                    // "C 3613 L" is written like an old Spanish plate, so it need not be "C 3613" of Luxembourg.
                    if (!isWhole && letters == words.last() && parsers.values.any { it.matchesFormat(segment.text) }) continue
                    val text = (if (isWhole) words else rest).joinToString(" ")
                    if (!hasRegions(code)) {
                        // "L 1234" is a plate of Luxembourg with or without its letter, but L is Leipzig too: that is asked.
                        if (parser.matchesFormat(segment.text) && parsers.values.any { it.isCodeWithNumber(segment.text) }) continue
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
            val codes = (sentence.origins + sentence.locations + selected + sentence.nearby).filter { hasRegions(it) }.distinct()
            val spelling = SpokenInput.announcesSpelling(sentence.heard)
            for (isSpelled in listOf(false, true)) for (code in codes) for (segment in sentence.wholeTexts) {
                if (!segment.standsAlone || isSpelled && !segment.maySpell) continue
                val parser = parsers[code] ?: continue
                // "Département 75" is not D for the word: another country knows it as it is.
                if (parsers.any { (other, it) -> other !in codes && it.read(segment.text, spoken = spoken).how.let { how -> how != null && how != How.PART_OF_NAME } }) continue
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
