// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Spelling, words that announce a plate and questions about plates, with the real packs. */
class SpellingTest {
    private val packs = ShippedAssets.packs.values.toList()
    private val aliases = CountryAliases.of(packs, ShippedAssets.texts)
    private val parsers = packs.associate { it.code to it.parser("de", ShippedAssets.texts) }
    private fun resolve(text: String, selected: String = "DE", fuzzy: Boolean = true) =
        SpokenResolver.resolve(listOf(text), selected, aliases, parsers, fuzzy) { code -> packs.first { it.code == code }.regions.isNotEmpty() }
    private fun read(text: String, selected: String = "DE") = resolve(text, selected).let { "${it.chosen?.countryCode} ${it.match?.code}" }
    private fun offered(text: String, fuzzy: Boolean = true) = resolve(text, fuzzy = fuzzy).let { r ->
        assertNull(r.match, text); (r.ambiguous?.result as? ParseResult.Ambiguous)?.candidates.orEmpty().map { it.code }
    }

    @Test fun `every word stands for its first letter`() =
        assertEquals(emptyList(), SpellingAlphabet.words.filter { SpellingAlphabet.letterFor(it) != it[0].uppercaseChar() })
    @Test fun `no word is a code or a place`() {
        val words = SpellingAlphabet.words.map { it.lowercase() }.toSet()
        assertEquals(emptyList(), packs.flatMap { p -> p.regions.filter { it.code.lowercase() in words || it.name.lowercase() in words }.map { p.code + " " + it.code } })
    }
    @Test fun `no place is read as spelled letters`() {
        val split = { name: String -> PlateParser.TOKEN_SPLIT.split(name).filter { it.isNotEmpty() } }
        assertEquals(emptyList(), packs.flatMap { p -> p.regions.flatMap { listOfNotNull(it.name, it.origin) } }
            .filter { name -> split(name).let { t -> t.isNotEmpty() && t.all { SpellingAlphabet.letterFor(it) != null } } })
    }
    @Test fun `names are compared by their sound`() {
        for ((letter, words) in mapOf('U' to "Ulrich Ullrich Ulrike", 'S' to "Siegfried Sigfried Sophie Sofie", 'T' to "Theodor Teodor", 'P' to "Philipp Philip",
            'V' to "Viktor Victor", 'W' to "Walter Walther Wilhelm", 'M' to "Martha Marta Marie Mathias Matthias", 'K' to "Karl Kaufmann Kauffmann", 'C' to "Carl Cäsar Caesar"))
            for (w in words.split(' ')) assertEquals(letter, SpellingAlphabet.letterFor(w), w)
        assertNull(SpellingAlphabet.letterFor("Restaurant")); assertNull(SpellingAlphabet.letterFor("M")); assertNull(SpellingAlphabet.letterFor(""))
    }
    @Test fun `spelling after a keyword and with other names`() {
        for ((said, code) in mapOf(
            "Kennzeichen Martha Anton" to "MA", "Kennzeichen Marie Anton 12" to "MA", "Ullrich Leopold" to "UL", "Kennzeichen M Berta 12" to "MB",
            "Ich habe gerade ein Kennzeichen gesehen Martha Berta 12" to "MB", "M wie Martha B wie Berta 12" to "MB", "M for Mike B for Bravo" to "MB",
            "Das Auto da vorne hat das Kennzeichen M AB 123" to "M", "MB 12 Kennzeichen gesehen" to "MB",
        )) assertEquals("DE $code", read(said), said)
    }
    @Test fun `a word no alphabet has is only offered, and never for typed text`() {
        assertEquals(listOf("KR"), offered("Kunigunde Rosalinde 12"))
        assertEquals(listOf("KR"), offered("buchstabiert Kunigunde Rosalinde"))
        assertEquals(emptyList(), offered("Kunigunde Rosalinde 12", fuzzy = false))
        assertEquals(emptyList(), offered("Guten Morgen"))
    }
    @Test fun `the word Land names a country or belongs to a place`() {
        for (said in listOf("Land Österreich W 1234", "Land Österreich Kennzeichen Wilhelm 1234", "Kennzeichen W 1234 Land Österreich", "W 1234 aus dem Land Österreich"))
            assertEquals("AT W", read(said), said)
        assertEquals("AT IL", read("Innsbruck Land", "AT"))
    }
    @Test fun `a typed name that is a plate too offers both, a spoken one is its letter`() {
        assertEquals(listOf("P", "PA"), offered("PAUL 12", fuzzy = false))
        assertEquals("H", offered("HANS 12", fuzzy = false).first())
        assertTrue(offered("KARL 12", fuzzy = false).let { it.first() == "K" && "KA" in it })
        for ((said, code) in mapOf("Paul 12" to "P", "Hans 12" to "H", "Karl 12" to "K")) assertEquals("DE $code", read(said), said)
        assertEquals("M", resolve("Martha 12", fuzzy = false).match?.code)
        assertEquals("MB", resolve("M Berta 12", fuzzy = false).match?.code)
    }
    @Test fun `two series letters are no name`() {
        assertNull(SpellingAlphabet.letterFor("ZO")); assertEquals('Z', SpellingAlphabet.letterFor("Zoe"))
        for ((said, code) in mapOf("M ZO 123" to "M", "B ZO 123" to "B", "H ZO 12" to "H", "S ZO 1" to "S", "G ZO 1" to "G"))
            for (fuzzy in listOf(true, false)) assertEquals(code, resolve(said, fuzzy = fuzzy).match?.code, said)
    }
    @Test fun `no two letters behind a code change it`() {
        val pairs = ('A'..'Z').flatMap { a -> ('A'..'Z').map { b -> "$a$b" } }
        val codes = packs.first { it.code == "DE" }.regions.map { it.code }.filter { it.length == 1 }
        assertEquals(emptyList(), codes.flatMap { c -> pairs.map { "$c $it 12" } }.filter { (parsers.getValue("DE").parse(it) as? ParseResult.Match)?.region?.code != it.take(1) })
    }
    @Test fun `a country behind an announced plate counts`() {
        for (said in listOf(
            "Das Auto da vorne hat das Kennzeichen W 1234 aus Österreich", "The car over there has the plate W 1234 from Austria",
            "Das Auto da vorne hat das Kennzeichen W 1234 Österreich", "Das Auto aus Österreich da vorne hat das Kennzeichen W 1234",
        )) assertEquals("AT W", read(said), said)
        assertEquals("DE W", read("Das Auto da vorne hat das Kennzeichen W AB 1234 aus Deutschland", "AT"))
        assertEquals("DE W", read("Das Auto da vorne hat das Kennzeichen W AB 1234"))
        assertEquals("NL null", read("Das Auto da vorne hat das Kennzeichen AB 123 C aus Holland"))
    }
    @Test fun `the country behind the plate beats the one the car is in`() {
        for ((said, found) in mapOf(
            "Das Auto hier in Deutschland hat das Kennzeichen AB 123 C aus Holland" to "NL null", "The car here in Germany has the plate AB 123 C from Belgium" to "BE null",
            "Das Auto hier in Deutschland hat das Kennzeichen W 1234 aus Österreich" to "AT W", "Das Auto aus Österreich hat das Kennzeichen W 1234" to "AT W",
        )) assertEquals(found, read(said), said)
    }
    @Test fun `a place before the keyword and only a country behind it`() {
        for ((said, found) in mapOf(
            "Zürich ist das Kennzeichen in der Schweiz" to "CH ZH", "Wien Kennzeichen Österreich" to "AT W", "Wien ist das Kennzeichen aus dem Land Österreich" to "AT W",
        )) assertEquals(found, read(said), said)
        assertEquals("DE K", read("Köln ist das Kennzeichen in Deutschland", "AT"))
        // Three codes are called München, so it is a choice, but one of Germany.
        assertEquals("DE", resolve("München ist das Kennzeichen in Deutschland", "AT").ambiguous?.countryCode)
    }
    @Test fun `where the car is, is never its plate`() {
        val choice = "Das Auto da vorne hat das Kennzeichen München"
        for (fuzzy in listOf(true, false)) resolve(choice, fuzzy = fuzzy).let { r -> assertNull(r.chosen); assertEquals("DE", r.ambiguous?.countryCode) }
        assertEquals(listOf("P", "PA"), offered("Das Auto da vorne hat das Kennzeichen PAUL 12", fuzzy = false))
        // Whatever cannot be read as a plate stores nothing, in no country and in no form.
        val forms = listOf(
            "Das Auto da vorne hat das Kennzeichen %p", "Da ist ein Kennzeichen %p", "Da vorne ist das Kennzeichen %p", "Ich sehe da drüben ein Kennzeichen %p",
            "Das Auto da hinten hat das Kennzeichen %p aus Deutschland", "The car over there has the plate %p", "There is the plate %p",
        )
        val stored = packs.filter { it.regions.isNotEmpty() }.flatMap { pack -> forms.flatMap { form -> listOf("Qqqqqq", "Qqqqqq 00").map { form.replace("%p", it) } }
            .filter { resolve(it, pack.code).chosen != null }.map { pack.code + ": " + it } }
        assertEquals(emptyList(), stored)
    }
    @Test fun `a plate named before the keyword still counts`() {
        for ((said, found) in mapOf(
            "MB ist das Kennzeichen vom Auto da vorne" to "DE MB", "Martha Berta ist das Kennzeichen vom Auto dort" to "DE MB", "MB is the plate on that red one" to "DE MB",
            "MB 12 ist das Kennzeichen vom Auto da vorne" to "DE MB", "MB Kennzeichen" to "DE MB", "DA ist das Kennzeichen von Darmstadt" to "DE DA",
        )) assertEquals(found, read(said), said)
        assertEquals("DE M", read("Das Kennzeichen D M AB 123", "CH"))
    }
    @Test fun `every form of sentence finds the country, whichever is selected`() {
        val names = mapOf("DE" to "Deutschland", "AT" to "Österreich", "CH" to "der Schweiz", "PL" to "Polen", "RO" to "Rumänien", "SI" to "Slowenien", "BG" to "Bulgarien")
        val plates = mapOf("DE" to "M AB 123", "AT" to "W 1234 AB", "CH" to "ZH 1234", "PL" to "DBA 12345", "RO" to "CJ 12 ABC", "SI" to "LJ 12 345", "BG" to "CB 1234 AB")
        val forms = listOf(
            "Das Auto da vorne hat das Kennzeichen %p aus %c", "Das Auto in %o hat das Kennzeichen %p aus %c", "Ich sehe hier ein Auto mit dem Kennzeichen %p aus %c",
            "Das Auto aus %c hat das Kennzeichen %p", "Kennzeichen %p aus %c", "%p aus %c", "Kennzeichen aus %c %p", "In %c gesehen %p",
        )
        val all = packs.filter { it.regions.isNotEmpty() }.map { it.code }.flatMap { selected ->
            names.keys.flatMap { c -> forms.map { form ->
                val said = form.replace("%p", plates.getValue(c)).replace("%c", names.getValue(c)).replace("%o", if (c == "DE") "Österreich" else "Deutschland")
                "$selected: $said" to (read(said, selected) == "$c ${plates.getValue(c).substringBefore(' ')}")
            } }
        }
        assertEquals(10 * 7 * 8, all.size)
        assertEquals(emptyList(), all.filterNot { it.second }.map { it.first })
    }
    @Test fun `a plate the selected country does not know is taken only from the one country that does`() {
        val countries = packs.map { it.toCountry("de", ShippedAssets.texts) }
        fun others(text: String, selected: String, spoken: Boolean) = FormatSearch.others(listOf(text), countries, selected, spoken) { parsers.getValue(it.code) }
            .map { (c, r) -> c.code + " " + ((r as? ParseResult.Match)?.region?.code ?: "?") }
        assertEquals(listOf("DE R"), others("Rosa 1234", "CH", spoken = true))
        assertEquals(listOf("DE R"), others("Ruth 1234", "CH", spoken = true).filter { it.startsWith("DE") })
        assertEquals(setOf("DE D", "IE D"), others("Dirk 1234", "AT", spoken = true).toSet())
        // Typed, Germany has two readings: it stays in the list, so that no other country is taken for the only one.
        assertTrue("DE ?" in others("PAUL 12", "CH", spoken = false))
    }
    @Test fun `a name on the way to a place keeps the places in the live search`() {
        fun live(text: String, country: String = "DE") = parsers.getValue(country).suggest(text).map { it.code }
        for ((text, letter, place) in listOf(Triple("Karl", "K", "KA"), Triple("Frank", "F", "FF"), Triple("Linda", "L", "LI")))
            live(text).let { assertEquals(letter, it.first(), text); assertTrue(place in it, "$text: $it") }
        assertTrue("972" in live("Martin", "FR"))
        assertEquals(listOf("MA"), live("Martha Anton"))
    }
    @Test fun `a question about plates names its country`() {
        for ((said, code) in mapOf(
            "Wie funktionieren Kennzeichen in Österreich?" to "AT", "Wie sehen Kennzeichen in den Niederlanden aus" to "NL", "wie funktionieren Nummernschilder in Polen" to "PL",
            "How do licence plates work in Ireland" to "IE", "Erkläre Kennzeichen in Tschechien" to "CZ", "Wie funktionieren Kennzeichen" to "DE", "Wie sieht ein Kennzeichen aus" to "DE",
            "How does a licence plate work?" to "DE", "How do licence plates work" to "DE",
        )) { val r = resolve(said); assertEquals(code, r.question, said); assertTrue(r.attempts.isEmpty()) }
    }
    @Test fun `a question that is not understood is neither answered nor a find`() {
        for (said in listOf("Wie funktionieren Kennzeichen in Atlantis", "Wie funktionieren französische Kennzeichen"))
            resolve(said).let { assertNull(it.question, said); assertNull(it.match, said); assertNull(it.ambiguous, said) }
        assertNull(resolve("Kennzeichen M AB 123").question)
    }
}
