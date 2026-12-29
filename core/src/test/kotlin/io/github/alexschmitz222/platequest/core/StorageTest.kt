// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StorageTest {
    @Test fun `recognises a full storage`() {
        assertTrue(IOException("write failed: ENOSPC (No space left on device)").isStorageFull)
        assertTrue(IOException("No space left on device").isStorageFull)
        assertTrue(IOException(Exception("fsync failed: EDQUOT (Quota exceeded)")).isStorageFull)
        assertFalse(IOException("open failed: EACCES (Permission denied)").isStorageFull)
        assertFalse(IOException().isStorageFull)
    }

    @Test fun `reads up to the limit and no further`() {
        val bytes = ByteArray(20_000) { it.toByte() }
        assertContentEquals(bytes, bytes.inputStream().readAtMost(20_000))
        assertContentEquals(ByteArray(0), ByteArray(0).inputStream().readAtMost(0))
        assertNull(bytes.inputStream().readAtMost(19_999))
    }
}
