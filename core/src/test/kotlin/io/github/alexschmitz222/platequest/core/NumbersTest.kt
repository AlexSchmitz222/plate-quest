// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class NumbersTest {
    @Test
    fun `counts are grouped the way of the language`() {
        assertEquals("999", Numbers.count(999, Locale.GERMAN))
        assertEquals("1.175", Numbers.count(1175, Locale.GERMAN))
        assertEquals("1,175", Numbers.count(1175, Locale.ENGLISH))
        assertEquals("19.290", Numbers.count(19290, Locale.GERMAN))
    }

    @Test
    fun `no text of the app writes a number without grouping`() {
        val plain = Regex("%(\\d+\\$)?d")
        for (folder in listOf("values", "values-de")) {
            val found = File("../app/src/main/res/$folder/strings.xml").readLines().filter { plain.containsMatchIn(it) }
            assertEquals(emptyList(), found, "$folder: write %,d instead of %d")
        }
    }
}
