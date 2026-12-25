// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpokenInputTest {
    private val aliases = CountryAliases(
        mapOf("luxemburg" to setOf("LU"), "luxembourg" to setOf("LU"), "osterreich" to setOf("AT"), "austria" to setOf("AT"), "deutschland" to setOf("DE")),
        mapOf("de" to setOf("DE"), "d" to setOf("DE"), "at" to setOf("AT"), "a" to setOf("AT"), "lu" to setOf("LU"), "l" to setOf("LU"), "b" to setOf("BE")),
    )
    private val m = Region("M", "München")
    private val berlin = Region("B", "Berlin")
    private val mb = Region("MB", "Miesbach")
    private val w = Region("W", "Wien")
    private val parsers = mapOf("DE" to PlateParser(listOf(m, mb, berlin)), "BE" to PlateParser(emptyList()), "AT" to PlateParser(listOf(w)), "LU" to PlateParser(listOf(Region("LU", "Luxembourg"))))
    private fun resolve(text: String, selected: String = "DE") =
        SpokenResolver.resolve(listOf(text), selected, aliases, parsers) { it != "LU" && it != "BE" }

    @Test fun `the word Kennzeichen in front is left out`() = assertEquals(m, resolve("Kennzeichen M AB 123").match)
    @Test fun `English filler words are left out`() = assertEquals(mb, resolve("the license plate is MB 12").match)
    @Test fun `filler behind the plate is left out`() = assertEquals(m, resolve("M AB 123 bitte").match)
    @Test fun `a country name in front picks the country`() {
        val r = resolve("Österreich W 1234")
        assertEquals("AT", r.chosen?.countryCode); assertEquals(w, r.match)
    }
    @Test fun `a country name behind the plate picks the country`() = assertEquals("AT", resolve("W 1234 Austria").chosen?.countryCode)
    @Test fun `in front of the country is skipped`() = assertEquals("AT", resolve("Kennzeichen in Österreich W 1234").chosen?.countryCode)
    @Test fun `a code in front picks the country when digits follow`() = assertEquals("AT", resolve("AT W 123").chosen?.countryCode)
    @Test fun `spelled letters are not taken for a country code`() = assertEquals(mb, resolve("M B", "DE").match)
    @Test fun `a country without regions is taken as a whole`() {
        val r = resolve("Luxemburg AB 1234")
        assertEquals("LU", r.chosen?.countryCode); assertTrue(r.chosen?.wholeCountry == true)
    }
    @Test fun `a one letter strip code does not turn a plate of the selected country into another country`() {
        val r = resolve("B AB 1234")
        assertEquals("DE", r.chosen?.countryCode); assertEquals(berlin, r.match)
    }
    @Test fun `a plain plate still works`() { assertEquals(m, resolve("M AB 123").match); assertNull(resolve("xyzzy 12").match) }
    @Test fun `the trace lists the tries`() = assertNotNull(resolve("Kennzeichen M AB 123").attempts.firstOrNull())
}

/** The car reply goes through the same resolver with the real packs. */
class SpokenInputShippedTest {
    private val packs = ShippedAssets.packs.values.toList()
    private val aliases = CountryAliases.of(packs, ShippedAssets.texts)
    private fun resolve(text: String, selected: String = "AT", language: String = "de") = SpokenResolver.resolve(
        listOf(text), selected, aliases, packs.associate { it.code to it.parser(language, ShippedAssets.texts) },
    ) { code -> packs.first { it.code == code }.regions.isNotEmpty() }

    @Test fun `plate Luxemburg AB 1234 looks in Luxembourg`() {
        for (s in listOf("Kennzeichen Luxemburg AB 1234", "Luxembourg AB 1234", "AB 1234 Luxemburg", "LU AB 1234", "plate in Luxembourg AB 1234")) {
            val r = resolve(s); assertEquals("LU", r.chosen?.countryCode, s); assertTrue(r.chosen?.wholeCountry == true, s)
        }
    }
    @Test fun `a regional country named in the sentence`() {
        assertEquals("DE" to "M", resolve("Kennzeichen Deutschland M AB 123").let { it.chosen?.countryCode to it.match?.code })
        assertEquals("AT" to "W", resolve("Österreich W 1234", "DE").let { it.chosen?.countryCode to it.match?.code })
        assertEquals("CH" to "ZH", resolve("Schweiz Z H 123456", "DE").let { it.chosen?.countryCode to it.match?.code })
        assertEquals("FR", resolve("France AB 123 CD 75", "DE").chosen?.countryCode)
    }
    @Test fun `plain sentences keep the selected country`() {
        assertEquals("DE" to "M", resolve("Kennzeichen M AB 123", "DE").let { it.chosen?.countryCode to it.match?.code })
        assertEquals("DE" to "ME", resolve("M E", "DE").let { it.chosen?.countryCode to it.match?.code })
        assertEquals("DE" to "M", resolve("Martha 12", "DE").let { it.chosen?.countryCode to it.match?.code })
    }

    private fun german(text: String, selected: String = "DE") = resolve(text, selected).let { it.chosen?.countryCode to it.match?.code }

    @Test fun `a filler word that is a code stays when a plate follows`() {
        for (code in listOf("DE", "AN", "EIN", "FOR", "IS", "OF", "SAW", "SEE", "WAR")) for (said in listOf(
            "$code AB 123", "$code-AB 123", "$code AB123", "$code A B 1 23", "$code A 1", "Kennzeichen $code AB 123", "$code AB 123 bitte", "das ist $code AB 123",
        )) assertEquals("DE" to code, german(said), said)
    }
    @Test fun `such a code also stays when the country is named`() {
        for (said in listOf("OF AB 123 Deutschland", "OF AB 123 aus Deutschland", "Deutschland OF AB 123", "Kennzeichen OF AB 123 from Germany", "Germany Kennzeichen OF AB 123"))
            assertEquals("DE" to "OF", german(said, "AT"), said)
        for (said in listOf("IS 12 ABC", "IS 12 CAR")) {
            assertEquals("RO" to "IS", german(said, "RO"), said)
            assertEquals("RO" to "IS", german("$said Rumänien"), said)
        }
    }
    @Test fun `filler words in front of a plate still go`() {
        for (said in listOf("of M AB 123", "saw M AB 123", "the plate is M AB 123", "das war ein M AB 123", "M AB 123 aus Deutschland")) assertEquals("DE" to "M", german(said), said)
    }
    @Test fun `every regular German code is read as itself`() {
        val wrong = packs.first { it.code == "DE" }.regions.filter { !it.bonus }.map { it.code }.filter { german("$it AB 123") != "DE" to it }
        assertEquals(emptyList(), wrong)
    }
    @Test fun `such a plate is never cut down to one of the selected country`() {
        // With Austria selected "SAW AB 12" was read as "AB 12", which is an A plate there.
        for (country in packs.filter { it.code != "DE" && it.regions.isNotEmpty() }) for (code in listOf("DE", "AN", "EIN", "FOR", "IS", "OF", "SAW", "SEE", "WAR")) {
            val r = resolve("$code AB 123", country.code)
            assertTrue(r.match == null || r.match?.code == code, "${country.code}: $code AB 123 gave ${r.match?.code}")
        }
    }
    @Test fun `French country names are recognised`() {
        assertEquals("AT" to "W", german("Autriche W 1234"))
        assertEquals("DE" to "M", german("Allemagne M AB 123", "AT"))
    }
    @Test fun `DE is Germany in front of a plate and Dessau as part of one`() {
        assertEquals("DE" to "M", german("DE M AB 123", "AT"))
        assertEquals("DE" to "DE", german("DE AB 123", "AT"))
    }
    @Test fun `Aland is read as itself, not as Finland`() {
        val r = resolve("Åland 12345", "DE")
        assertEquals("AX", r.chosen?.countryCode); assertTrue(r.chosen?.wholeCountry == true)
    }
}
