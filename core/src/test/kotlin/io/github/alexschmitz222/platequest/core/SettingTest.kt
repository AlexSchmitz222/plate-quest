// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingTest {
    @Test
    fun `an update shows the settings that came since the version before it`() {
        assertEquals(listOf(Setting.COUNTRIES), Setting.newSince("0.11.1"))
        assertEquals(listOf(Setting.COUNTRIES, Setting.GAMIFICATION, Setting.FEMININE), Setting.newSince("0.9.1"))
    }

    @Test
    fun `an update without new settings shows none`() {
        assertEquals(emptyList(), Setting.newSince("0.12.0"))
        assertEquals(emptyList(), Setting.newSince("99.0.0"))
    }

    @Test
    fun `a version that cannot be read shows every setting that ever was new`() {
        assertEquals(Setting.entries.filter { it.since != null }, Setting.newSince("?"))
    }

    /** Stored on the phones: a key may be added, never changed or dropped. */
    @Test
    fun `the keys stay as they are stored`() {
        val stored = setOf(
            "language", "default_country", "theme", "dynamic", "remember_location", "car_voice", "country_names", "online_maps",
            "celebration_sound", "confetti", "haptics", "gamification", "feminine", "update_check", "rank_icon", "chill_mode",
            "vehicle_sound", "trip_mode", "disabled_countries",
        )
        val keys = Setting.entries.map { it.key }
        assertTrue(keys.containsAll(stored), "missing: ${stored - keys.toSet()}")
        assertEquals(keys.distinct(), keys)
    }
}
