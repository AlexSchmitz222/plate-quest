// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AchievementsTest {
    private val m = Region("M", "München", state = "Bayern")
    private val mb = Region("MB", "Miesbach", state = "Bayern")
    private val b = Region("B", "Berlin", state = "Berlin")
    private val bw = Region("Y", "Bundeswehr", special = true, state = "Bundesweit")
    private val de = Country("DE", "Germany", listOf(m, mb, b, bw))
    private val nl = Country("NL", "Netherlands", emptyList())
    private val day = 24L * 60 * 60 * 1000

    @Test fun `empty collection has nothing unlocked`() {
        val stats = Achievements.stats(Atlas(), listOf(de, nl), 0)
        assertEquals(0, stats.found)
        assertEquals(3 + 1, stats.total)
        assertTrue(Achievements.all(stats).none { it.unlocked })
    }

    @Test fun `counts finds, states, countries and bonus`() {
        val atlas = Atlas().mark(de, b, 1).mark(de, bw, 2).markCountry(nl, 3).mark(de, m, 4).mark(de, m, 5)
        val stats = Achievements.stats(atlas, listOf(de, nl), 10)
        assertEquals(3, stats.found) // B, M and NL
        assertEquals(1, stats.bonus)
        assertEquals(5, stats.sightings)
        assertEquals(2, stats.countries)
        assertEquals(1, stats.completedCountries) // NL
        assertEquals(1, stats.completedStates) // Berlin; Bayern lacks MB; "Bundesweit" is bonus only
        assertEquals("M", stats.mostSeen?.regionCode)
    }

    private val fi = Country("FI", "Finland", emptyList())
    private val ax = Country("AX", "Åland", emptyList(), partOf = "FI")

    @Test fun `an extra alone makes its parent a visited country and counts as bonus`() {
        val stats = Achievements.stats(Atlas().markCountry(ax, 1), listOf(de, fi, ax), 10)
        assertEquals(1, stats.countries)
        assertEquals(0, stats.found)
        assertEquals(3 + 1, stats.total) // DE and FI; Åland is not a country of its own
        assertEquals(1, stats.bonus)
        assertEquals(0, stats.completedCountries)
    }

    @Test fun `an extra next to its parent is still one country`() {
        val stats = Achievements.stats(Atlas().markCountry(fi, 1).markCountry(ax, 2), listOf(de, fi, ax), 10)
        assertEquals(1, stats.countries)
        assertEquals(1, stats.found)
        assertEquals(1, stats.bonus)
        assertEquals(1, stats.completedCountries) // Finland
    }

    @Test fun `the parent alone counts as before`() {
        val stats = Achievements.stats(Atlas().markCountry(fi, 1), listOf(de, fi, ax), 10)
        assertEquals(1, stats.countries)
        assertEquals(1, stats.found)
        assertEquals(0, stats.bonus)
    }

    @Test fun `last week only counts recent first finds`() {
        val atlas = Atlas().mark(de, m, 0).mark(de, mb, 9 * day).mark(de, b, 10 * day)
        assertEquals(2, Achievements.stats(atlas, listOf(de), 10 * day).lastWeek)
    }

    @Test fun `goals unlock at their target`() {
        val atlas = Atlas().mark(de, m, 1).mark(de, mb, 2)
        val goals = Achievements.all(Achievements.stats(atlas, listOf(de), 3))
        assertTrue(goals.single { it.kind == AchievementKind.FOUND && it.target == 1 }.unlocked)
        val ten = goals.single { it.kind == AchievementKind.FOUND && it.target == 10 }
        assertFalse(ten.unlocked)
        assertEquals(0.2f, ten.fraction)
    }

    @Test fun `firsts abroad, saved place and seen again`() {
        val none = Achievements.all(Achievements.stats(Atlas().mark(de, m, 1), listOf(de, nl), 2, "DE"))
        assertFalse(none.single { it.kind == AchievementKind.FIRST_ABROAD }.unlocked)
        assertFalse(none.single { it.kind == AchievementKind.FIRST_PLACE }.unlocked)
        assertFalse(none.single { it.kind == AchievementKind.SEEN_AGAIN }.unlocked)

        val atlas = Atlas().mark(de, m, 1).mark(de, m, 2).markCountry(nl, 3).setLocation("DE", "M", 48.1, 11.5)
        val goals = Achievements.all(Achievements.stats(atlas, listOf(de, nl), 4, "DE"))
        assertTrue(goals.single { it.kind == AchievementKind.FIRST_ABROAD }.unlocked)
        assertTrue(goals.single { it.kind == AchievementKind.FIRST_PLACE }.unlocked)
        assertTrue(goals.single { it.kind == AchievementKind.SEEN_AGAIN }.unlocked)
        // Without a home country nothing counts as abroad.
        assertFalse(Achievements.all(Achievements.stats(atlas, listOf(de, nl), 4)).single { it.kind == AchievementKind.FIRST_ABROAD }.unlocked)
    }

    @Test fun `five plates entered unlocks the small goals`() {
        val atlas = Atlas().mark(de, m, 1).mark(de, m, 2).mark(de, mb, 3).mark(de, b, 4).mark(de, b, 5)
        val goals = Achievements.all(Achievements.stats(atlas, listOf(de), 6))
        assertTrue(goals.single { it.kind == AchievementKind.SIGHTINGS && it.target == 5 }.unlocked)
        assertFalse(goals.single { it.kind == AchievementKind.FOUND && it.target == 5 }.unlocked) // only 3 origins
    }

    @Test fun `finds of a hidden country count nowhere`() {
        val atlas = Atlas().markCountry(nl, 100 * day).markCountry(nl, 101 * day).setLocation("NL", null, 52.0, 5.0)
        val stats = Achievements.stats(atlas, listOf(de), 101 * day, "DE")
        assertEquals(Achievements.stats(Atlas(), listOf(de), 101 * day, "DE"), stats)
    }

    @Test fun `Aland is not abroad for Finland`() {
        val atlas = Atlas().markCountry(ax, 1).markCountry(nl, 2)
        assertEquals(1, Achievements.stats(atlas, listOf(fi, ax, nl), 3, "FI").abroad)
        assertEquals(2, Achievements.stats(atlas, listOf(de, fi, ax, nl), 3, "DE").abroad)
    }
}
