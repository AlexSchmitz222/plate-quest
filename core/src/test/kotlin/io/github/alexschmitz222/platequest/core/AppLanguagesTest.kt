// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class AppLanguagesTest {
    private fun locale(chosen: String?, vararg system: String) = AppLanguages.locale(chosen, system.map(Locale::forLanguageTag)).toLanguageTag()

    @Test fun `the language chosen in the app wins`() = assertEquals("de", locale("de", "fr-FR", "en-GB"))
    @Test fun `a translated system language is taken with its region`() {
        assertEquals("de-AT", locale(null, "de-AT"))
        assertEquals("en-GB", locale(null, "en-GB", "de-DE"))
    }
    @Test fun `the next system language is taken when the first is not translated`() = assertEquals("de-CH", locale(null, "fr-CH", "de-CH"))
    @Test fun `English when no system language is translated`() {
        assertEquals("en", locale(null, "fr-FR"))
        assertEquals("en", locale(null, "pl-PL", "nl-NL"))
        assertEquals("en", locale(null))
        assertEquals("en", locale("fr", "it-IT"))
    }
    @Test fun `the list matches the string resources`() {
        val folders = File("../app/src/main/res").list().orEmpty().filter { File("../app/src/main/res/$it/strings.xml").exists() }
        assertEquals(AppLanguages.SHIPPED.toSet(), folders.map { it.removePrefix("values").removePrefix("-").ifEmpty { "en" } }.toSet())
    }
    @Test fun `every language file names every country`() {
        for (language in ShippedAssets.texts.keys) assertEquals(emptyList(), ShippedAssets.packs.values.map { it.code }.filter { ShippedAssets.texts.getValue(language).countries[it]?.name == null }, language)
    }
}
