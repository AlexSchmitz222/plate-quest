// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GamificationTest {
    @Test fun `rank follows the thresholds`() {
        assertEquals(0, Ranks.of(0))
        assertEquals(0, Ranks.of(9))
        assertEquals(1, Ranks.of(10))
        assertEquals(6, Ranks.of(5000))
    }

    @Test fun `missing counts to the next rank and ends at the top`() {
        assertEquals(10, Ranks.missing(0))
        assertEquals(1, Ranks.missing(49))
        assertNull(Ranks.missing(1000))
    }

    @Test fun `quips ignore spaces dashes and case`() {
        assertEquals(Quips.keyFor("abc"), Quips.keyFor(" A-B C "))
        assertEquals(Quips.keyFor("AB 1234"), Quips.keyFor("ab-1234"))
        assertNull(Quips.keyFor("M"))
        kotlin.test.assertTrue(Quips.isOdd(Quips.keyFor("abc")!!))
        kotlin.test.assertFalse(Quips.isOdd(Quips.keyFor("M", "DE")!!))
        assertNull(Quips.keyFor(""))
    }

    @Test fun `badge ids round trip`() {
        Badge.entries.forEach { assertEquals(it, Badge.of(it.id)) }
        assertNull(Badge.of("nope"))
    }

    @Test fun `tier tells the level of a target`() {
        assertEquals(0 to 8, Achievements.tier(AchievementKind.FOUND, 1))
        assertEquals(7 to 8, Achievements.tier(AchievementKind.FOUND, 1000))
        assertEquals(0 to 1, Achievements.tier(AchievementKind.FIRST_PLACE, 1))
    }

    @Test fun `local quips need their country`() {
        assertNull(Quips.keyFor("M"))
        assertNull(Quips.keyFor("HH", "AT"))
        assert(Quips.keyFor("hh", "DE") != null)
    }

    @Test fun `streaks count days in a row and never break the record`() {
        val days = setOf(10L, 11, 12, 20, 21)
        assertEquals(3, Streaks.longest(days))
        assertEquals(2, Streaks.current(days, 22))
        assertEquals(0, Streaks.current(days, 25))
        assertEquals(2, Streaks.current(days, 21))
    }

    @Test fun `trip summary counts what is new since the start`() {
        val atlas = Atlas.of(listOf(
            Sighting("DE", "A", 100), Sighting("DE", "B", 5000), Sighting("AT", "W", 6000), Sighting("DE", "C", 10, lastSeenMillis = 5500),
        ))
        val s = Trips.summary(atlas, listOf(Country("DE", "Germany", listOf(Region("A", "Augsburg"))), Country("AT", "Austria", listOf(Region("W", "Wien")))), 1000)
        assertEquals(TripSummary(newOrigins = 2, newCountries = 1, seenAgain = 1), s)
    }

    private val m = Region("M", "München")
    private val de = Country("DE", "Germany", listOf(m))
    private val fi = Country("FI", "Finland", emptyList())
    private val ax = Country("AX", "Åland", emptyList(), partOf = "FI")

    @Test fun `a trip leaves out hidden countries and counts Aland as Finland`() {
        val atlas = Atlas.of(listOf(Sighting("DE", "M", 100), Sighting("FI", null, 200), Sighting("AX", null, 5000), Sighting("NL", null, 6000)))
        assertEquals(TripSummary(newOrigins = 1, newCountries = 0, seenAgain = 0), Trips.summary(atlas, listOf(de, fi, ax), 1000))
    }

    @Test fun `an unknown date is no day of a streak`() {
        val day = 24L * 60 * 60 * 1000
        val days = Streaks.days(listOf(Sighting("DE", "M", 0), Sighting("DE", "B", 0, lastSeenMillis = 100 * day)), java.time.ZoneOffset.UTC)
        assertEquals(setOf(100L), days)
    }
}
