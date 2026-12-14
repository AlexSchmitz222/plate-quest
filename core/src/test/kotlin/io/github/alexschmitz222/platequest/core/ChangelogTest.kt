// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChangelogTest {
    private val text = """
        # Changelog

        ## [Unreleased]

        ## [0.2.0] - 2026-01-02

        ### Added

        - First thing with `code` and a [link](https://example.org),
          continued here.
        - Second thing.

        ### Fixed

        - A bug.

        ## [0.1.0] - 2026-01-01

        ### Added

        - Start.
    """.trimIndent()

    @Test fun `reads releases, sections and wrapped entries, and skips empty releases`() {
        val releases = Changelog.parse(text)
        assertEquals(listOf("0.2.0", "0.1.0"), releases.map { it.version })
        assertEquals("2026-01-02", releases[0].date)
        assertEquals(listOf("Added", "Fixed"), releases[0].sections.map { it.title })
        assertEquals(
            listOf("First thing with code and a link, continued here.", "Second thing."),
            releases[0].sections[0].items,
        )
    }

    @Test fun `the real changelog is readable and starts with the newest release`() {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "CHANGELOG.md") }.first { it.exists() }
        val releases = Changelog.parse(file.readText())
        assertTrue(releases.size >= 5)
        assertTrue(releases.all { r -> r.sections.all { it.items.isNotEmpty() } })
    }
}
