// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.util.Locale
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DatesTest {
    private val now = 1_800_000_000_000L

    @Test
    fun ageSaysJustNowMinutesAndHoursThenGivesUp() {
        assertEquals(Dates.Age.JustNow, Dates.age(now - 59_000, now))
        assertEquals(Dates.Age.Minutes(1), Dates.age(now - 60_000, now))
        assertEquals(Dates.Age.Minutes(59), Dates.age(now - 3_599_000, now))
        assertEquals(Dates.Age.Hours(1), Dates.age(now - 3_600_000, now))
        assertEquals(Dates.Age.Hours(23), Dates.age(now - 86_399_000, now))
        assertNull(Dates.age(now - 86_400_000, now))
    }

    @Test
    fun aClockThatWentBackCountsAsJustNow() {
        assertEquals(Dates.Age.JustNow, Dates.age(now + 5_000, now))
    }

    @Test
    fun dateFollowsTheLanguage() {
        val zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            val millis = 1_797_379_200_000L // 2026-12-16 UTC
            assertEquals("16.12.2026", Dates.date(millis, Locale.GERMAN))
            assertEquals("Dec 16, 2026", Dates.date(millis, Locale.ENGLISH))
        } finally {
            TimeZone.setDefault(zone)
        }
    }
}
