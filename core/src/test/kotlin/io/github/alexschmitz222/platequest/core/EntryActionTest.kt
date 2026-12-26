// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntryActionTest {
    @Test fun `a new start does its action, one from the recent apps does not`() {
        assertTrue(EntryAction.isPending(saved = null, fromRecents = false))
        assertFalse(EntryAction.isPending(saved = null, fromRecents = true))
    }
    @Test fun `a recreated activity keeps what it knew`() {
        for (recents in listOf(true, false)) {
            assertFalse(EntryAction.isPending(saved = false, fromRecents = recents))
            assertTrue(EntryAction.isPending(saved = true, fromRecents = recents))
        }
    }
}
