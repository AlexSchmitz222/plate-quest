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

/**
 * Turns free text ("M AB 123", "mab123", "Kreis Miesbach", "Martha Anton Berta 12") into a
 * [Region] of the given set. A code may be listed more than once with names in several languages:
 * all names are searched, the first region with a code is the one returned. Only the origin code is looked at, the rest of a plate is dropped.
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
    private val foldedNames: List<Pair<Region, String>> = regions.map { it to foldName(it.name) }

    /**
     * [fuzzy] also forgives a place a speech recogniser heard slightly wrong; that never gives a [ParseResult.Match]
     * (the nearest places are only offered), and it is off for typed text and the live search. [spoken] says that a first
     * name stands for its letter and nothing else (see [alsoRunTogether]).
     */
    fun parse(input: String, fuzzy: Boolean = false, spoken: Boolean = fuzzy): ParseResult = when (val r = parseAny(input, fuzzy, spoken)) {
        is ParseResult.Match -> ParseResult.Match(primary(r.region))
        // Still a choice with one left: a place heard slightly wrong is only ever offered.
        is ParseResult.Ambiguous -> ParseResult.Ambiguous(r.candidates.map(::primary).distinctBy { it.code })
        is ParseResult.NotFound -> r
    }

    /** The first region listed with the code of [region]: the one in the app language, also when another name matched. */
    private fun primary(region: Region): Region = byCode[region.code.uppercase(Locale.ROOT)] ?: region

    /**
     * Whether [tokens] are a whole plate that starts with one of the codes ("OF", "AB", "123"), written like one of
     * the country's [formats]. A speech recogniser may say digits and series letters in pieces ("OF A B 1 23").
     */
    fun isWholePlate(tokens: List<String>): Boolean {
        val code = tokens.firstOrNull() ?: return false
        if (byCode[code.uppercase(Locale.ROOT)] == null) return false
        val groups = mutableListOf<String>()
        for (piece in tokens.drop(1).flatMap { t -> RUNS.findAll(t).map { it.value } }) {
            val last = groups.lastOrNull()
            val joins = last != null && last.last().isDigit() == piece[0].isDigit() && (piece[0].isDigit() || piece.length == 1)
            if (joins) groups[groups.lastIndex] = last + piece else groups += piece
        }
        val asSaid = tokens.joinToString(" ")
        val joined = (listOf(code) + groups).joinToString(" ")
        return formats.any { it.matches(asSaid) || it.matches(joined) }
    }

    private fun parseAny(input: String, fuzzy: Boolean, spoken: Boolean): ParseResult {
        val tokens = TOKEN_SPLIT.split(input.trim()).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ParseResult.NotFound(input)

        // The whole input is a code of its own, also one with punctuation ("1-1").
        byCode[input.trim().uppercase(Locale.ROOT)]?.let { return ParseResult.Match(it) }

        // A single token that is a code of its own, also one with digits ("75", "2A" in France).
        if (tokens.size == 1) byCode[tokens[0].uppercase(Locale.ROOT)]?.let { return ParseResult.Match(it) }

        // Letters said one by one and heard as separate words ("M E" for ME): without digits the joined letters are the code.
        if (tokens.size in 2..MAX_CODE && tokens.all { it.length == 1 && it[0].isLetter() }) {
            byCode[tokens.joinToString("").uppercase(Locale.ROOT)]?.let { return ParseResult.Match(it) }
        }

        val spelled = spelledOut(tokens)
        val words = spelled ?: tokens
        val hasDigit = words.any { token -> token.any { it.isDigit() } }

        if (hasDigit || spelled != null) {
            val plate = parsePlate(words, input)
            if (spelled != null && !spoken) alsoRunTogether(plate, tokens, input)?.let { return it }
            if (plate !is ParseResult.NotFound) return plate
            // Plates that end in the code, as old French ones ("123 ABC 75"): codes with digits only.
            return byCode[words.last().uppercase(Locale.ROOT)]?.takeIf { r -> r.code.any { it.isDigit() } }
                ?.let { ParseResult.Match(it) } ?: plate
        }

        // Letters only: a whole code first, then a place name, then a code run together.
        val joined = words.joinToString("").uppercase(Locale.ROOT)
        if (words.size == 1) byCode[joined]?.let { return ParseResult.Match(it) }
        val byName = parseName(input)
        if (byName !is ParseResult.NotFound) return byName
        val plate = parsePlate(words, input)
        if (plate !is ParseResult.NotFound) return plate
        // Last resort, for a place a recogniser heard slightly wrong ("Miesbah"): the nearest names, if they are near enough.
        return if (fuzzy) parseFuzzy(input) else plate
    }

    /**
     * "PAUL 12" typed may be the name for P or the plate PA-UL 12: both are offered, the [spelled] reading first. Null if
     * the text is no such plate. Spoken, a name is a name, so this is only for typed text.
     */
    private fun alsoRunTogether(spelled: ParseResult, tokens: List<String>, input: String): ParseResult? {
        if (tokens[0].length == 1 || tokens.size < 2 || !tokens[1][0].isDigit()) return null
        val plates = regionsOf(parsePlate(tokens, input)).ifEmpty { return null }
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
        val tokens = TOKEN_SPLIT.split(input.trim()).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val spelled = spelledOut(tokens)
        // One name alone may also be the start of a place ("Karl" is K, or the way to Karlsruhe): the places stay below it.
        val named = if (spelled != null && tokens.size == 1) fromParse(input).map { it to 0 } else emptyList()
        if (spelled != null && tokens.size > 1 || tokens.any { t -> t.any { it.isDigit() } }) return fromParse(input).map { it to 0 }
        val query = foldName(input)
        val code = tokens.joinToString("").uppercase(Locale.ROOT)
        if (query.isEmpty()) return fromParse(input).map { it to 0 }
        fun rank(containsToo: Boolean) = foldedNames.mapNotNull { (region, name) ->
            val origin = region.origin?.let { foldName(it) }.orEmpty()
            val rank = when {
                region.code.uppercase(Locale.ROOT) == code -> 0
                name.startsWith(query) || origin.startsWith(query) -> 1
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

    private fun parsePlate(tokens: List<String>, input: String): ParseResult {
        // Letters said one by one before the digits ("Z H 123456"): the joined letters are the code when the first letter alone is none.
        // Where both exist ("M E 123") the first letter and a series letter is the usual reading, as typed.
        val lead = tokens.takeWhile { it.length == 1 && it[0].isLetter() }
        if (lead.size in 2..MAX_CODE && tokens.size > lead.size && tokens[lead.size].any { it.isDigit() } && byCode[lead.first().uppercase(Locale.ROOT)] == null) {
            byCode[lead.joinToString("").uppercase(Locale.ROOT)]?.let { return ParseResult.Match(it) }
        }
        val first = tokens.first().uppercase(Locale.ROOT)
        val letters = first.takeWhile { it.isLetter() }
        // Diplomats in Germany: "0 17-123" is the code "0-17".
        if (first == "0" && tokens.size > 1) byCode["0-${tokens[1]}"]?.takeIf { it.special }?.let { return ParseResult.Match(it) }
        // A state body plate: "NRW 5-1234" is the code "NRW 5" (the digit before the hyphen), also "BD 4-123".
        if (first.length == letters.length && tokens.size > 1 && tokens[1].all { it.isDigit() }) {
            byCode["$letters ${tokens[1]}"]?.takeIf { it.special }?.let { return ParseResult.Match(it) }
        }
        // Countries whose code is not at the start of the plate.
        if (letters.isEmpty() && layout == PlateLayout.SECOND_CHARACTER) {
            // "1A2 3456", run together "1A23456", or as a speech recogniser splits it: "1 A 2 3456". The first group is a
            // digit, one or two letters and digits ("1AB 1234"), so "1-ABC-123" (Belgian) is no Czech plate.
            fun czechLetters(group: String) = group.takeWhile { it.isLetter() }.takeIf { l ->
                l.length in 1..2 && group.drop(l.length).all { it.isDigit() }
            }
            val code = when {
                first.length >= 2 && first[0].isDigit() && first[1].isLetter() -> czechLetters(first.drop(1))?.first()
                first.length == 1 && first[0].isDigit() && tokens.size > 1 && tokens[1].first().isLetter() -> czechLetters(tokens[1])?.first()
                else -> null
            }
            code?.let { byCode[it.uppercaseChar().toString()] }?.let { return ParseResult.Match(it) }
        }
        if (letters.isEmpty() && layout == PlateLayout.AFTER_NUMBER) {
            // "241-D-12345", "241 D 12345" or run together "241D12345".
            val code = if (first.all { it.isDigit() } && tokens.size > 1) tokens[1].takeWhile { it.isLetter() }
            else Regex("\\d{2,3}(\\p{L}{1,2})\\d*").matchEntire(first)?.groupValues?.get(1)
            code?.takeIf { it.isNotEmpty() }?.let { byCode[it.uppercase(Locale.ROOT)] }?.let { return ParseResult.Match(it) }
        }
        // Other special codes may be digits.
        if (letters.isEmpty()) return byCode[first]?.takeIf { it.special }?.let { ParseResult.Match(it) } ?: ParseResult.NotFound(input)
        // "M AB 123": the first token alone is the code. "MAB 123" / "MAB123": it may be run together.
        val separated = first.length == letters.length && tokens.size > 1 && tokens[1].first().isLetter()

        byCode[letters]?.let { return ParseResult.Match(it) }
        if (separated) return ParseResult.NotFound(input)

        // Run together ("MAB123"): the code is a 1-3 letter prefix, 1-2 letters may follow.
        val rest = (listOf(first.drop(letters.length)) + tokens.drop(1)).filter { it.isNotEmpty() }.joinToString(" ")
        val candidates = (1..minOf(MAX_CODE, letters.length - 1))
            .filter { letters.length - it in 1..MAX_SERIES }
            .filter { n -> formats.isEmpty() || formats.any { it.matches("${letters.take(n)} ${letters.drop(n)} $rest") } }
            .mapNotNull { byCode[letters.take(it)] }
        return when (candidates.size) {
            0 -> ParseResult.NotFound(input)
            1 -> ParseResult.Match(candidates.single())
            else -> ParseResult.Ambiguous(candidates)
        }
    }

    private fun parseName(input: String): ParseResult {
        val query = foldName(input)
        if (query.isEmpty()) return ParseResult.NotFound(input)
        val exact = foldedNames.filter { it.second == query }.map { it.first }
        val found = exact.ifEmpty {
            val queryWords = query.split(' ')
            foldedNames.filter { (_, name) -> name.split(' ').toSet().containsAll(queryWords) }.map { it.first }
        }
        // A current code beats a retired or special one for the same place.
        val hits = found.distinctBy { it.code }.let { all -> all.filterNot { it.bonus }.ifEmpty { all } }
        return when (hits.size) {
            0 -> ParseResult.NotFound(input)
            1 -> ParseResult.Match(hits.single())
            else -> ParseResult.Ambiguous(hits)
        }
    }

    /**
     * The code is spelled with alphabet words, single letters in between are fine ("Martha B 12"): returns the letters
     * followed by the digit tokens. A text that starts with a whole code is none ("LEO A 1").
     */
    private fun spelledOut(tokens: List<String>): List<String>? {
        if (tokens[0].length > 1 && byCode[tokens[0].uppercase(Locale.ROOT)] != null) return null
        if (tokens.none { it.length > 1 && SpellingAlphabet.letterFor(it) != null }) return null
        return joinLetters(tokens) { SpellingAlphabet.letterFor(it) }
    }

    /** One letter for each word in front of the digits; null if a word gives none or letters follow the digits. */
    private fun joinLetters(tokens: List<String>, letterOf: (String) -> Char?): List<String>? {
        val spelled = tokens.takeWhile { t -> t.none { it.isDigit() } }
        val rest = tokens.drop(spelled.size)
        if (spelled.isEmpty() || rest.any { t -> t.none { it.isDigit() } }) return null
        val letters = spelled.map { if (it.length == 1) it[0].uppercaseChar() else letterOf(it) ?: return null }
        return listOf(letters.joinToString("")) + rest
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
        if (!sure || words.size == 1 && (words[0].length == 1 || parseName(words[0]) !is ParseResult.NotFound)) return none
        val plate = joinLetters(tokens) { SpellingAlphabet.letterFor(it) ?: it[0].uppercaseChar() } ?: return none
        return when (val r = parsePlate(plate, input)) {
            is ParseResult.Match -> ParseResult.Ambiguous(listOf(primary(r.region)))
            is ParseResult.Ambiguous -> ParseResult.Ambiguous(r.candidates.map(::primary).distinctBy { it.code })
            is ParseResult.NotFound -> none
        }
    }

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
        val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")
        private val RUNS = Regex("\\p{N}+|\\p{L}+")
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
    }
}
