// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SourceVersionTest {
    @Test fun `every phrase is read`() {
        assertEquals(LocalDate.of(2026, 12, 14), SourceVersion.parse("retrieved 2026-12-14")?.day)
        assertEquals(SourceVersion(SourceVersion.Kind.CHECKED, "2026-12-17"), SourceVersion.parse("checked 2026-12-17"))
        assertEquals(SourceVersion(SourceVersion.Kind.STATUS, "2012"), SourceVersion.parse("status 2012"))
        assertNull(SourceVersion.parse("status 2012")?.day)
        assertEquals(SourceVersion(SourceVersion.Kind.REVISION, "272764271"), SourceVersion.parse("revision 272764271"))
        assertEquals(SourceVersion(SourceVersion.Kind.NOT_RECORDED), SourceVersion.parse("date not recorded"))
    }

    @Test fun `anything else is no version`() {
        for (text in listOf("", "Stand 2026-04-16", "retrieved", "retrieved yesterday", "checked 2026-02-30", "status 01-01-2026",
            "revision unknown", "date not recorded 2026")) {
            assertNull(SourceVersion.parse(text), text)
        }
    }
}
