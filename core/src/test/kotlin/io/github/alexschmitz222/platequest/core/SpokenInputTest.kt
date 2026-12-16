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
}
