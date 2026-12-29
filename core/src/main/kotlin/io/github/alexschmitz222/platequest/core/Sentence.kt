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
internal class Sentence(val heard: String, private val aliases: CountryAliases, private val parsers: Collection<PlateParser>, private val whole: PlateParser? = null) {
    private val said: List<String> = heard.split(SpokenInput.TOKEN_SPLIT).filter { it.isNotEmpty() }
    private val tokens: List<String> = withNumbers(withoutExamples(said)).map(::withUmlaut)

    /** Capitals tell a code from a word, unless everything is written in them; but "AB 123 CD 2 A" is no sentence. */
    private val capitalsTell = heard.any { it.isLowerCase() } || tokens.size <= PlateParser.MAX_CODE ||
        tokens[1].all { it.isDigit() } && tokens.all { it.length <= PlateParser.MAX_CODE || it.all { c -> c.isDigit() } }

    /** Countries a plate is said to be from, the last one first: behind the plate it is the plate's own. */
    val origins: List<String>

    /** Those of the [origins] that stand there without a word like "aus": "Österreich W 1234", but also "Urlaub Holland". */
    val besides: Set<String>

    /** Countries the car is said to be in; the plate may be from another one. */
    val locations: List<String>

    /** Countries the car was on its way to or near; hardly a hint what its plate is. */
    val nearby: List<String>

    /** "Welches Kennzeichen hat Ulm?" asks for a plate and has not seen one. */
    val isQuestion: Boolean

    /** Words like "auf" and "ein" belong to one that asks for an entry ("Schreib Miesbach auf"): no part of the plate then. */
    private val particles: Set<String>

    /**
     * The country the sentence says a plate or a car is from without naming a plate ("Italien", "Ein Auto aus Norwegen");
     * null also where that is in doubt. Which places are said that way is in [sources].
     */
    val seenCountry: String?

    /** Whether a country is named by its name, not only as "Schweizer". */
    private val hasCountryName: Boolean

    /** The words, with null where a country or a road was named: a plate does not go on behind it. */
    private val words: List<String?>

    init {
        val named = mutableListOf<Named>()
        val rest = mutableListOf<String?>()
        var i = 0
        while (i < tokens.size) {
            val country = countryAt(i)
            val end = country?.end ?: endOfRoad(i)
            if (country != null) named += country
            if (end == null) rest += tokens[i++] else {
                rest += null
                i = end
            }
        }
        fun codes(vararg roles: Role) = named.filter { it.role in roles }.map { it.code }.reversed().distinct()
        origins = codes(Role.FROM, Role.BESIDE)
        besides = codes(Role.BESIDE).toSet() - codes(Role.FROM).toSet()
        locations = codes(Role.IN) - origins.toSet()
        nearby = codes(Role.NEAR) - origins.toSet() - locations.toSet()
        // A country is all there is ("Österreich"): then it is a text like any other.
        words = if (named.isNotEmpty() && rest.all { it == null }) tokens else rest
        hasCountryName = named.any { !it.isAdjective }
        val folded = tokens.map(::fold)
        particles = if (folded.any { it in SpokenInput.ENTRY } || folded.zipWithNext().any { it == "new" to "find" }) SpokenInput.WITH_ENTRY else emptySet()
        isQuestion = tokens.size > 2 && ('?' in heard || fold(tokens[0]) in SpokenInput.ASKS && !isCodeInCapitals(tokens[0]))
        seenCountry = named.singleOrNull()?.takeIf { isSeen(it, rest.filterNotNull()) }?.code
    }

    /** Whether the [rest] of the sentence leaves no doubt that it is about a plate from [country]. */
    private fun isSeen(country: Named, rest: List<String>): Boolean = when {
        rest.isEmpty() -> country.role == Role.BESIDE && !country.isMake
        country.isMake || country.role != Role.FROM && country.role != Role.BESIDE -> false
        country.role == Role.BESIDE && rest.all { fold(it) in SpokenInput.POLITE } -> true
        // "Auto Italien" may be anything.
        country.role == Role.BESIDE && rest.none { fold(it) in SpokenInput.PLATE_WORDS || fold(it) in SpokenInput.ENTRY } -> false
        else -> weigh(rest) == Verdict.TAKE
    }

    /**
     * How sure it is that somebody saw a plate or a car from a place, by the words around it: "Da kommt ein Auto aus
     * Stuttgart" is one, "Das Auto aus Stuttgart ist kaputt" may be, "Tante Erna kommt aus Hamburg" is none.
     */
    private fun weigh(around: List<String>): Verdict {
        val folded = around.map(::fold)
        val isClear = around.all(::saysNothing)
        val isOwned = folded.any { it in SpokenInput.OWNS || it == "habe" || it == "hab" } && folded.none { it in SpokenInput.SEEN }
        return when {
            around.any { fold(it) in SpokenInput.NOT && !isCodeInCapitals(it) } -> Verdict.LEAVE
            folded.none { it in SpokenInput.VEHICLES || it in SpokenInput.PLATE_WORDS || it in SpokenInput.ENTRY } -> if (isClear && folded.any { it in SpokenInput.SOMEONE }) Verdict.OFFER else Verdict.LEAVE
            // "Ist das Auto aus Italien": asked, also where nobody writes the question mark.
            !isClear || isOwned || isQuestion || fold(tokens[0]) in SpokenInput.IS -> Verdict.OFFER
            else -> Verdict.TAKE
        }
    }

    /** Whether [word] only says that, where and when something was seen. */
    private fun saysNothing(word: String): Boolean {
        val folded = fold(word)
        // "Kennzeichen A Österreich" is a code, "I saw a plate" and "A car from Belgium" begin with a word.
        val isLetter = capitalsTell && word.length == 1 && word[0].isUpperCase() && word != tokens[0] && !(word == "I" && tokens.any { fold(it) in SpokenInput.SEEN || fold(it) in SpokenInput.OWNS })
        return !isLetter && !isCodeInCapitals(word) && (SMALL_WORDS.any { folded in it } || folded in particles)
    }

    /** The places something is said to be from ("ein Auto aus Bad Tölz", "Münchner Kennzeichen"), with how sure that is. */
    private val sources: List<Segment> by lazy {
        val vehicles = SpokenInput.VEHICLES + SpokenInput.PLATE_WORDS
        runs(words).flatMap { run -> run.indices.flatMap { i ->
            val others = words.filterNotNull().toMutableList().also { all -> Collections.indexOfSubList(all, run).let { at -> repeat(run.size) { all.removeAt(at) } } }
            when {
                fold(run[i]) in SpokenInput.FROM_PLACE -> {
                    val from = i + 1 + run.drop(i + 1).takeWhile { fold(it) in SpokenInput.COUNTRY_WORDS }.size
                    val end = (minOf(run.size, from + MAX_PLACE_WORDS) downTo from + 1).firstOrNull { isPlace(run.subList(from, it)) }
                    if (end == null) emptyList() else listOf(run.subList(from, end) to others + run.take(i) + run.drop(end))
                }
                run.getOrNull(i + 1)?.let(::fold) in vehicles -> parsers.flatMap { it.placesOf(run[i]) }.distinct().map { it.split(' ') to others + run.take(i) + run.drop(i + 1) }
                else -> emptyList()
            }
        } }.mapNotNull { (place, around) ->
            val verdict = weigh(around).let { if (it == Verdict.TAKE && place.size == 1 && isOrdinary(place[0], false)) Verdict.OFFER else it }
            if (verdict == Verdict.LEAVE) null else Segment(place, Place.AROUND, setOf(How.NAME, How.PART_OF_NAME, How.CODE), ::isOrdinary, false, isOwner = false, isAsked = isQuestion, weighed = verdict)
        }
    }

    /** A code in capitals, a place, or a word of the names of several ("Rotenburg"), which are a choice. */
    private fun isPlace(words: List<String>) = words.size == 1 && isCodeInCapitals(words[0]) || parsers.any { parser ->
        val (result, how) = parser.read(words.joinToString(" "))
        how == How.NAME || how == How.PART_OF_NAME && result is ParseResult.Ambiguous && result.candidates.none { it.special }
    }

    /** What a sentence says about a country it names: the plate is from there, or the car is there or near it; or nothing ("Österreich W 1234"). */
    private enum class Role { FROM, BESIDE, IN, NEAR }

    /** [isMake]: "ein italienisches Auto" may be a Fiat with any plate. */
    private class Named(val code: String, val role: Role, val end: Int, val isAdjective: Boolean = false, val isMake: Boolean = false)

    /** The end of the road or line named at [at] ("auf der A 8", "die S3"), or null. A plate would go on with letters ("der M AB 123"). */
    private fun endOfRoad(at: Int): Int? {
        if (at == 0 || fold(tokens[at - 1]) !in SpokenInput.IN_FRONT_OF_ROAD) return null
        val end = if (ROAD.matches(tokens[at])) at + 1 else at + 2
        if (end > tokens.size || !ROAD.matches(tokens.subList(at, end).joinToString(""))) return null
        return end.takeIf { it == tokens.size || !isPlatePart(tokens[it]) || isOrdinary(tokens[it], false) }
    }

    /** The country named at [from], with the words in front of its name ("aus dem Land Österreich"). */
    private fun countryAt(from: Int): Named? {
        val folded = tokens.drop(from).take(MAX_COUNTRY_WORDS).map { fold(it) }
        aliases.byAdjective(folded[0])?.let { code ->
            val next = folded.getOrNull(1)
            if (next in SpokenInput.PLATE_WORDS || next in SpokenInput.VEHICLES) return Named(code, if (next in SpokenInput.PLATE_WORDS) Role.FROM else Role.BESIDE, from + 1, isAdjective = true, isMake = next !in SpokenInput.PLATE_WORDS)
        }
        val preposition = folded[0].takeIf { it in SpokenInput.IN_COUNTRY || it in SpokenInput.FROM_COUNTRY }
        // "Innsbruck Land Österreich": here the word belongs to the place in front of it.
        if (from > 0 && folded[0] == "land" && parsers.any { it.read(tokens[from - 1] + " " + tokens[from]).how == How.NAME }) return null
        val name = (if (preposition == null) 0 else 1).let { n -> n + folded.drop(n).takeWhile { it in SpokenInput.COUNTRY_WORDS }.size }
        val role = when {
            preposition in SpokenInput.FROM_COUNTRY -> Role.FROM
            preposition != null -> Role.IN
            from > 0 && fold(tokens[from - 1]) in SpokenInput.NEAR_COUNTRY && !isCodeInCapitals(tokens[from - 1]) -> Role.NEAR
            else -> Role.BESIDE
        }
        for (start in setOf(name, 0)) for (n in 3 downTo 1) {
            if (start + n > folded.size) continue
            aliases.byName(folded.subList(start, start + n).joinToString(" ")).singleOrNull()?.let { return Named(it, role, from + start + n) }
        }
        return null
    }

    /**
     * The region of a code that stands beside its own place ("HH Hamburg", "MB wie Miesbach", "Paris 75"): the two
     * explain each other, whatever else is said. Between them may be the rest of the plate and small words.
     */
    fun codeWithItsPlace(parser: PlateParser): Region? {
        for ((i, code) in tokens.withIndex()) {
            if (!parser.hasCode(code)) continue
            val isWord = isOrdinary(code, false)
            // "A Augsburg" and "I steht für Innsbruck", but not "I was in Innsbruck".
            if (isWord && !(code.length == 1 && code[0].isUpperCase() && capitalsTell)) continue
            var behind = i + 1
            while (behind < tokens.size) {
                parser.withItsPlace(code, tokens.drop(behind))?.let { return it }
                val isLinked = !isWord || fold(tokens[i + 1]) in SpokenInput.MEANS
                if (!isLinked || behind - i > MAX_BETWEEN || !isBetween(tokens[behind])) break
                behind++
            }
            var front = i
            while (front > 0 && !isWord) {
                parser.withItsPlaceBefore(tokens.take(front), code)?.let { return it }
                if (i - front >= MAX_BETWEEN || !isBetween(tokens[front - 1])) break
                front--
            }
        }
        return null
    }

    private fun isBetween(word: String) =
        isPlatePart(word) || fold(word).let { it in SpokenInput.FILLER || it in SpokenInput.LINKS || it in SpokenInput.BEFORE_PLACE } && !isCodeInCapitals(word)

    /** The parts to look at in turn; the first that is a plate is the plate. */
    val segments: List<Segment> by lazy {
        val isAnnounced = words.any { it != null && fold(it) in SpokenInput.PLATE_WORDS }
        ((if (isAnnounced) announced() else plain()) + sources).distinctBy { Triple(it.text, it.place, it.accepts) }
    }

    /** The text with the countries still in it, for a place that has one in its name ("Sächsische Schweiz", "Diplomaten Österreich"). */
    val withCountries: Segment? by lazy {
        if (!hasCountryName) null else segment(trim(tokens), Place.FILLED, setOf(How.NAME))
    }

    /** What a word nearly heard or spelled with unknown names may be in: everything that says something, not parts of it. */
    val wholeTexts: List<Segment> get() = segments.filter { it.place == Place.ALONE || it.place == Place.ANNOUNCED || it.place == Place.FILLED }

    /** Without a word like "Kennzeichen": all that is no filler, else the plates in the sentence. */
    private fun plain(): List<Segment> {
        val runs = runs(words)
        val texts = runs.map { trim(it, particles) }.filter { it.isNotEmpty() }
        val out = mutableListOf<Segment?>()
        // "Essen aus Italien" is a meal.
        val isWord = hasCountryName && texts.singleOrNull()?.singleOrNull()?.let { OrdinaryWords.isPlace(fold(it)) } == true
        if (texts.size == 1) out += segment(texts.single(), if (texts.single().size == words.count { it != null } && !isWord) Place.ALONE else Place.FILLED)
        // As it was said: a filler word may be the code itself ("IS 12", "OF"), but "I saw 75" is a sentence.
        if (runs.size == 1 && runs.single().size <= 2 && !isEntry(runs.single()[0]) && !isWord) out += segment(runs.single(), Place.ALONE)
        out += runs.flatMap { plates(it) }
        if (texts.size <= 1) out += runs.map { segment(trimAround(it), Place.AROUND) }
        out += runs.flatMap { codesWithNumber(it) }
        out += runs.flatMap { run -> windows(run) { isSpelled(it) } }.map { segment(it, Place.AROUND, setOf(How.SPELLED)) }
        return out.filterNotNull()
    }

    /** "Add 5" and "Speichere 12" ask for an entry and are no plates. */
    private fun isEntry(word: String) = fold(word) in SpokenInput.ENTRY && !isCodeInCapitals(word)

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
        val texts = behind.map { trim(it, SpokenInput.LINKS + particles) }.filter { it.isNotEmpty() }
        val owners = texts.filter { text -> behind.any { run -> Collections.indexOfSubList(run, text).let { at -> at > 0 && isOwning(run.take(at)) } } }
        val place = if (count == 1 + (texts.singleOrNull()?.size ?: 0)) Place.ALONE else Place.ANNOUNCED
        // "Das Kennzeichen da vorne ist MB".
        val afterIs = behind.mapNotNull { run -> run.indexOfLast(::isCopula).takeIf { it >= 0 }?.let { trim(run.drop(it + 1)) } }.filter { it.isNotEmpty() && it !in texts }
        fun behind(accepts: Set<How>) = texts.map { segment(it, place, accepts, isOwner = it in owners) } + afterIs.map { segment(it, Place.NEAR, accepts) }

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
        val isOwner = isOwning(before.drop(Collections.indexOfSubList(before, front) + front.size))
        if (!isKindOfPlate(front) && (frontPlace == Place.ALONE || !isWords(front))) out += segment(front, frontPlace, isOwner = isOwner)
        val last = front.takeLast(1)
        if (last.any { isInCapitals(it) || capitalsTell && it.length == 1 && it[0].isUpperCase() } && !isKindOfPlate(last) && front.getOrNull(front.size - 2)?.let(::isPlatePart) != true) {
            out += segment(last, Place.NEAR, setOf(How.CODE))
        }
        return out
    }

    private fun isOwning(words: List<String>) = words.any { fold(it) in SpokenInput.OWNS }

    private fun isKindOfPlate(words: List<String>) = words.size == 1 && OrdinaryWords.isKindOfPlate(fold(words[0]))

    private fun segment(words: List<String>, place: Place, accepts: Set<How> = Segment.ANY, isOwner: Boolean = false): Segment? {
        if (words.isEmpty()) return null
        return Segment(words, place, accepts, ::isOrdinary, wordBefore(words, tokens)?.let { fold(it) } in SpokenInput.ARTICLES, isOwner, isQuestion)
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
    private fun isKnown(words: List<String>) = words.joinToString(" ").let { text ->
        parsers.any { p -> p.matchesFormat(text) || p.read(text).how.let { it == How.WHOLE || it == How.NAME || it == How.CODE || it == How.SPELLED } }
    }

    private fun isPlate(words: List<String>) = parsers.any { it.isWholePlate(words) }

    /**
     * Without the filler words (and [more]) at both ends. Some are codes too (OF, SAW, EIN, WAR): one stays when what
     * follows makes it a plate, but not a small one in front of capitals ("ein M A 123").
     */
    private fun trim(words: List<String>, more: Set<String> = emptySet()): List<String> {
        // "Schreib an Hamburg" is a letter.
        fun isFiller(word: String, extra: Set<String> = emptySet()) = !(particles.isNotEmpty() && fold(word) == "an") && fold(word).let { it in SpokenInput.FILLER || particles.isNotEmpty() && it in SpokenInput.ENTRY || it in more || it in extra } && !isCodeInCapitals(word)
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
        val isAround = { word: String -> fold(word).let { it in SpokenInput.AROUND || it in SpokenInput.FILLER || it in SpokenInput.LINKS || it in SpokenInput.ENTRY } && !isInCapitals(word) }
        val inner = words.dropWhile(isAround).dropLastWhile(isAround)
        return if (inner == trim(words)) emptyList() else inner
    }

    /** The whole plates within [words], also those that no country has a code for ("LX UR 09"). */
    private fun plates(words: List<String>, place: Place = Place.AROUND): List<Segment> =
        windows(words) { w -> isOneCase(w) && (isPlate(w) || isPlateOfWhole(w) || isWritten(w)) }.filterNot { goesOn(words, it) || startsBefore(words, it) }
            .mapNotNull { segment(it, place, Segment.WHOLE_ONLY) }.filter { !it.afterArticle || isPlate(it.words) }

    /** Written like the plates of some country, in three groups or more: "GT 3" and "BMW 320" are too, but are cars. */
    private fun isWritten(words: List<String>) =
        words.size > 2 && words.any { w -> w.all { it.isDigit() } } && !isOrdinary(words[0], true) && !Segment.isCar(words.joinToString(" ")) && isFormat(words)

    private fun isFormat(words: List<String>) = words.joinToString(" ").let { text -> parsers.any { it.matchesFormat(text) } }

    /** The codes with a number within [words] ("Da vorne fährt MB 12"): offered, for a car or a road is written like that too ("GT 3", "A 8"). */
    private fun codesWithNumber(words: List<String>): List<Segment> =
        windows(words) { isCodeWithNumber(it) }.filterNot { goesOn(words, it) }.mapNotNull { segment(it, Place.AROUND, setOf(How.NUMBER)) }

    private fun isPlateOfWhole(words: List<String>) = whole != null && whole.matchesFormat(words.joinToString(" ")) && words.any { w -> w.any { it.isLetter() } }

    /** Whether a plate in [words] goes on behind [end]: "F AB 123" is not all of "F AB 123 CD 75", nor "CJ 12" of "CJ 12 ABC". It begins at [from]. */
    private fun goesOn(words: List<String>, end: Int, from: Int = 0): Boolean {
        val next = words.getOrNull(end) ?: return false
        if (next.all { it.isDigit() } || SpellingAlphabet.letterFor(next) != null && SpellingAlphabet.letterFor(words[end - 1]) != null) return true
        // A single letter behind the number may be the country's ("M AB 123 D"), but "ZH 219 D" is a plate as it is.
        return isGroup(next) && (!isCountry(next) || words.getOrNull(end + 1)?.all { it.isDigit() } == true || isFormat(words.subList(from, end + 1)))
    }

    private fun isCountry(letters: String) = aliases.byCode(fold(letters)).isNotEmpty()

    private fun goesOn(words: List<String>, plate: List<String>) = Collections.indexOfSubList(words, plate).let { goesOn(words, it + plate.size, it) }

    /** Whether a [plate] is the end of a longer one: "77 AB 12" of "0 77 AB 12", "UR 09" of "LX UR 09", "CD 2 A" of "AB 123 CD 2 A". */
    private fun startsBefore(words: List<String>, plate: List<String>): Boolean {
        val at = Collections.indexOfSubList(words, plate)
        val before = words.getOrNull(at - 1) ?: return false
        if (before.all { it.isDigit() }) return plate[0][0].isDigit() || words.getOrNull(at - 2)?.let(::isPlatePart) == true
        return isGroup(before) && !isCountry(before)
    }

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
            // Only a word with that letter is an example of it, and nobody spells "I like it".
            val word = tokens.getOrNull(i + example)
            val isLiking = fold(tokens[i]) == "i" && fold(tokens.getOrElse(i + 1) { "" }) == "like"
            val spelled = example > 0 && word != null && word.length > 1 && !isLiking && fold(word).startsWith(fold(tokens[i]))
            if (spelled && spelling) out[out.lastIndex] = out.last() + tokens[i] else out += tokens[i]
            spelling = spelled
            i += if (spelled) example + 1 else 1
        }
        return out
    }

    /** A number said as words behind letters of a plate or other digits, as digits: "M A B eins zwei drei". Elsewhere it is a word ("um drei"). */
    private fun withNumbers(tokens: List<String>): List<String> {
        val folded = tokens.map(::fold)
        val out = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val number = if (out.lastOrNull()?.let { goesBeforeNumber(it, out.getOrNull(out.size - 2)) } == true) NumberWords.at(folded.drop(i)) else null
            out += number?.first?.toString() ?: tokens[i]
            i += number?.second ?: 1
        }
        return out
    }

    private fun goesBeforeNumber(word: String, before: String?): Boolean = when {
        word.all { it.isDigit() } -> true
        // "Martha Berta eins", but "Golf drei" is a car.
        SpellingAlphabet.letterFor(word) != null -> before != null && (before.length == 1 || SpellingAlphabet.letterFor(before) != null)
        // "MB zwölf", but "BMW drei" and "VW eins" are cars.
        OrdinaryWords.isKindOfPlate(fold(word)) && word.length > 1 -> false
        word.length > PlateParser.MAX_SERIES || word.any { !it.isLetter() } -> false
        // "M A eins", but not "a one way street".
        word.length == 1 -> word[0].isUpperCase() && word != "I" || before?.length == 1 || fold(word) !in OrdinaryWords
        else -> fold(word) !in OrdinaryWords && fold(word) !in SpokenInput.FILLER || word.all { it.isUpperCase() } && heard.any { it.isLowerCase() }
    }

    /** "toel ab 12" is TÖL; but a word or a code of some country is what it is. */
    private fun withUmlaut(word: String): String =
        if (fold(word).let { it in OrdinaryWords || it in SpokenInput.FILLER } || parsers.any { it.hasCode(word) }) word else parsers.firstNotNullOfOrNull { it.withUmlaut(word) } ?: word

    private companion object {
        /** What [saysNothing]. */
        val SMALL_WORDS = with(SpokenInput) { listOf(FILLER, AROUND, LINKS, ARTICLES, VEHICLES, PLATE_WORDS, ENTRY, SEEN, SOMEONE, SCENE) }
        const val MAX_PLACE_WORDS = 6
        const val MAX_COUNTRY_WORDS = 6
        const val MAX_PLATE_WORDS = 8
        const val MAX_BETWEEN = 4

        /** The letter and the number of a road or line ("A 8", "S3"). */
        val ROAD = Regex("\\p{L}\\d{1,4}")
    }
}
