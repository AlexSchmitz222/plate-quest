// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import java.net.URLDecoder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CrashReportTest {
    private val trace = """
        java.lang.RuntimeException: Unable to start
            at android.app.ActivityThread.run(ActivityThread.java:1)
        Caused by: java.lang.IllegalStateException: no country
            at io.github.alexschmitz222.platequest.OnboardingKt.Onboarding(Onboarding.kt:42)
    """.trimIndent()

    private fun report(millis: Long = 1000, trace: String = this.trace) =
        CrashReport(millis, CrashReport.Kind.CRASH, "0.14.0", "Android 14, Maker Model", listOf("start", "onboarding PLAY"), trace)

    private fun body(url: String) = URLDecoder.decode(url.substringAfter("&body="), "UTF-8")

    @Test fun `the summary names the root cause and our own line`() =
        assertEquals("IllegalStateException (Onboarding.kt:42)", report().summary())

    @Test fun `a report is read back as written`() = assertEquals(report(), CrashReport.parse(report().text()))

    @Test fun `a report without trail or trace is read back`() {
        val empty = report().copy(trail = emptyList(), trace = "")
        assertEquals(empty, CrashReport.parse(empty.text()))
    }

    @Test fun `other text is no report`() {
        assertNull(CrashReport.parse(""))
        assertNull(CrashReport.parse("hello\nworld"))
    }

    @Test fun `long messages and traces are cut`() {
        val cut = CrashReport.trim("x".repeat(5000) + "\n" + "y\n".repeat(1000))
        assertEquals(200, cut.lines().size)
        assertEquals(301, cut.lines().first().length)
    }

    @Test fun `a short report goes into the address whole`() =
        assertTrue(trace in body(report().issueUrl("https://example.org/new")))

    @Test fun `a long trace is shortened but keeps the cause`() {
        val long = "java.lang.RuntimeException: outer\n" + "\tat a.b.c(D.java:1)\n".repeat(150) +
            "Caused by: java.lang.IllegalStateException: inner\n\tat e.f(G.java:2)"
        val url = report(trace = long).issueUrl("https://example.org/new", maxLength = 1500)
        assertTrue(url.length <= 1500, "length ${url.length}")
        assertTrue("IllegalStateException: inner" in body(url))
        assertTrue("shortened" in body(url))
    }

    @Test fun `the trail keeps the newest events`() {
        val trail = Trail(capacity = 2)
        listOf("a", "b", "c\nd").forEach(trail::add)
        assertEquals(listOf("b", "c d"), trail.snapshot())
    }

    @Test fun `the newest reports are kept and shown once`() {
        val directory = Files.createTempDirectory("crashes").toFile()
        val files = CrashFiles(File(directory, "crashes"), keep = 2)
        assertNull(files.unseen())
        files.markSeen()
        listOf(900L, 1000L, 10_000L).forEach { files.save(report(it)) }
        assertEquals(listOf(10_000L, 1000L), files.all().map { it.millis })
        assertEquals(10_000, files.unseen()?.millis)
        files.markSeen()
        assertNull(files.unseen())
        files.save(report(20_000))
        assertEquals(20_000, files.unseen()?.millis)
        files.clear()
        assertEquals(emptyList(), files.all())
        directory.deleteRecursively()
    }
}
