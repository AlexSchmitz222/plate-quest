// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import io.github.alexschmitz222.platequest.core.SpokenInput.fold
import java.util.Collections

/**
 * Finds the words in a sentence that may be its plate ("Das Auto da vorne hat das Kennzeichen M AB 123 aus
 * Deutschland"), and the countries it names.
 *
 * Nearly every short word is the code of some place, so nothing is taken only because it is one. A code counts as a
 * whole plate, with a number, spelled, or as all there is besides filler words; and an ordinary word ("da", "in", "rot")
 * only where nothing else can be meant. [parsers] are those of all countries, [whole] is the one of the selected country
 * if it has no regions: then its plates are found by how they are written.
 */
internal class Sentence(val heard: String, aliases: CountryAliases, private val parsers: Collection<PlateParser>, private val whole: PlateParser? = null) {
    private val said: List<String> = heard.split(SpokenInput.TOKEN_SPLIT).filter { it.isNotEmpty() }
    private val tokens: List<String> = withoutExamples(said)

    /** Capitals tell a code from a word, unless everything is written in them. */
    private val capitalsTell = heard.any { it.isLowerCase() } || tokens.size <= PlateParser.MAX_CODE

    /** Countries a plate is said to be from, the last one first: behind the plate it is the plate's own. */
    val origins: List<String>

    /** Countries the car is said to be in; the plate may be from another one. */
    val locations: List<String>

    /** The words, with null where a country was named: a plate does not go on behind it. */
    private val words: List<String?>

    init {
        val from = mutableListOf<String>()
        val within = mutableListOf<String>()
        val rest = mutableListOf<String?>()
        var i = 0
        while (i < tokens.size) {
            val named = countryAt(i, aliases)
            if (named == null) rest += tokens[i++] else {
                (if (named.isLocation) within else from) += named.code
                rest += null
                i = named.end
            }
        }
        origins = from.reversed().distinct()
        locations = within.reversed().distinct() - from.toSet()
        // A country is all there is ("Österreich"): then it is a text like any other.
        words = if (rest.all { it == null }) tokens else rest
    }

    private class Named(val code: String, val isLocation: Boolean, val end: Int)

    /** The country named at [from], with the words in front of its name ("aus dem Land Österreich"). */
    private fun countryAt(from: Int, aliases: CountryAliases): Named? {
        val folded = tokens.drop(from).take(MAX_COUNTRY_WORDS).map { fold(it) }
        val preposition = folded[0].takeIf { it in SpokenInput.IN_COUNTRY || it in SpokenInput.FROM_COUNTRY }
        // "Innsbruck Land Österreich": here the word belongs to the place in front of it.
        if (from > 0 && folded[0] == "land" && parsers.any { it.read(tokens[from - 1] + " " + tokens[from]).how == How.NAME }) return null
        val name = (if (preposition == null) 0 else 1).let { n -> n + folded.drop(n).takeWhile { it in SpokenInput.COUNTRY_WORDS }.size }
        for (start in setOf(name, 0)) for (n in 3 downTo 1) {
            if (start + n > folded.size) continue
            aliases.byName(folded.subList(start, start + n).joinToString(" ")).singleOrNull()?.let { return Named(it, preposition in SpokenInput.IN_COUNTRY, from + start + n) }
        }
        return null
    }

    /** The parts to look at in turn; the first that is a plate is the plate. */
    val segments: List<Segment> by lazy {
        val isAnnounced = words.any { it != null && fold(it) in SpokenInput.PLATE_WORDS }
        (if (isAnnounced) announced() else plain()).distinctBy { Triple(it.text, it.place, it.accepts) }
    }

    /** The text with the countries still in it, for a place that has one in its name ("Sächsische Schweiz", "Diplomaten Österreich"). */
    val withCountries: Segment? by lazy {
        if (words.none { it == null }) null else segment(trim(tokens), Place.FILLED, setOf(How.NAME, How.PART_OF_NAME))
    }

    /** What a word nearly heard or spelled with unknown names may be in: everything that says something, not parts of it. */
    val wholeTexts: List<Segment> get() = segments.filter { it.place == Place.ALONE || it.place == Place.ANNOUNCED || it.place == Place.FILLED }

    /** Without a word like "Kennzeichen": all that is no filler, else the plates in the sentence. */
    private fun plain(): List<Segment> {
        val runs = runs(words)
        val texts = runs.map { trim(it) }.filter { it.isNotEmpty() }
        val out = mutableListOf<Segment?>()
        if (texts.size == 1) out += segment(texts.single(), if (texts.single().size == words.count { it != null }) Place.ALONE else Place.FILLED)
        // As it was said: a filler word may be the code itself ("IS 12", "OF"), but "I saw 75" is a sentence.
        if (runs.size == 1 && runs.single().size <= 2) out += segment(runs.single(), Place.ALONE)
        out += runs.flatMap { plates(it) }
        if (texts.size <= 1) out += runs.map { segment(trimAround(it), Place.AROUND) }
        out += runs.flatMap { codesWithNumber(it) }
        out += runs.flatMap { run -> windows(run) { isSpelled(it) } }.map { segment(it, Place.AROUND, setOf(How.SPELLED)) }
        return out.filterNotNull()
    }

    /** With such a word: what stands behind the last one and in front of it, then the same for the one before, then a plate anywhere. */
    private fun announced(): List<Segment> {
        val at = words.indices.filter { i -> words[i]?.let { fold(it) } in SpokenInput.PLATE_WORDS }
        val out = mutableListOf<Segment?>()
        for (n in at.indices.reversed()) {
            val behind = runs(words.subList(at[n] + 1, at.getOrNull(n + 1) ?: words.size))
            val before = runs(words.subList(if (n == 0) 0 else at[n - 1] + 1, at[n])).lastOrNull().orEmpty()
            out += around(before, behind, isOnly = at.size == 1)
        }
        val runs = runs(words)
        out += runs.flatMap { plates(it, Place.NEAR) }
        out += runs.flatMap { codesWithNumber(it) }.filter { !it.afterArticle }
        return out.filterNotNull()
    }

    /** What may be the plate [before] and [behind] a word like "Kennzeichen"; [isOnly] says that there is no other one. */
    private fun around(before: List<String>, behind: List<List<String>>, isOnly: Boolean): List<Segment?> {
        val out = mutableListOf<Segment?>()
        val count = words.count { it != null }
        val texts = behind.map { trim(it, SpokenInput.LINKS) }.filter { it.isNotEmpty() }
        val place = if (count == 1 + (texts.singleOrNull()?.size ?: 0)) Place.ALONE else Place.ANNOUNCED
        // "Das Kennzeichen da vorne ist MB".
        val afterIs = behind.mapNotNull { run -> run.indexOfLast(::isCopula).takeIf { it >= 0 }?.let { trim(run.drop(it + 1)) } }.filter { it.isNotEmpty() && it !in texts }
        fun behind(accepts: Set<How>) = texts.map { segment(it, place, accepts) } + afterIs.map { segment(it, Place.NEAR, accepts) }

        // A plate with its number, then "MB ist das Kennzeichen von München", then the names behind the word.
        out += behind(Segment.WITH_NUMBER)
        // "Kennzeichen see": a filler word may be the code itself, as without the word in front.
        if (count == 2 && behind.singleOrNull()?.size == 1) out += segment(behind.single(), Place.ALONE)
        out += behind.flatMap { plates(it, Place.NEAR) }
        val verb = before.indexOfLast(::isCopula)
        if (verb > 0 && before.drop(verb + 1).all { fold(it) in SpokenInput.FILLER }) out += trim(before.take(verb)).takeUnless(::isWords)?.let { segment(it, Place.ANNOUNCED) }
        out += behind(Segment.ANY)
        // The start of what follows: "MB vom roten Auto", "Bad Tölz da vorne".
        out += (texts + afterIs).filterNot(::isKnown).flatMap { text ->
            (text.size - 1 downTo 1).filterNot { goesOn(text, it) }.map { segment(text.take(it), Place.NEAR, Segment.ANY - How.TOGETHER) }
        }
        // All that stands in front of the word, or the code right in front of it ("Da ist ein MB Kennzeichen").
        val front = trim(before, SpokenInput.LINKS)
        val frontPlace = if (count == 1 + front.size) Place.ALONE else if (texts.isEmpty() && isOnly) Place.ANNOUNCED else Place.NEAR
        if (!isKindOfPlate(front) && (frontPlace == Place.ALONE || !isWords(front))) out += segment(front, frontPlace)
        val last = front.takeLast(1)
        if (last.any { isInCapitals(it) || capitalsTell && it.length == 1 && it[0].isUpperCase() } && !isKindOfPlate(last) && front.getOrNull(front.size - 2)?.let(::isPlatePart) != true) {
            out += segment(last, Place.NEAR, setOf(How.CODE))
        }
        return out
    }

    private fun isKindOfPlate(words: List<String>) = words.size == 1 && OrdinaryWords.isKindOfPlate(fold(words[0]))

    private fun segment(words: List<String>, place: Place, accepts: Set<How> = Segment.ANY): Segment? {
        if (words.isEmpty()) return null
        return Segment(words, place, accepts, ::isOrdinary, afterArticle = wordBefore(words, tokens)?.let { fold(it) } in SpokenInput.ARTICLES)
    }

    /** The word in front of [part] in [words]. */
    private fun wordBefore(part: List<String>, words: List<String>): String? = words.getOrNull(Collections.indexOfSubList(words, part) - 1)

    private fun runs(words: List<String?>): List<List<String>> {
        val out = mutableListOf(mutableListOf<String>())
        for (word in words) if (word == null) out += mutableListOf<String>() else out.last() += word
        return out.filter { it.isNotEmpty() }
    }

    /** Whether [word] is an everyday word here. In capitals it is a code. */
    private fun isOrdinary(word: String, withNumber: Boolean): Boolean {
        val folded = fold(word)
        if (folded !in OrdinaryWords && folded !in SpokenInput.FILLER) return false
        return !isInCapitals(word) && !(capitalsTell && word.length == 1 && word[0].isUpperCase() && isLetterCode(word, withNumber))
    }

    /** A single capital is a code, but "A" and "I" are English words too: they are codes in front of a number or of "ist das Kennzeichen", or where no such word stands. */
    private fun isLetterCode(letter: String, withNumber: Boolean): Boolean = when {
        withNumber || letter != "A" && letter != "I" || tokens.getOrNull(tokens.indexOf(letter) + 1)?.let(::isCopula) == true -> true
        else -> if (letter == "A") tokens[0] != letter else tokens.last() == letter
    }

    private fun isCodeInCapitals(word: String) = isInCapitals(word) && parsers.any { it.hasCode(word) }

    private fun isCopula(word: String) = fold(word) in SpokenInput.IS && !isCodeInCapitals(word)

    /** Nothing but everyday words: "Da ist ein Kennzeichen" does not ask for Darmstadt. */
    private fun isWords(words: List<String>) = words.all { w -> w.all { it.isLetter() } && isOrdinary(w, false) }

    /** Written as a code: two capitals or more, in a sentence that has other words. */
    private fun isInCapitals(word: String) = capitalsTell && word.length > 1 && word.all { it.isUpperCase() }

    /** Whether all of [words] mean something in some country: then a part of them is not what was meant ("Zell" of "Zell am See"). */
    private fun isKnown(words: List<String>) = parsers.any { p -> p.read(words.joinToString(" ")).how.let { it == How.WHOLE || it == How.NAME || it == How.CODE || it == How.SPELLED } }

    private fun isPlate(words: List<String>) = parsers.any { it.isWholePlate(words) }

    /**
     * Without the filler words (and [more]) at both ends. Some are codes too (OF, SAW, EIN, WAR): one stays when what
     * follows makes it a plate, but not a small one in front of capitals ("ein M A 123").
     */
    private fun trim(words: List<String>, more: Set<String> = emptySet()): List<String> {
        fun isFiller(word: String, extra: Set<String> = emptySet()) = fold(word).let { it in SpokenInput.FILLER || it in more || it in extra } && !isCodeInCapitals(word)
        val to = words.indexOfLast { !isFiller(it) } + 1
        var from = 0
        // "I saw MB": the "I" goes with the filler behind it; alone it is Innsbruck.
        fun isSubject(at: Int) = fold(words[at]) == "i" && at + 1 < to && isFiller(words[at + 1])
        // Checked with the end too: the last letters of a Romanian plate may be a filler word ("IS 12 CAR").
        while (from < to && (isFiller(words[from], SpokenInput.FILLER_IN_FRONT) || isSubject(from))) {
            val isWord = isSmallWordBefore(words[from], words.drop(from + 1))
            if (!isWord && isPlate(words.drop(from))) return words.drop(from)
            if (!isWord && isPlate(words.subList(from, to))) break
            from++
        }
        return words.subList(from, to)
    }

    /** "ein M A 123", "The plate is mb 12": a small word in front of a plate is no part of it, unless nothing tells them apart ("of ab 12"). */
    private fun isSmallWordBefore(word: String, rest: List<String>): Boolean {
        val next = rest.firstOrNull() ?: return false
        if (word.none { it.isLowerCase() } || !next.all { it.isLetter() }) return false
        val isSentence = heard.any { it.isUpperCase() } || fold(word) in SpokenInput.IS && word != tokens[0]
        return next.none { it.isLowerCase() } || isSentence && parsers.any { it.hasCode(next) } && rest.getOrNull(1)?.all { it.isDigit() } == true
    }

    /** Without the words that say where and when either; empty if there are none of them. */
    private fun trimAround(words: List<String>): List<String> {
        val isAround = { word: String -> fold(word).let { it in SpokenInput.AROUND || it in SpokenInput.FILLER || it in SpokenInput.LINKS } && !isInCapitals(word) }
        val inner = words.dropWhile(isAround).dropLastWhile(isAround)
        return if (inner == trim(words)) emptyList() else inner
    }

    /** The whole plates within [words]. */
    private fun plates(words: List<String>, place: Place = Place.AROUND): List<Segment> =
        windows(words) { w -> isOneCase(w) && (isPlate(w) || isPlateOfWhole(w)) }.filterNot { goesOn(words, it) || startsInNumber(words, it) }
            .mapNotNull { segment(it, place, Segment.WHOLE_ONLY) }.filter { !it.afterArticle || isPlate(it.words) }

    /** The codes with a number within [words] ("Da vorne fährt MB 12"): offered, for a car or a road is written like that too ("GT 3", "A 8"). */
    private fun codesWithNumber(words: List<String>): List<Segment> =
        windows(words) { isCodeWithNumber(it) }.filterNot { goesOn(words, it) }.mapNotNull { segment(it, Place.AROUND, setOf(How.NUMBER)) }

    private fun isPlateOfWhole(words: List<String>) = whole != null && whole.matchesFormat(words.joinToString(" ")) && words.any { w -> w.any { it.isLetter() } }

    /** Whether a plate goes on behind its first [end] words: "F AB 123" is not all of "F AB 123 CD 75", nor "CJ 12" of "CJ 12 ABC". */
    private fun goesOn(words: List<String>, end: Int): Boolean {
        val next = words.getOrNull(end) ?: return false
        if (next.all { it.isDigit() } || SpellingAlphabet.letterFor(next) != null && SpellingAlphabet.letterFor(words[end - 1]) != null) return true
        // A single letter behind the number may be the country's ("M AB 123 D").
        return isGroup(next) && (next.length > 1 || words.getOrNull(end + 1)?.all { it.isDigit() } == true)
    }

    private fun goesOn(words: List<String>, plate: List<String>) = goesOn(words, Collections.indexOfSubList(words, plate) + plate.size)

    /** "77 AB 12" of "0 77 AB 12". */
    private fun startsInNumber(words: List<String>, plate: List<String>) = plate[0][0].isDigit() && wordBefore(plate, words)?.all { it.isDigit() } == true

    /** Whether [word] looks like the letters of a plate: short, no everyday word, and in capitals where the text has some. */
    private fun isGroup(word: String) =
        word.length <= PlateParser.MAX_CODE && word.all { it.isLetter() } && (word.all { it.isUpperCase() } || heard.none { it.isUpperCase() }) && !isOrdinary(word, true)

    private fun isPlatePart(word: String) = isGroup(word) || word.all { it.isDigit() }

    /** The longest runs of [words] that pass [test], in the order they were said; none is part of another. */
    private fun windows(words: List<String>, test: (List<String>) -> Boolean): List<List<String>> {
        val out = mutableListOf<List<String>>()
        var end = 0
        for (from in words.indices) {
            val to = (minOf(words.size, from + MAX_PLATE_WORDS) downTo from + 1).firstOrNull { it > end && test(words.subList(from, it)) } ?: continue
            out += words.subList(from, to)
            end = to
        }
        return out
    }

    /** Letters of one plate are written alike: "B 12 kam mir entgegen" is not the Romanian "B 12 KAM". */
    private fun isOneCase(words: List<String>): Boolean {
        val letters = words.filter { w -> w.none { it.isDigit() } }
        if (letters.any { it.length > PlateParser.MAX_CODE }) return false
        return letters.all { w -> w.all { it.isUpperCase() } } || letters.all { w -> w.length <= 2 && w.all { it.isLowerCase() } && !isOrdinary(w, true) }
    }

    /** "MB 12", but not the "AB 12" of "SAW AB 12": in front of it stands no word that may be the code. */
    private fun isCodeWithNumber(words: List<String>): Boolean {
        if (words.size < 2 || words[0].any { it.isDigit() } || words.drop(1).any { w -> w.any { !it.isDigit() } }) return false
        return wordBefore(words, tokens)?.let(::isPlatePart) != true && parsers.any { it.hasCode(words[0]) }
    }

    /** "Martha Berta 12": two words of an alphabet or more, and a number. */
    private fun isSpelled(words: List<String>): Boolean {
        val names = words.takeWhile { w -> w.none { it.isDigit() } }
        return names.size in 2..PlateParser.MAX_CODE + PlateParser.MAX_SERIES && names.all { SpellingAlphabet.letterFor(it) != null } &&
            names.size < words.size && words.drop(names.size).all { w -> w.all { it.isDigit() } }
    }

    /** "M wie Martha B wie Berta 12" without the examples: "MB 12", the letters spelled that way belong together. */
    private fun withoutExamples(tokens: List<String>): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        var spelling = false
        while (i < tokens.size) {
            val example = when {
                tokens[i].length != 1 || !tokens[i][0].isLetter() -> 0
                fold(tokens.getOrElse(i + 1) { "" }) in SpokenInput.LIKE -> 2
                fold(tokens.getOrElse(i + 1) { "" }) == "as" && fold(tokens.getOrElse(i + 2) { "" }) == "in" -> 3
                else -> 0
            }
            // Only a word with that letter is an example of it, and none in "I like it".
            val word = tokens.getOrNull(i + example)
            val spelled = example > 0 && word != null && fold(word).let { it.startsWith(fold(tokens[i])) && it !in OrdinaryWords }
            if (spelled && spelling) out[out.lastIndex] = out.last() + tokens[i] else out += tokens[i]
            spelling = spelled
            i += if (spelled) example + 1 else 1
        }
        return out
    }

    private companion object {
        const val MAX_COUNTRY_WORDS = 6
        const val MAX_PLATE_WORDS = 8
    }
}
