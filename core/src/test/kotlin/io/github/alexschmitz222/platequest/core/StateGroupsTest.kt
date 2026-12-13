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
    private val y = Region("Y", "Bundeswehr", special = true, state = "Bundesweit")
    private val none = Region("Z", "Zeta")
    private val de = Country("DE", "Germany", listOf(y, al, m, mb, b, ab, none))

    @Test fun `groups by state, sorted, nationwide and stateless last`() {
        val groups = Atlas().byState(de)
        assertEquals(listOf("Ärgerland", "Bayern", "Berlin", "Bundesweit", null), groups.map { it.state })
    }

    @Test fun `regular entries come before bonus ones and progress counts them apart`() {
        val atlas = Atlas().mark(de, mb, 1).mark(de, al, 2)
        val bayern = atlas.byState(de).single { it.state == "Bayern" }
        assertEquals(listOf("M", "MB", "AL"), bayern.entries.map { it.region.code })
        assertEquals(Progress(1, 2, 1), bayern.progress)
    }

    @Test fun `a code of two states is listed in both`() {
        val bk = Region("BK", "Börde", states = listOf("Baden-Württemberg", "Sachsen-Anhalt"))
        val country = Country("DE", "Germany", listOf(bk, m))
        val atlas = Atlas().mark(country, bk, 1)
        val groups = atlas.byState(country)
        assertEquals(listOf("Baden-Württemberg", "Bayern", "Sachsen-Anhalt"), groups.map { it.state })
        assertEquals(Progress(1, 1, 0), groups.single { it.state == "Sachsen-Anhalt" }.progress)
        assertEquals(Progress(1, 1, 0), groups.single { it.state == "Baden-Württemberg" }.progress)
    }

    @Test fun `every region of the real packs lands in a group, a shared code in two`() {
        for (name in listOf("de", "at", "ch", "fr")) {
            val pack = CountryPack.parse(File("../app/src/main/assets/countries/$name/pack.json").readText())
            val country = pack.toCountry("de")
            val groups = Atlas().byState(country)
            val shared = country.regions.sumOf { maxOf(it.states.size - 1, 0) }
            assertEquals(country.regions.size + shared, groups.sumOf { it.entries.size }, name)
        }
    }
}
