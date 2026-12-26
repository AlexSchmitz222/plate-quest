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
            "NL" to listOf("holland", "nederland", "niederlande", "niederlanden", "pays-bas"),
            "CZ" to listOf("czech republic", "tschechische republik", "tschechischen republik", "tschechei", "cesko", "ceska republika"),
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
        "einem", "neues", "noch", "kurzel", "kuerzel", "ortskurzel", "ortskennzeichen", "buchstabiert", "buchstabiere", "buchstabieren", "buchstabe", "buchstaben",
        // English
        "plate", "plates", "licence", "license", "number", "registration", "car", "the", "an", "is", "its", "for", "of", "with", "please", "just", "saw", "seen", "see", "got", "have",
        "another", "code", "letter", "letters", "spell", "spelled", "spelt", "spelling",
        // French, Spanish, Italian, Dutch
        "plaque", "immatriculation", "numero", "voiture", "les", "une", "est", "pour", "matricula", "placa", "coche", "targa", "macchina", "kenteken", "nummerbord", "auto",
    )

    /** Filler only in front of the plate: behind it they belong to a name ("Innsbruck Land"). */
    private val FILLER_IN_FRONT = setOf("land", "staat", "ort", "country", "town")

    /** Words that announce the plate: what follows the last one is it, whatever was said before. */
    private val PLATE_WORDS = setOf(
        "kennzeichen", "autokennzeichen", "nummernschild", "kurzel", "kuerzel", "ortskurzel", "ortskennzeichen", "buchstabiert", "buchstabiere",
        "plate", "spelled", "spelt", "plaque", "matricula", "targa", "kenteken",
    )

    /** Words that announce spelling. */
    private val SPELLING_WORDS = setOf("buchstabiert", "buchstabiere", "buchstabieren", "buchstabe", "buchstaben", "spell", "spelled", "spelt", "spelling")

    /** Words that may stand in front of a country ("in Luxemburg", "from Austria"). */
    private val BEFORE_COUNTRY = setOf("in", "aus", "from", "nach", "en", "au", "de", "uit", "z")

    /** Words between those and the country ("aus dem Land Österreich", "in the country Austria"). */
    private val COUNTRY_WORDS = setOf("land", "staat", "country", "dem", "der", "den", "the")

    /** "M wie Martha", "M for Mike", "M as in Mike". */
    private val LIKE = setOf("wie", "for", "like", "comme")

    /** What makes a sentence about plates a question on how they are built. */
    private val QUESTION = setOf("wie", "how", "erklare", "erklaere", "explain", "comment")
    private val BUILT = setOf(
        "funktionieren", "funktioniert", "aufgebaut", "aufbau", "aussehen", "sehen", "sieht", "gehen", "work", "works", "built", "look", "structured", "erklare", "erklaere", "explain", "fonctionnent",
    )
    private val SMALL_WORDS = setOf("do", "does", "are", "sind", "werden", "denn", "eigentlich", "aus", "auf", "me", "mir", "how", "les", "a", "un")
    private val ANY_PLATE = setOf("kennzeichen", "autokennzeichen", "nummernschild", "nummernschilder", "plate", "plates", "plaques")

    /** Lower case, no diacritics (ö is o and oe both reachable through the aliases), no punctuation: one space between the words. */
    fun fold(text: String): String {
        val plain = Normalizer.normalize(text.lowercase(Locale.ROOT).replace("ß", "ss").replace("æ", "ae"), Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        return plain.split(TOKEN_SPLIT).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /**
     * The readings of [input], best first: with a country named in it, without one, as it was said.
     * [isPlate] says whether words are a whole plate of a country (null: of any) that starts with one of its
     * codes. Some codes are filler words too (OF, SAW, EIN, WAR): they stay when what follows makes them a plate.
     */
    fun interpret(input: String, aliases: CountryAliases, isPlate: (String?, List<String>) -> Boolean = { _, _ -> false }): List<Spoken> {
        val original = input.trim()
        val said = original.split(TOKEN_SPLIT).filter { it.isNotEmpty() }
        if (said.isEmpty()) return listOf(Spoken(null, original))
        val tokens = withoutExamples(said)
        val readings = mutableListOf<Spoken>()
        val trimmed = trimFiller(tokens) { isPlate(null, it) }
        val body = trimmed.ifEmpty { tokens }
        // A country named in full comes first; one named only by its code ("B", "L", "DE") comes after the plain reading,
        // because "B AB 1234" is a plate of Berlin before it is a Belgian one.
        val withCountry = withCountry(body, tokens.subList(0, endOfPlate(tokens)).ifEmpty { tokens }, aliases, isPlate)
        // "Das Auto da vorne hat das Kennzeichen M AB 123": what was said before it is no plate, unless it has digits. With
        // its country this comes first: "da vorne ... aus Deutschland" must not be read as DA, Darmstadt. Without one it
        // waits for the readings that know the country ("Wien Kennzeichen Österreich").
        val (located, plain) = announced(tokens, aliases, isPlate).partition { it.countryCode != null }
        readings += located
        readings += withCountry.filterNot { it.byCode }
        readings += plain
        if (trimmed.isNotEmpty() && trimmed.size < said.size) readings += Spoken(null, trimmed.joinToString(" "))
        readings += Spoken(null, original)
        readings += withCountry.filter { it.byCode }
        return readings.distinct()
    }

    /** Whether the sentence says that it spells the code. */
    fun announcesSpelling(input: String): Boolean = fold(input).split(' ').any { it in SPELLING_WORDS }

    /** Whether the sentence asks how plates are built. One with digits is a plate, whatever is said around it. */
    fun isPlateQuestion(input: String): Boolean {
        val words = fold(input).split(' ')
        return words.none { w -> w.any { it.isDigit() } } && words.any { it in QUESTION } && words.any { it in BUILT } && words.any { it in ANY_PLATE }
    }

    /**
     * The country a question like "Wie funktionieren Kennzeichen in Österreich?" is about, [selected] if it names
     * none. Null if it is no such question or has words that are not understood ("in Atlantis"): maybe a country
     * the app does not have, which must not be answered with another one.
     */
    fun plateQuestion(input: String, selected: String, aliases: CountryAliases): String? {
        if (!isPlateQuestion(input)) return null
        val words = fold(input).split(' ')
        return countryIn(words, aliases) ?: selected.takeIf { words.all { it in QUESTION || it in BUILT || it in ANY_PLATE || it in FILLER || it in SMALL_WORDS } }
    }

    /** The only country named anywhere in the folded [words], or null. */
    private fun countryIn(words: List<String>, aliases: CountryAliases): String? {
        for (n in 3 downTo 1) words.windowed(n).map { aliases.byName(it.joinToString(" ")) }.filter { it.size == 1 }.flatten().distinct().let { if (it.isNotEmpty()) return it.singleOrNull() }
        return null
    }

    /** "M wie Martha B wie Berta 12" without the examples: "MB 12", the letters spelled that way belong together. */
    private fun withoutExamples(tokens: List<String>): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        var spelling = false
        while (i < tokens.size) {
            val example = when {
                tokens[i].length != 1 || !tokens[i][0].isLetter() -> 0
                fold(tokens.getOrElse(i + 1) { "" }) in LIKE -> 2
                fold(tokens.getOrElse(i + 1) { "" }) == "as" && fold(tokens.getOrElse(i + 2) { "" }) == "in" -> 3
                else -> 0
            }
            // Only a word with that letter is an example of it.
            val word = tokens.getOrNull(i + example)
            val spelled = example > 0 && word != null && fold(word).startsWith(fold(tokens[i]))
            if (spelled && spelling) out[out.lastIndex] = out.last() + tokens[i] else out += tokens[i]
            spelling = spelled
            i += if (spelled) example + 1 else 1
        }
        return out
    }

    /**
     * What follows the last word that announces a plate. A country behind the plate is the plate's; one named before the
     * word may only say where the car is ("in Deutschland ... das Kennzeichen W 1234 aus Österreich"), so it counts when
     * there is none behind.
     */
    private fun announced(tokens: List<String>, aliases: CountryAliases, isPlate: (String?, List<String>) -> Boolean): List<Spoken> {
        val at = tokens.indexOfLast { fold(it) in PLATE_WORDS }
        if (at <= 0 || at == tokens.lastIndex || tokens.take(at).any { t -> t.any { it.isDigit() } }) return emptyList()
        val said = tokens.drop(at + 1)
        val plate = trimFiller(said) { isPlate(null, it) }
        // "Zürich ist das Kennzeichen in der Schweiz": only a country follows, the plate was said before.
        if (plate.isEmpty() || isOnlyCountry(plate.map { fold(it) }, aliases)) return emptyList()
        val behind = withCountry(plate, said.subList(0, endOfPlate(said)), aliases, isPlate).filterNot { it.byCode }
        if (behind.isNotEmpty()) return behind + Spoken(null, plate.joinToString(" "))
        val before = countryIn(tokens.take(at).map { fold(it) }, aliases)
        return listOf(Spoken(before, trimFiller(said) { isPlate(before, it) }.joinToString(" ")))
    }

    /** Whether the folded [words] are the name of a country and nothing else than what may stand in front of it. */
    private fun isOnlyCountry(words: List<String>, aliases: CountryAliases): Boolean {
        val name = words.drop(if (words[0] in BEFORE_COUNTRY) 1 else 0).dropWhile { it in COUNTRY_WORDS }
        return name.isNotEmpty() && aliases.byName(name.joinToString(" ")).isNotEmpty()
    }

    /** Where the filler words at the end begin. */
    private fun endOfPlate(tokens: List<String>): Int = tokens.indexOfLast { fold(it) !in FILLER } + 1

    /** Without the filler words at both ends; the ones in front go only as long as they do not start a plate. */
    private fun trimFiller(tokens: List<String>, isPlate: (List<String>) -> Boolean): List<String> {
        val to = endOfPlate(tokens)
        var from = 0
        // Checked with the end too: the last letters of a Romanian plate may be a filler word ("IS 12 CAR").
        while (from < to && fold(tokens[from]).let { it in FILLER || it in FILLER_IN_FRONT }) {
            if (isPlate(tokens.drop(from))) return tokens.drop(from)
            if (isPlate(tokens.subList(from, to))) break
            from++
        }
        return tokens.subList(from, to)
    }

    /** [tokens] are the words without filler, [untrimmed] still has the ones in front: they may be a code of the country named at the end. */
    private fun withCountry(
        tokens: List<String>, untrimmed: List<String>, aliases: CountryAliases, isPlate: (String?, List<String>) -> Boolean,
    ): List<Spoken> {
        val found = mutableListOf<Spoken>()
        fun trimFor(code: String, words: List<String>) = trimFiller(words) { isPlate(code, it) }.joinToString(" ")
        val folded = tokens.map { fold(it) }
        // A name at the start (after "in"/"from") or at the end; longest first.
        val leading = if (folded[0] in BEFORE_COUNTRY) 1 + folded.drop(1).takeWhile { it in COUNTRY_WORDS }.size else 0
        for (skip in setOf(0, leading)) {
            if (skip > 0 && tokens.size < skip + 2) continue
            for (n in minOf(3, tokens.size - skip - 1) downTo 1) {
                val codes = aliases.byName(folded.subList(skip, skip + n).joinToString(" "))
                if (codes.size == 1) found += Spoken(codes.single(), trimFor(codes.single(), tokens.drop(skip + n)))
            }
        }
        for (n in minOf(3, tokens.size - 1) downTo 1) {
            val codes = aliases.byName(folded.takeLast(n).joinToString(" "))
            if (codes.size != 1) continue
            // "OF AB 123 aus Deutschland": the word in front of the country is no part of the plate either.
            var words = untrimmed.dropLast(n)
            while (words.size > 1 && fold(words.last()) in COUNTRY_WORDS) words = words.dropLast(1)
            if (words.size > 1 && fold(words.last()) in BEFORE_COUNTRY) words = words.dropLast(1)
            found += Spoken(codes.single(), trimFor(codes.single(), words))
        }
        // A code ("DE", "L") only counts in front of something that has digits, so that spelled letters stay letters.
        val rest = tokens.drop(1)
        if (rest.any { t -> t.any { it.isDigit() } }) aliases.byCode(folded[0]).singleOrNull()?.let {
            // "DE M AB 123" names Germany, but "DE AB 123" is a plate of Dessau.
            found += Spoken(it, (if (isPlate(it, tokens)) tokens else rest).joinToString(" "), byCode = true)
        }
        val restEnd = tokens.dropLast(1)
        if (restEnd.any { t -> t.any { it.isDigit() } } && tokens.size > 1 && tokens.last().all { it.isLetter() }) {
            aliases.byCode(folded.last()).singleOrNull()?.let { found += Spoken(it, trimFor(it, untrimmed.dropLast(1)), byCode = true) }
        }
        return found.filter { it.text.isNotBlank() }
    }

    private val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")
}

/** One try of the resolver: what was heard, how it was read and what the parser made of it (for the voice check page). */
data class Attempt(val heard: String, val reading: Spoken, val countryCode: String, val result: ParseResult?, val wholeCountry: Boolean = false)

/**
 * The outcome of a spoken sentence with every try that led to it. [question] is the country whose plates the sentence
 * asks about ("Wie funktionieren Kennzeichen in Österreich?"); such a sentence names no plate.
 */
data class Resolution(val attempts: List<Attempt>, val chosen: Attempt?, val ambiguous: Attempt?, val question: String? = null) {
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
        alternatives.firstNotNullOfOrNull { SpokenInput.plateQuestion(it, selected, aliases) }?.let { return Resolution(emptyList(), null, null, it) }
        if (alternatives.any { SpokenInput.isPlateQuestion(it) }) return Resolution(emptyList(), null, null)
        val attempts = mutableListOf<Attempt>()
        // Without a named country a plate of any country keeps its first word: cut down, "SAW AB 12" would be an Austrian "A".
        val isPlate = { code: String?, words: List<String> ->
            if (code != null) parsers[code]?.isWholePlate(words) == true else parsers.values.any { it.isWholePlate(words) }
        }
        for (heard in alternatives.filter { it.isNotBlank() }) for (reading in SpokenInput.interpret(heard, aliases, isPlate)) {
            val code = reading.countryCode ?: selected
            val parser = parsers[code] ?: continue
            if (reading.countryCode != null && !hasRegions(code)) { attempts += Attempt(heard, reading, code, null, wholeCountry = true); continue }
            attempts += Attempt(heard, reading, code, parser.parse(reading.text, fuzzy))
        }
        // Nothing fits: maybe it was spelled with words no alphabet has. A guess, so it is only offered, and not for typed text.
        if (fuzzy && attempts.all { it.result is ParseResult.NotFound }) {
            attempts += attempts.distinctBy { it.heard }.mapNotNull { a ->
                parsers.getValue(a.countryCode).parseInitials(a.reading.text, SpokenInput.announcesSpelling(a.heard))
                    .takeIf { it is ParseResult.Ambiguous }?.let { a.copy(result = it) }
            }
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
