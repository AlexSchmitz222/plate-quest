// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AtlasFileTest {
    private val directory = Files.createTempDirectory("atlas").toFile()
    private val stored = File(directory, "atlas.json")
    private val file = AtlasFile(directory)
    private val m = Region("M", "München")
    private val b = Region("B", "Berlin")
    private val de = Country("DE", "Germany", listOf(m, b))
    private val recoveries = mutableListOf<AtlasFile.Recovery>()

    @AfterTest fun cleanUp() { directory.deleteRecursively() }

    private fun load(): Atlas = checkNotNull(file.load { recoveries += it })

    /** Runs [test] in a folder that takes no new files, as with a full storage; the files in it can still be read. */
    private fun unwritable(test: () -> Unit) {
        assertTrue(directory.setWritable(false))
        try {
            assertFalse(directory.canWrite(), "root may write everywhere")
            test()
        } finally {
            directory.setWritable(true)
        }
    }

    @Test fun `nothing stored is an empty collection`() {
        assertEquals(emptyList(), load().all)
        assertEquals(emptyList(), recoveries)
    }

    @Test fun `reads what earlier versions stored`() {
        stored.writeText(AtlasExport.export(Atlas().mark(de, m, 5)))
        assertTrue(load().isFound("DE", "M"))
        assertEquals(emptyList(), recoveries)
    }

    @Test fun `what is saved is read again and nothing else is left behind`() {
        file.update { it.mark(de, m, 5) }
        file.update { it.mark(de, b, 6) }
        assertEquals(listOf("M", "B"), load().all.map { it.regionCode })
        assertEquals(setOf("atlas.json", "atlas.backup.json"), directory.list().orEmpty().toSet())
    }

    @Test fun `a damaged file falls back to the state before and is kept`() {
        file.update { it.mark(de, m, 5) }
        file.update { it.mark(de, b, 6) }
        for (broken in listOf("", "{\"format\":\"plate-quest-atl", "\u0000\u0000\u0000")) {
            recoveries.clear()
            stored.writeText(broken)
            assertEquals(listOf("M"), load().all.map { it.regionCode })
            assertEquals(broken, File(directory, "atlas.damaged.json").readText())
            // Told once; from then on the file is whole again.
            assertEquals(listOf("M"), load().all.map { it.regionCode })
            assertEquals(listOf(AtlasFile.Recovery.BACKUP), recoveries)
        }
    }

    @Test fun `a damaged file without a state before starts empty`() {
        stored.writeText("broken")
        assertEquals(emptyList(), load().all)
        assertEquals(listOf(AtlasFile.Recovery.EMPTY), recoveries)
        assertTrue(File(directory, "atlas.damaged.json").exists())
        file.update { it.mark(de, m, 5) }
        assertTrue(load().isFound("DE", "M"))
    }

    @Test fun `delete leaves nothing`() {
        file.update { it.mark(de, m, 5) }; file.update { it }; stored.writeText("broken"); load()
        file.delete()
        assertFalse(directory.list().orEmpty().isNotEmpty())
    }

    @Test fun `a folder that cannot be written keeps the old finds`() {
        file.update { it.mark(de, m, 5) }
        file.update { it.mark(de, b, 6) }
        val before = directory.listFiles().orEmpty().associate { it.name to it.readText() }
        unwritable {
            assertFailsWith<IOException> { file.update { it.unmark("DE", "M") } }
            assertEquals(listOf("M", "B"), load().all.map { it.regionCode })
        }
        assertEquals(before, directory.listFiles().orEmpty().associate { it.name to it.readText() })
        assertEquals(emptyList(), recoveries)
    }

    @Test fun `a damaged file that cannot be repaired now is repaired later`() {
        file.update { it.mark(de, m, 5) }
        file.update { it.mark(de, b, 6) }
        stored.writeText("broken")
        val problems = mutableListOf<IOException>()
        unwritable {
            assertNull(file.load({ problems += it }) { recoveries += it })
            assertFailsWith<IOException> { file.update { it.mark(de, b, 7) } }
        }
        assertEquals(1, problems.size)
        assertEquals(emptyList(), recoveries)
        assertEquals("broken", stored.readText())
        assertEquals(listOf("M"), load().all.map { it.regionCode })
        assertEquals(listOf(AtlasFile.Recovery.BACKUP), recoveries)
    }

    @Test fun `a file that cannot be read is never replaced`() {
        file.update { it.mark(de, m, 5) }
        assertTrue(stored.setReadable(false))
        try {
            assertFalse(stored.canRead(), "root may read everything")
            assertNull(file.load())
            assertFailsWith<IOException> { file.update { it.mark(de, b, 6) } }
        } finally {
            stored.setReadable(true)
        }
        assertEquals(listOf("M"), load().all.map { it.regionCode })
    }
}
