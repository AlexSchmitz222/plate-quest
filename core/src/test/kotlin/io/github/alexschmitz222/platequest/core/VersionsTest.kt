// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VersionsTest {
    @Test fun higherVersionsAreNewer() {
        assertTrue(Versions.isNewer("v0.5.3", "0.5.2"))
        assertTrue(Versions.isNewer("0.6.0", "0.5.9"))
        assertTrue(Versions.isNewer("1.0.0", "0.9.9"))
        assertTrue(Versions.isNewer("0.10.0", "0.9.0"))
    }

    @Test fun equalOrOlderIsNotNewer() {
        assertFalse(Versions.isNewer("v0.5.2", "0.5.2"))
        assertFalse(Versions.isNewer("0.5.1", "0.5.2"))
        assertFalse(Versions.isNewer("0.5", "0.5.0"))
    }

    @Test fun junkIsNeverNewer() {
        assertFalse(Versions.isNewer("latest", "0.5.2"))
        assertFalse(Versions.isNewer("", "0.5.2"))
    }
}
