// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.text.Normalizer
import java.util.Locale

/** Where the regional code sits on a plate of a country. */
enum class PlateLayout {
    /** At the start, as in most countries ("M AB 123", "CJ 12 ABC"). */
    START,

    /** The second character of the first group, in Czechia: "1A2 3456" is A, Prague. */
    SECOND_CHARACTER,

    /** After the year, in Ireland: "241-D-12345" is D, Dublin. */
    AFTER_NUMBER;

    companion object {
        fun of(name: String?): PlateLayout = when (name) {
            null, "", "start" -> START
            "second-character" -> SECOND_CHARACTER
            "after-number" -> AFTER_NUMBER
            else -> throw JsonException("unknown plate layout: $name")
        }
    }
}

/** What a piece of typed or spoken text turned out to mean. */
sealed interface ParseResult {
    /** Exactly one region was recognised. */
    data class Match(val region: Region) : ParseResult

    /** More than one region fits, the user has to pick. */
    data class Ambiguous(val candidates: List<Region>) : ParseResult

    /** Nothing in the known regions fits. */
    data class NotFound(val input: String) : ParseResult
}

/** What a text was recognised by. */
enum class How {
    /** A code in a plate written like one of the country's formats ("M AB 123"). */
    WHOLE,

    /** A code with a number ("MB 12"). */
    NUMBER,

    /** Nothing but a code. */
    CODE,

    /** A code spelled with alphabet words or names ("Martha Berta 12"). */
    SPELLED,

    /** The name of a place, or how the name of a regular one begins ("Mühldorf"). */
    NAME,

    /** Some words of a name ("China" of "Diplomaten: China"). */
    PART_OF_NAME,

    /** A code and the letters behind it, without a number ("M AB"). */
    SERIES,

    /** A code run together with the letters behind it ("MAB 123"). */
    TOGETHER,

    /** A place heard slightly wrong. */
    NEAR,
}

/** A [result] and what it was recognised by; [how] is null if nothing was. */
data class Reading(val result: ParseResult, val how: How?)

/**
 * Turns free text ("M AB 123", "mab123", "Kreis Miesbach", "Martha Anton Berta 12") into a
 * [Region] of the given set. A code may be listed more than once with names in several languages:
 * all names are searched, the first region with a code is the one returned.
 *
 * A code counts only if what follows it can belong to a plate: "M AB 123" and "M 12" are M, "M ist schön" is nothing.
 * To find a plate among other words is the job of [SpokenResolver].
 */
class PlateParser(
    regions: Collection<Region>,
    private val layout: PlateLayout = PlateLayout.START,
    /**
     * How whole plates of the country are written. Letters run together ("MAB 123") are split into a code and series
     * letters only where the split plate ("M AB 123") is written like one of them: in Austria "AB-123-CD" is no code
     * "A" with the letters "B", because no Austrian plate has letters, digits and letters after its code. Without
     * formats every split is tried.
     */
    private val formats: List<PlateFormat> = emptyList(),
) {
    private val byCode: Map<String, Region> = regions.distinctBy { it.code.uppercase(Locale.ROOT) }.associateBy { it.code.uppercase(Locale.ROOT) }
    private val foldedNames: List<Pair<Region, String>> by lazy { regions.map { it to foldName(it.name) } }

    /** The same as [foldPlace] has them, and the towns the codes come from. */
    private val places: List<Pair<Region, String>> by lazy { regions.map { it to foldPlace(it.name) } }
    private val origins: List<Pair<Region, String>> by lazy { regions.mapNotNull { r -> r.origin?.let { r to foldPlace(it) } } }

    /**
     * What people call a region: a code shared by several districts has all their names in one ("Börde / Rems-Murr-Kreis").
     */
    private val spokenNames: Map<Region, List<String>> by lazy {
        regions.associateWith { r -> (listOf(r.name) + r.name.split('/') + listOfNotNull(r.origin)).map(::foldPlace).filter { it.isNotEmpty() }.distinct() }
    }

    /** The places by what is called after them ("dresdner": Dresden). Only names of one word have such a form. */
    private val placesByAdjective: Map<String, Set<String>> by lazy {
        val out = HashMap<String, MutableSet<String>>()
        for ((region, names) in spokenNames) if (!region.bonus) for (name in names) {
            if (name.length >= MIN_ADJECTIVE && ' ' !in name) adjectives(name).filter { it !in NO_ADJECTIVES }.forEach { out.getOrPut(it) { mutableSetOf() } += name }
        }
        out
    }

    /** The places [word] is the adjective of ("Münchner", "Hamburger"), folded; empty if it is none. */
    fun placesOf(word: String): Set<String> = placesByAdjective[foldName(word)].orEmpty()

    /** The country has no regions, or its codes are numbers that its new plates do not carry (France). */
    private val mayLackCode = regions.none { !it.bonus && it.code[0].isLetter() }
    private val everyByCode: Map<String, List<Region>> = regions.groupBy { it.code.uppercase(Locale.ROOT) }

    /**
     * [fuzzy] also forgives a place a speech recogniser heard slightly wrong; that never gives a [ParseResult.Match]
     * (the nearest places are only offered), and it is off for typed text and the live search. [spoken] says that a first
     * name stands for its letter and nothing else (see [alsoRunTogether]).
     */
    fun parse(input: String, fuzzy: Boolean = false, spoken: Boolean = fuzzy): ParseResult = read(input, fuzzy, spoken).result

    /** Like [parse], with what the text was recognised by. */
    fun read(input: String, fuzzy: Boolean = false, spoken: Boolean = fuzzy): Reading = readAny(input, fuzzy, spoken).let { (r, how) ->
        when (r) {
            is ParseResult.Match -> Reading(ParseResult.Match(primary(r.region)), how)
            // Still a choice with one left: a place heard slightly wrong is only ever offered.
            is ParseResult.Ambiguous -> Reading(ParseResult.Ambiguous(r.candidates.map(::primary).distinctBy { it.code }), how)
            is ParseResult.NotFound -> Reading(r, null)
        }
    }

    /** The first region listed with the code of [region]: the one in the app language, also when another name matched. */
    private fun primary(region: Region): Region = byCode[region.code.uppercase(Locale.ROOT)] ?: region

    /** [word] with the umlaut of a code that was written without it ("toel": "töl"); null if it is no such code. */
    fun withUmlaut(word: String): String? {
        if (hasCode(word)) return null
        return UMLAUTS.firstNotNullOfOrNull { (written, umlaut) -> word.replace(written, umlaut, ignoreCase = true).takeIf { it != word && hasCode(it) } }
            ?.let { if (word.all { c -> c.isUpperCase() }) it.uppercase(Locale.ROOT) else it }
    }

    /** Whether [word] is a code. */
    fun hasCode(word: String): Boolean = word.uppercase(Locale.ROOT) in byCode

    /**
     * Whether [text] is one of the codes with nothing but a number behind it ("SAB 12"): no whole plate where series
     * letters belong to it, but too much of one to be another country's without asking.
     */
    fun isCodeWithNumber(text: String): Boolean {
        val code = CODE_WITH_NUMBER.matchEntire(PlateFormat.normalise(text))?.groupValues?.get(1) ?: return false
        return layout == PlateLayout.START && (hasCode(code) || withUmlaut(code) != null)
    }

    /** Whether [text] is written like a whole plate of the country, whatever its code. */
    fun matchesFormat(text: String): Boolean = formats.any { it.matches(text) }

    /** Whether [text] is written like a plate of the country that may have no code to know it by ("AB-123-CD" in France). */
    fun mayBeWithoutCode(text: String): Boolean = mayLackCode && matchesFormat(text)

    /**
     * Whether [tokens] are a whole plate with one of the codes ("OF", "AB", "123"), written like one of the country's
     * [formats]. A speech recogniser may say digits and series letters in pieces ("OF A B 1 23").
     */
    fun isWholePlate(tokens: List<String>): Boolean =
        formats.isNotEmpty() && tokens.any { t -> t.any { it.isDigit() } } && readPlate(tokens, "").let { if (it.how == null) endsInCode(tokens) else it }?.how == How.WHOLE

    private fun readAny(input: String, fuzzy: Boolean, spoken: Boolean): Reading {
        val tokens = split(input)
        val none = Reading(ParseResult.NotFound(input), null)
        if (tokens.isEmpty()) return none

        // The whole input is a code of its own, also one with a hyphen ("1-1") or digits ("75", "2A" in France).
        byCode[tokens.joinToString("-").uppercase(Locale.ROOT)]?.let { return Reading(ParseResult.Match(it), How.CODE) }

        diplomatsByCode(tokens)?.let { return Reading(ParseResult.Match(it), How.NAME) }

        // Letters said one by one and heard as separate words ("M E" for ME): without digits the joined letters are the code.
        if (tokens.size in 2..MAX_CODE && tokens.all { it.length == 1 && it[0].isLetter() }) {
            byCode[tokens.joinToString("").uppercase(Locale.ROOT)]?.let { return Reading(ParseResult.Match(it), How.CODE) }
        }

        spelledOut(tokens)?.let { letters ->
            val plate = readPlate(letters, input, isJoined = true)
            val both = if (spoken) null else alsoRunTogether(plate.result, tokens, input)
            return if (both == null && plate.how == null) none else Reading(both ?: plate.result, How.SPELLED)
        }
        if (tokens.any { token -> token.any { it.isDigit() } }) return readPlate(tokens, input).takeIf { it.how != null } ?: endsInCode(tokens) ?: readPlaceWithRest(tokens) ?: none

        // Letters only: a place name, then a code with letters behind it. The last resort is a place a recogniser
        // heard slightly wrong ("Miesbah"): the nearest names, if they are near enough.
        return readName(input).takeIf { it.how != null } ?: readPlate(tokens, input).takeIf { it.how != null }
            ?: if (fuzzy) parseFuzzy(input).let { Reading(it, How.NEAR.takeIf { _ -> it !is ParseResult.NotFound }) } else none
    }

    /** "0-65 Italien": the code on the plate says that they are diplomats, the country behind it explains the code. */
    private fun diplomatsByCode(tokens: List<String>): Region? {
        if (tokens.size < 3 || tokens[0] != "0") return null
        val region = byCode["0-${tokens[1]}"]?.takeIf(::isDiplomat) ?: return null
        return region.takeIf { startsName(it, foldPlace("$DIPLOMAT " + tokens.drop(2).joinToString(" "))) }
    }

    /** A plate that ends in the code, as old French ones ("123 ABC 75"): codes with digits only, behind the rest of a plate. */
    private fun endsInCode(tokens: List<String>): Reading? {
        // A speech recogniser may say it in pieces ("1234 AB 2 A").
        val size = if (tokens.size > 2 && tokens.takeLast(2).all { it.length == 1 }) 2 else 1
        val code = tokens.takeLast(size).joinToString("").uppercase(Locale.ROOT)
        val region = byCode[code]?.takeIf { r -> r.code.any { it.isDigit() } } ?: return null
        val front = tokens.dropLast(size)
        if (matchesFormat((front + code).joinToString(" ")) || matchesFormat(front.joinToString(" "))) return Reading(ParseResult.Match(region), How.WHOLE)
        if (front.size == 1 && foldName(front[0]) == DEPARTEMENT) return Reading(ParseResult.Match(region), How.NUMBER)
        val groups = groups(front)
        // The old plates begin with the number, so "AX-81-69" is Dutch.
        val isPlate = groups.size in 2..3 && groups[0][0].isDigit() && groups.all { it.length <= if (it[0].isDigit()) MAX_NUMBER else MAX_CODE }
        return if (isPlate) Reading(ParseResult.Match(region), How.NUMBER) else null
    }

    /**
     * "PAUL 12" typed may be the name for P or the plate PA-UL 12: both are offered, the [spelled] reading first. Null if
     * the text is no such plate. Spoken, a name is a name, so this is only for typed text.
     */
    private fun alsoRunTogether(spelled: ParseResult, tokens: List<String>, input: String): ParseResult? {
        if (tokens[0].length == 1 || tokens.size < 2 || !tokens[1][0].isDigit()) return null
        val plates = regionsOf(readPlate(tokens, input).result).ifEmpty { return null }
        val all = (regionsOf(spelled) + plates).distinctBy { it.code }
        return if (all.size == 1) ParseResult.Match(all.single()) else ParseResult.Ambiguous(all)
    }

    /** Places whose name is one or two letters away from the text (one for short words); the best few are offered, never taken. */
    private fun parseFuzzy(input: String): ParseResult {
        val query = foldName(input)
        if (query.length < 5) return ParseResult.NotFound(input)
        val tolerance = if (query.length >= 9) 2 else 1
        val scored = foldedNames.flatMap { (region, name) ->
            listOfNotNull(name, region.origin?.let { foldName(it) }).filter { it.isNotEmpty() }.map { region to editDistance(query, it, tolerance) }
        }.filter { it.second <= tolerance }
        val best = scored.minOfOrNull { it.second } ?: return ParseResult.NotFound(input)
        val hits = scored.filter { it.second == best }.map { it.first }.distinctBy { it.code }.let { all -> all.filterNot { it.bonus }.ifEmpty { all } }
        return when {
            hits.size in 1..4 -> ParseResult.Ambiguous(hits)
            else -> ParseResult.NotFound(input)
        }
    }

    /**
     * Live suggestions for text typed so far, best first: the code itself, places that start with
     * the text, codes that start with it, then places with a word that starts with it or that contain it.
     * Plates with digits or spelled out letters give what [parse] recognises. Nothing is guessed from
     * "K" + "RE" while a place name could still be typed; that reading is only a last resort.
     */
    fun suggest(input: String, limit: Int = 6): List<Region> = suggestRanked(input, limit).map { it.first }

    /**
     * Like [suggest], with the rank of each hit: 0 is the code itself (or what a full plate parses to), 1 a place that
     * starts with the text, 2 a code that starts with it, 3 and 4 weaker. A search over several countries keeps the low ranks.
     */
    fun suggestRanked(input: String, limit: Int = 6): List<Pair<Region, Int>> {
        val tokens = split(input)
        if (tokens.isEmpty()) return emptyList()
        val spelled = spelledOut(tokens)
        // One name alone may also be the start of a place ("Karl" is K, or the way to Karlsruhe): the places stay below it.
        val named = if (spelled != null && tokens.size == 1) fromParse(input).map { it to 0 } else emptyList()
        if (spelled != null && tokens.size > 1 || tokens.any { t -> t.any { it.isDigit() } }) return fromParse(input).map { it to 0 }
        val query = foldName(input)
        val placeQuery = foldPlace(input)
        val code = tokens.joinToString("").uppercase(Locale.ROOT)
        if (query.isEmpty()) return fromParse(input).map { it to 0 }
        fun rank(containsToo: Boolean) = foldedNames.mapNotNull { (region, name) ->
            val origin = region.origin?.let { foldName(it) }.orEmpty()
            val rank = when {
                region.code.uppercase(Locale.ROOT) == code -> 0
                name.startsWith(query) || origin.startsWith(query) || placeQuery.isNotEmpty() && spokenNames.getValue(region).any { it.startsWith(placeQuery) } -> 1
                region.code.uppercase(Locale.ROOT).startsWith(code) -> 2
                (name + " " + origin).split(' ').any { it.startsWith(query) } -> 3
                containsToo && query.length >= 3 && (name.contains(query) || origin.contains(query)) -> 4
                else -> return@mapNotNull null
            }
            Triple(rank, region.bonus, region) to name
        }.sortedWith(compareBy({ it.first.first }, { it.first.second }, { it.second })).map { it.first.third to it.first.first }
        // Matches inside a word ("Altmarkkreis" for "kre") only when nothing starts with the text.
        val ranked = rank(false).ifEmpty { rank(true) }
        return (named + ranked.map { primary(it.first) to it.second }).distinctBy { it.first.code }.take(limit).ifEmpty { fromParse(input).map { it to 0 } }
    }

    private fun fromParse(input: String): List<Region> = regionsOf(parse(input))

    private fun regionsOf(result: ParseResult): List<Region> = when (result) {
        is ParseResult.Match -> listOf(result.region)
        is ParseResult.Ambiguous -> result.candidates
        is ParseResult.NotFound -> emptyList()
    }

    /** The runs of letters and of digits in [tokens], pieces of one run joined ("A B 1 23" is "AB", "123"). */
    private fun groups(tokens: List<String>): List<String> {
        val groups = mutableListOf<String>()
        for (piece in tokens.flatMap { t -> RUNS.findAll(t).map { it.value } }) {
            val last = groups.lastOrNull()
            val joins = last != null && last.last().isDigit() == piece[0].isDigit() && (piece[0].isDigit() || piece.length == 1)
            if (joins) groups[groups.lastIndex] = last + piece else groups += piece
        }
        return groups
    }

    /** Whether [code] and the [rest] behind it are written like a plate of the country, with or without the E or H of a German one. */
    private fun isWritten(code: String, rest: List<String>): Boolean {
        val joined = (listOf(code) + groups(rest)).joinToString(" ")
        return matchesFormat((listOf(code) + rest).joinToString(" ")) || matchesFormat(joined) || matchesFormat(joined.replace(SUFFIX, "$1$2"))
    }

    /** What [code] with this [rest] behind it is; null if the rest is no part of a plate ("M ist schön", "MB 12 Uhr"). */
    private fun howWith(code: String, rest: List<String>): How? {
        if (rest.isEmpty()) return How.CODE
        if (isWritten(code, rest)) return How.WHOLE
        val groups = groups(rest)
        val series = groups.first().takeIf { it[0].isLetter() }
        if (series != null && series.length > MAX_SERIES) return null
        val number = groups.getOrNull(if (series == null) 0 else 1) ?: return How.SERIES
        val behind = groups.drop(if (series == null) 1 else 2)
        val endsWell = behind.isEmpty() || behind.size == 1 && if (formats.isEmpty()) behind[0].length <= MAX_CODE else behind[0].uppercase(Locale.ROOT) in setOf("E", "H")
        return How.NUMBER.takeIf { number[0].isDigit() && number.length <= MAX_NUMBER && endsWell }
    }

    /**
     * What a code of three letters with nothing but a number behind it is ("MAB 123"): no plate has no series letters, so
     * it is a plate said or written without its gap ("M AB 123", "MA B 123"). Null if no cut gives a whole plate. Two
     * letters are left alone: "MB 12" is how people write a code with a number. The only cut is taken if the letters had
     * no gap to tell the code ([isJoined]); after one ("SAB 12") the code itself is a choice too.
     */
    private fun cut(own: Region, letters: String, rest: List<String>, isJoined: Boolean): Reading? {
        if (letters.length < MAX_CODE || rest.isEmpty() || rest.any { t -> t.any { !it.isDigit() } } || isWritten(letters, rest)) return null
        val cuts = (1 until letters.length).filter { isWritten(letters.take(it), listOf(letters.drop(it)) + rest) }.mapNotNull { byCode[letters.take(it)] }
        return when {
            cuts.isEmpty() -> null
            !isJoined -> Reading(ParseResult.Ambiguous(listOf(own) + cuts), How.NUMBER)
            cuts.size == 1 -> Reading(ParseResult.Match(cuts.single()), How.TOGETHER)
            else -> Reading(ParseResult.Ambiguous(cuts), How.TOGETHER)
        }
    }

    /**
     * The name of a place in the place of its code ("München AB 123" is M AB 123). Only with letters behind it: "Hamburg 12"
     * may be anything. Of the codes of one district the one of the place itself is meant, not those that stand for other
     * towns ("Leipzig" is L, not BNA for Borna), and of several (M, MU, MUC) the one the others begin with.
     */
    private fun readPlaceWithRest(tokens: List<String>): Reading? {
        for (n in minOf(tokens.size - 2, MAX_NAME_WORDS) downTo 1) {
            val rest = tokens.drop(n)
            if (tokens.take(n).any { t -> t.any { !it.isLetter() } } || !rest[0][0].isLetter()) continue
            val name = readName(tokens.take(n).joinToString(" ")).takeIf { it.how == How.NAME } ?: continue
            val fitting = regionsOf(name.result).filter { !it.bonus && it.code[0].isLetter() && isWritten(it.code, rest) }.ifEmpty { return null }
                .let { all -> all.filter { it.origin == null }.ifEmpty { all } }
            val city = fitting.firstOrNull { c -> fitting.all { it.code.startsWith(c.code) && foldPlace(it.name) == foldPlace(c.name) } }
            // "Berlin ab 12" is a time as well.
            val isWord = rest[0].any { it.isLowerCase() } && SpokenInput.fold(rest[0]) in OrdinaryWords
            return Reading(if (city != null) (if (isWord) ParseResult.Ambiguous(listOf(city)) else ParseResult.Match(city)) else ParseResult.Ambiguous(fitting), How.WHOLE)
        }
        return null
    }

    /** [isJoined] says that the letters in front are one word only because they were spelled one by one. */
    private fun readPlate(tokens: List<String>, input: String, isJoined: Boolean = false): Reading {
        val none = Reading(ParseResult.NotFound(input), null)
        fun hit(region: Region?, how: How?) = if (region != null && how != null) Reading(ParseResult.Match(region), how) else null

        // Letters said one by one before the digits ("Z H 123456"): the joined letters are the code when the first letter alone is none.
        // Where both exist ("M E 123") the first letter and a series letter is the usual reading, as typed.
        val lead = tokens.takeWhile { it.length == 1 && it[0].isLetter() }
        if (lead.size in 2..MAX_CODE && tokens.size > lead.size && tokens[lead.size].any { it.isDigit() } && !hasCode(lead.first())) {
            val code = lead.joinToString("").uppercase(Locale.ROOT)
            hit(byCode[code], howWith(code, tokens.drop(lead.size)))?.let { return it }
        }
        val first = tokens.first().uppercase(Locale.ROOT)
        val letters = first.takeWhile { it.isLetter() }
        fun special(code: String, rest: List<String>) = hit(byCode[code]?.takeIf { it.special }, howWith(code, rest))
        // Diplomats in Germany: "0 17-123" is the code "0-17".
        if (first == "0" && tokens.size > 1) special("0-${tokens[1]}", tokens.drop(2))?.let { return it }
        // A state body plate: "NRW 5-1234" is the code "NRW 5" (the digit before the hyphen), also "BD 4-123".
        if (first.length == letters.length && tokens.size > 1 && tokens[1].all { it.isDigit() }) special("$letters ${tokens[1]}", tokens.drop(2))?.let { return it }
        // Countries whose code is not at the start of the plate; other special codes may be digits.
        if (letters.isEmpty()) return hit(byCode[codeInside(tokens)], if (isInsideWhole(tokens)) How.WHOLE else How.NUMBER) ?: special(first, tokens.drop(1)) ?: none

        // "M AB 123": the first token alone is the code. "MAB 123" / "MAB123": it may be run together.
        val rest = listOf(first.drop(letters.length)).filter { it.isNotEmpty() } + tokens.drop(1)
        byCode[letters]?.let { return cut(it, letters, rest, isJoined || first.length > letters.length) ?: hit(it, howWith(letters, rest)) ?: none }
        if (first.length == letters.length && tokens.size > 1 && tokens[1].first().isLetter()) return none

        // Run together ("MAB123"): the code is a 1-3 letter prefix, 1-2 letters may follow.
        val candidates = (1..minOf(MAX_CODE, letters.length - 1)).filter { letters.length - it in 1..MAX_SERIES }.filter { n ->
            val behind = listOf(letters.drop(n)) + rest
            if (formats.isEmpty()) howWith(letters.take(n), behind) != null else isWritten(letters.take(n), behind)
        }.mapNotNull { byCode[letters.take(it)] }
        return when (candidates.size) {
            0 -> none
            1 -> Reading(ParseResult.Match(candidates.single()), How.TOGETHER)
            else -> Reading(ParseResult.Ambiguous(candidates), How.TOGETHER)
        }
    }

    /** The code inside a plate that starts with a digit, where the country's [layout] has it there; null if [tokens] are no such plate. */
    private fun codeInside(tokens: List<String>): String? {
        val said = groups(tokens)
        val (number, letters) = (said[0] to said.getOrNull(1)?.uppercase(Locale.ROOT)).let { (n, l) -> n to (l ?: return null) }
        val rest = said.drop(2)
        if (rest.size > 1 || rest.any { !it[0].isDigit() || it.length > MAX_NUMBER }) return null
        return when (layout) {
            PlateLayout.START -> null
            // "1A2 3456", run together "1A23456", or as a speech recogniser splits it: "1 A 2 3456". The first group is a
            // digit, one or two letters and digits ("1AB 1234"), so "1-ABC-123" (Belgian) is no Czech plate.
            PlateLayout.SECOND_CHARACTER -> letters.take(1).takeIf { number.length == 1 && letters.length <= 2 }
            // "241-D-12345", "241 D 12345" or run together "241D12345".
            PlateLayout.AFTER_NUMBER -> letters.takeIf { number.length in 2..3 && letters.length <= 2 }
        }
    }

    /** Whether [tokens] have the length of a whole plate too, however they are split. */
    private fun isInsideWhole(tokens: List<String>): Boolean =
        matchesFormat(tokens.joinToString(" ")) || matchesFormat(groups(tokens).joinToString(" ")) || matchesFormat(tokens.joinToString(""))

    private fun startsName(region: Region, query: String) = spokenNames.getValue(region).any { it == query || it.startsWith("$query ") }

    /** The region with this [code] if [words] begin with the name of its place: "HH" and "Hamburg gesehen". */
    fun withItsPlace(code: String, words: List<String>): Region? = regionNamed(code, (1..minOf(words.size, MAX_NAME_WORDS)).map { words.take(it) })

    /** The same with the name in front: "Bezirk Paris" and "75". */
    fun withItsPlaceBefore(words: List<String>, code: String): Region? = regionNamed(code, (1..minOf(words.size, MAX_NAME_WORDS)).map { words.takeLast(it) })

    private fun regionNamed(code: String, names: List<List<String>>): Region? {
        val regions = everyByCode[code.uppercase(Locale.ROOT)] ?: return null
        val isNamed = names.map { it.joinToString(" ") }.filter { it.length >= MIN_NAME }.map(::foldPlace).any { name -> name.isNotEmpty() && name != SAINT && regions.any { startsName(it, name) } }
        return regions.first().takeIf { isNamed }
    }

    /**
     * The code in front of groups that look like the rest of a plate though none of the [formats] lists them ("KR 12AC", a
     * small Polish plate): the formats of a country are never complete. For its own country only, others would take it too.
     */
    fun codeOfUnlisted(tokens: List<String>): Region? {
        val letters = tokens.first().takeWhile { it.isLetter() }
        val groups = groups(listOf(tokens.first().drop(letters.length)).filter { it.isNotEmpty() } + tokens.drop(1))
        val isPlate = groups.size in 1..MAX_GROUPS && groups.any { it[0].isDigit() } && groups.all { it.length <= if (it[0].isDigit()) MAX_NUMBER else MAX_CODE }
        return byCode[letters.uppercase(Locale.ROOT)]?.takeIf { isPlate }
    }

    private fun readName(input: String): Reading {
        val none = Reading(ParseResult.NotFound(input), null)
        // "Diplomatenauto aus den USA": the pack has the country without its article.
        val query = foldPlace(input).split(' ').let { words -> if (DIPLOMAT in words) words.filter { it !in SpokenInput.COUNTRY_WORDS } else words }.joinToString(" ")
        if (query.isEmpty()) return none
        // The district, else the town its code comes from ("Kehl", KEL).
        val exact = asSaid(input).ifEmpty { places.filter { it.second == query } }.ifEmpty { origins.filter { it.second == query } }
            .ifEmpty { withoutRiver(input)?.let { city -> (places + origins).filter { it.second == city } }.orEmpty() }.ifEmpty { begun(input) }.map { it.first }
        val queryWords = query.split(' ')
        val (found, diplomats) = exact.ifEmpty {
            places.filter { (_, name) -> name.split(' ').toSet().containsAll(queryWords) }.map { it.first }
                // "an" is a word of many names ("Sankt Veit an der Glan"), but no name, and "in Westerwald" says where something is.
                .filter { r -> queryWords.any { it.length > MAX_CODE } && queryWords[0] !in SpokenInput.IN_COUNTRY || startsName(r, query) }
        }.partition { DIPLOMAT in queryWords || !isDiplomat(it) }
        // A current code beats a retired or special one for the same place; the code of the place itself is named before those of its old districts.
        val hits = found.distinctBy { it.code }.let { all -> all.filterNot { it.bonus }.ifEmpty { all } }.sortedBy { it.origin != null }
        val how = if (exact.isNotEmpty() || hits.all { !it.special && startsName(it, query) }) How.NAME else How.PART_OF_NAME
        return when (hits.size) {
            0 -> none
            // A word that several names have is not sure of the one that is left without the diplomats.
            1 -> Reading(if (lacksTitle(hits.single(), query) || diplomats.isNotEmpty() && how == How.PART_OF_NAME) ParseResult.Ambiguous(hits) else ParseResult.Match(hits.single()), how)
            else -> Reading(ParseResult.Ambiguous(hits), how)
        }
    }

    /** The places called exactly like that if [input] says what kind of place it means: "Hansestadt Rostock" is HRO, "Landkreis Rostock" is not. */
    private fun asSaid(input: String): List<Pair<Region, String>> {
        val words = TOKEN_SPLIT.split(input.lowercase(Locale.ROOT))
        if (words.none { it in TITLES || it in DISTRICT }) return emptyList()
        val name = foldName(input)
        return foldedNames.filter { it.second == name }
    }

    /** The places whose name goes on behind a small word: "Zell am" is what is left of "Zell am See" where "see" is a filler word. */
    private fun begun(input: String): List<Pair<Region, String>> {
        val name = foldName(input)
        return if (' ' in name && name.substringAfterLast(' ') in LINKS) foldedNames.filter { it.second.startsWith("$name ") } else emptyList()
    }

    /** "Hanau" of "Hanau am Main", "Halle" of "Halle (Saale)": people say the river also where the name in the pack has none. */
    private fun withoutRiver(input: String): String? {
        val words = foldPlace(input).split(' ')
        return if (words.size > 1 && words.last() in RIVERS) words.dropLast(1).joinToString(" ") else null
    }

    /** Whether [region] stands for the diplomats of a country. They are found by their code or together with a word for diplomats, never by the country alone. */
    private fun isDiplomat(region: Region): Boolean = region.special && DIPLOMAT in foldPlace(region.name).split(' ')

    /** Whether the name of [region] begins with a title the text does not say: "Landtag" alone does not mean "Bayern: Landesregierung und Landtag". */
    private fun lacksTitle(region: Region, query: String): Boolean {
        if (!region.special || ':' !in region.name) return false
        val said = query.split(' ')
        return foldPlace(region.name.substringBefore(':')).split(' ').none { it in said }
    }

    /**
     * The code is spelled with alphabet words, single letters in between are fine ("Martha B 12"): returns the letters
     * followed by the digit tokens. A text that starts with a whole code is none ("LEO A 1"), and a place that only
     * sounds like a name is a place ("Angola", not "Angela").
     */
    private fun spelledOut(tokens: List<String>): List<String>? {
        if (tokens[0].length > 1 && byCode[tokens[0].uppercase(Locale.ROOT)] != null) return null
        if (tokens.none { it.length > 1 && SpellingAlphabet.letterFor(it) != null }) return null
        if (tokens.any { it.length > 1 && !SpellingAlphabet.isListed(it) && readName(it).how != null }) return null
        return joinLetters(tokens) { SpellingAlphabet.letterFor(it) }
    }

    /** One letter for each word in front of the digits; null if a word gives none or letters follow the digits. */
    private fun joinLetters(tokens: List<String>, letterOf: (String) -> Char?): List<String>? {
        val spelled = tokens.takeWhile { t -> t.none { it.isDigit() } }
        val rest = tokens.drop(spelled.size)
        if (spelled.isEmpty() || rest.any { t -> t.none { it.isDigit() } }) return null
        // "Martha Otto Siegfried AB 12": the series letters may be said as they are, but "Paul um 12" is no plate.
        val series = spelled.last().takeIf { rest.isNotEmpty() && spelled.size > 1 && it.length == MAX_SERIES && (it.all { c -> c.isUpperCase() } || SpokenInput.fold(it) !in OrdinaryWords) }
        val letters = (if (series == null) spelled else spelled.dropLast(1)).map { if (it.length == 1) it[0].uppercaseChar() else letterOf(it) ?: return null }
        return listOfNotNull(letters.joinToString(""), series) + rest
    }

    /**
     * The last resort for a spelled code with words no alphabet has ("Thusnelda Anton 12"): the first letter of each
     * word. That is a guess, so the codes are only offered, never taken. [spelling] says that the sentence announced
     * it ("buchstabiert ..."); otherwise it takes digits or a word that is surely a letter to try it.
     */
    fun parseInitials(input: String, spelling: Boolean = false): ParseResult {
        val none = ParseResult.NotFound(input)
        val tokens = TOKEN_SPLIT.split(input.trim()).filter { it.isNotEmpty() }
        val words = tokens.takeWhile { t -> t.none { it.isDigit() } }
        // Short words are letters of a plate ("KRE AB 123") or small words, no names.
        if (words.size !in 1..MAX_CODE + MAX_SERIES || words.any { it.length in 2..3 && SpellingAlphabet.letterFor(it) == null }) return none
        val sure = tokens.size > words.size || spelling || words.any { it.length == 1 || SpellingAlphabet.letterFor(it) != null }
        // "Miesbach 12" is a place with a number behind it.
        if (!sure || words.size == 1 && (words[0].length == 1 || readName(words[0]).how != null)) return none
        val plate = joinLetters(tokens) { SpellingAlphabet.letterFor(it) ?: it[0].uppercaseChar() } ?: return none
        return when (val r = readPlate(plate, input, isJoined = true).result) {
            is ParseResult.Match -> ParseResult.Ambiguous(listOf(primary(r.region)))
            is ParseResult.Ambiguous -> ParseResult.Ambiguous(r.candidates.map(::primary).distinctBy { it.code })
            is ParseResult.NotFound -> none
        }
    }

    /** The words of [input]; a code with an umlaut may be written without it ("toel ab 12"). */
    private fun split(input: String): List<String> =
        TOKEN_SPLIT.split(input.trim()).filter { it.isNotEmpty() }.mapIndexed { i, t -> if (i == 0) withUmlaut(t) ?: t else t }

    companion object {
        /** Levenshtein distance; stops with [limit] + 1 as soon as it is larger than [limit]. */
        internal fun editDistance(a: String, b: String, limit: Int): Int {
            if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
            var previous = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val current = IntArray(b.length + 1)
                current[0] = i
                var rowMin = current[0]
                for (j in 1..b.length) {
                    current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                    rowMin = minOf(rowMin, current[j])
                }
                if (rowMin > limit) return limit + 1
                previous = current
            }
            return previous[b.length]
        }

        const val MAX_CODE = 3
        const val MAX_SERIES = 2
        private const val MAX_NUMBER = 6
        private const val MAX_GROUPS = 4
        private const val MIN_NAME = 3
        private const val MAX_NAME_WORDS = 6

        /** The word a French code is often said with ("Département 75"). */
        private const val DEPARTEMENT = "departement"

        private const val MIN_ADJECTIVE = 3

        /** Everyday words that only look like the adjective of a place (Leer, Siegen, Manche, Burg); from a comparison with word lists of both languages. */
        private val NO_ADJECTIVES = setOf("border", "burger", "eurer", "further", "hager", "hammer", "leerer", "mancher", "minder", "norder", "reger", "roter", "selber", "sieger")

        /** In front of the name of a city, folded; not said ("Freie Hansestadt Bremen", "Powiat augustowski"). */
        private val TITLES = setOf(
            "freie", "und", "hansestadt", "landeshauptstadt", "bundeshauptstadt", "hauptstadt", "universitatsstadt", "bundesstadt", "powiat", "kraj", "grafschaft", "herzogtum",
        )
        private val DISTRICT = setOf("kreis", "landkreis", "lk")

        /** Between the words of a name, folded; written in many ways or left out ("Frankfurt/Main", "Neustadt a. d. Aisch"). */
        private val LINKS = setOf("a", "am", "an", "b", "d", "im", "in", "ob", "aus", "von", "from", "of")
        private val RIVERS = setOf("main", "rhein", "neckar", "inn", "lech", "donau", "isar", "elbe", "weser", "saale", "spree", "havel", "mosel", "ruhr", "fulda", "leine", "saar", "aare", "limmat")
        private const val SAINT = "sankt"

        /** What a text about diplomats calls them; the packs say "Diplomaten: Italien" and "Diplomats: Italy". */
        private const val DIPLOMAT = "diplomat"
        private val DIPLOMATS = setOf(DIPLOMAT, "diplomaten", "diplomats", "diplomatic", "diplomatenkennzeichen", "diplomatenauto", "diplomatenwagen", "botschaft", "botschafter", "embassy", "ambassador")

        private val UMLAUTS = listOf("ae" to "ä", "oe" to "ö", "ue" to "ü")
        val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")
        private val CODE_WITH_NUMBER = Regex("(\\p{L}+) ?[0-9]+")
        private val RUNS = Regex("\\p{N}+|\\p{L}+")

        /** The E or H at the end of a German plate, said as a word of its own. */
        private val SUFFIX = Regex("(\\d) ([EHeh])$")
        val NAME_NOISE = setOf("kreis", "landkreis", "stadtkreis", "stadt", "lk", "sk", "der", "die", "das")

        /**
         * Lower case, no diacritics, no administrative filler words. The German spellings without umlauts (ae, oe, ue)
         * fold to the same letter as the umlaut, so "Muenchen" and "mue" find München; both sides are folded alike.
         */
        fun foldName(name: String): String {
            val plain = Normalizer.normalize(name.lowercase(Locale.ROOT).replace("ß", "ss"), Normalizer.Form.NFD)
                .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
                .replace("ae", "a").replace("oe", "o").replace("ue", "u")
            return TOKEN_SPLIT.split(plain).filter { it.isNotEmpty() && it !in NAME_NOISE }.joinToString(" ")
        }

        /**
         * A name as people say it, folded further than [foldName]: without the title of a city ("Hansestadt Rostock") and the
         * small words within a name ("Frankfurt am Main", "Frankfurt/Main"), and "St." written out.
         */
        fun foldPlace(name: String): String {
            val words = foldName(name).split(' ').filter { it !in TITLES || it == "und" }.dropWhile { it in TITLES }
            return words.mapIndexedNotNull { i, word ->
                when {
                    i in 1 until words.lastIndex && word in LINKS -> null
                    word == "st" && i < words.lastIndex -> SAINT
                    word in DIPLOMATS -> DIPLOMAT
                    else -> word
                }
            }.joinToString(" ")
        }

        /** Whether [name] contains the text of a search, in one way or the other of writing it. */
        fun isInName(query: String, name: String): Boolean =
            listOf(::foldName, ::foldPlace).any { fold -> fold(query).let { it.isNotEmpty() && fold(name).contains(it) } }

        /** What somebody or something from [place] is called in German: Hamburger, Bremer, Dresdner, Basler, Hannoveraner. */
        private fun adjectives(place: String): List<String> = listOfNotNull(
            place + "er",
            place.dropLast(2).takeIf { place.endsWith("en") }?.let { it + "er" },
            place.dropLast(2).takeIf { place.endsWith("en") }?.let { it + "ner" },
            (place + "r").takeIf { place.endsWith("e") },
            "zurcher".takeIf { place == "zurich" },
            (place + "aner").takeIf { place.endsWith("er") },
            place.dropLast(2).takeIf { place.endsWith("el") }?.let { it + "ler" },
        )
    }
}
