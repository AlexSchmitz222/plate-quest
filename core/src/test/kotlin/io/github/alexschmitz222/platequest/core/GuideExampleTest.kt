// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** What the guide shows must happen in the app too, for every country somebody may have selected. */
class GuideExampleTest {
    private val stored = "${GuideExample.COUNTRY} ${GuideExample.CODE}"

    private fun inEveryCountry(text: String, spoken: Boolean) = ShippedReading.packs.forEach { selected ->
        assertEquals(stored, ShippedReading.read(text, selected.code, spoken), "\"$text\" with ${selected.code} selected, spoken: $spoken")
    }

    @Test
    fun `the typed code is collected at once`() = inEveryCountry(GuideExample.CODE, spoken = false)

    @Test
    fun `the spoken place is collected at once`() = inEveryCountry(GuideExample.PLACE, spoken = true)
}
