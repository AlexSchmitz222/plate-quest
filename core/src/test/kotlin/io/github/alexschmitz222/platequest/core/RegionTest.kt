// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RegionTest {
    @Test fun titleDropsTheStateOfASingleStateSpecialPlate() {
        val r = Region("NRW 5", "Nordrhein-Westfalen: Innenministerium (mit Polizei)", special = true, state = "Nordrhein-Westfalen")
        assertEquals("Innenministerium (mit Polizei)", r.title)
        assertEquals("Nordrhein-Westfalen: Innenministerium (mit Polizei)", r.name)
    }

    @Test fun titleKeepsPlainNamesAndSharedCodes() {
        assertEquals("Augsburg", Region("A", "Augsburg", state = "Bayern").title)
        assertEquals("Börde / Rems-Murr-Kreis", Region("BK", "Börde / Rems-Murr-Kreis", states = listOf("Sachsen-Anhalt", "Baden-Württemberg")).title)
        assertEquals("Bund: Bundestag", Region("0-1", "Bund: Bundestag").title)
    }

    @Test fun titleNeverBecomesEmpty() {
        assertEquals("Bayern: ", Region("X", "Bayern: ", state = "Bayern").title)
    }

    @Test fun abbreviationIsTheShortLastBracket() {
        val r = Region("0-300", "Diplomaten: Plattform der Vereinten Nationen (UNOOSA/UN-SPIDER)", special = true, state = "Diplomaten")
        assertEquals("UNOOSA/UN-SPIDER", r.abbreviation)
        assertEquals("Plattform der Vereinten Nationen (UNOOSA/UN-SPIDER)", r.title)
    }

    @Test fun abbreviationIgnoresLongOrLowercaseBrackets() {
        assertNull(Region("NRW 5", "Innenministerium (mit Polizei)", state = null).abbreviation)
        assertNull(Region("A", "Augsburg").abbreviation)
        assertNull(Region("AK", "Altenkirchen (Westerwald)").abbreviation)
        assertNull(Region("BD 3", "Bundesrat (Bundesrat)", special = true).abbreviation)
        assertNull(Region("X", "Name (eine sehr lange Erklärung in Klammern)").abbreviation)
    }
}
