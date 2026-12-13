// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class StateGroupsTest {
    private val m = Region("M", "München", state = "Bayern")
    private val mb = Region("MB", "Miesbach", state = "Bayern")
    private val al = Region("AL", "Altena", retired = true, state = "Bayern")
    private val ab = Region("ÄB", "Äbtissin", state = "Ärgerland")
    private val b = Region("B", "Berlin", state = "Berlin")
    private val y = Region("Y", "Bundeswehr", special = true, state = "Landesweit")
    private val none = Region("Z", "Zeta")
    private val de = Country("DE", "Germany", listOf(y, al, m, mb, b, ab, none))

    @Test fun `groups by state, sorted, nationwide and stateless last`() {
        val groups = Atlas().byState(de)
        assertEquals(listOf("Ärgerland", "Bayern", "Berlin", "Landesweit", null), groups.map { it.state })
    }

    @Test fun `regular entries come before bonus ones and progress counts them apart`() {
        val atlas = Atlas().mark(de, mb, 1).mark(de, al, 2)
        val bayern = atlas.byState(de).single { it.state == "Bayern" }
        assertEquals(listOf("M", "MB", "AL"), bayern.entries.map { it.region.code })
        assertEquals(Progress(1, 2, 1), bayern.progress)
    }

    @Test fun `every region of the real packs lands in exactly one group`() {
        for (name in listOf("de", "at", "ch", "fr")) {
            val pack = CountryPack.parse(File("../app/src/main/assets/packs/$name.json").readText())
            val country = pack.toCountry("de")
            val groups = Atlas().byState(country)
            assertEquals(country.regions.size, groups.sumOf { it.entries.size }, name)
        }
    }
}
