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
