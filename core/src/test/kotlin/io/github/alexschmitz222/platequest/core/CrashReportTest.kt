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
        java.lang.RuntimeException
            at android.app.ActivityThread.run(ActivityThread.java:1)
        Caused by: java.lang.IllegalStateException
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

    @Test fun `messages stay out, they can quote finds`() {
        val cause = IllegalArgumentException("M is not part of DE\nM\nsecond line: 2026-12-26-DE-M")
        val error = IllegalStateException("Key \"2026-12-26-DE-M\" was already used", cause).apply { addSuppressed(RuntimeException("note A8")) }
        val clean = CrashReport.withoutMessages(error.stackTraceToString())
        for (secret in listOf("2026-12-26", "not part", "second line", "A8")) assertTrue(secret !in clean, clean)
        assertTrue(clean.lines().none { it == "M" })
        assertEquals("java.lang.IllegalStateException", clean.lines().first())
        assertTrue("Caused by: java.lang.IllegalArgumentException" in clean.lines())
        assertTrue("\tSuppressed: java.lang.RuntimeException" in clean.lines())
        assertTrue(clean.lines().count { it.startsWith("\tat ") } > 5, clean)
    }

    @Test fun `a line of a message that looks like a frame or a cause stays out`() {
        val message = listOf("note", "  at Grandma's house, Miesbach", "\tat Miesbach", "\tat home (Miesbach)", "Caused by: Miesbach", "Caused by: Miesbach: rain", "... Miesbach")
        val clean = CrashReport.withoutMessages(IllegalStateException(message.joinToString("\n")).stackTraceToString())
        assertTrue("Miesbach" !in clean && "note" !in clean, clean)
    }

    @Test fun `neither the title nor the text of an issue quotes a message`() {
        val messages = listOf("M is not part of DE Miesbach", "note\nCaused by: Miesbach", "note\nCaused by: Miesbach: rain", "Miesbach\n\tat Miesbach", "a\n\nMiesbach")
        for (message in messages) for (error in listOf(IllegalStateException(message), RuntimeException("Miesbach", IllegalStateException(message)))) {
            val full = report(trace = CrashReport.trim(error.stackTraceToString()))
            for (max in listOf(CrashReport.MAX_URL, 800)) {
                val url = URLDecoder.decode(full.issueUrl("https://example.org/new", max), "UTF-8")
                assertTrue("Miesbach" !in url, url)
                assertTrue("title=Crash: IllegalStateException" in url, url)
            }
            assertTrue("Miesbach" !in full.forSending().text())
        }
    }

    @Test fun `every kind of real frame is kept`() {
        val frames = listOf(
            "at android.app.ActivityThread.-\$\$Nest\$mthrowRemoteServiceException(Unknown Source:0)", "at java.lang.reflect.Method.invoke(Native Method)",
            "at java.base/java.lang.Thread.run(Thread.java:1583)", "at app//a.b.CKt.d(C.kt:7)", "at a.b.C\$\$ExternalSyntheticLambda0.run(D8\$\$SyntheticClass)",
            "at a.b.C.<init>(C.kt:3)", "at a.b.C.<clinit>(C.kt)", "at a.b.AppActivity.onCreate\$lambda\$0(r8-map-id-ab12:42)", "at a.b.C.d(Unknown Source)", "at a.b.C.d-IoAF18A(SourceFile:9)", "... 12 more",
        ).map { "\t$it" }
        assertEquals(frames, CrashReport.withoutMessages((listOf("a.B: text") + frames).joinToString("\n")).lines().drop(1))
    }

    @Test fun `messages are kept on the device and left out of what is sent`() {
        val full = report(trace = "java.lang.IllegalArgumentException: M is not part of DE\n\tat a.b.c(D.java:1)")
        assertEquals(full, CrashReport.parse(full.text()))
        assertEquals("java.lang.IllegalArgumentException\n\tat a.b.c(D.java:1)", full.forSending().trace)
        for (max in listOf(CrashReport.MAX_URL, 10)) assertTrue("not part" !in URLDecoder.decode(full.issueUrl("https://example.org/new", max), "UTF-8"))
        val frozen = full.copy(kind = CrashReport.Kind.NOT_RESPONDING, trace = "NOT_RESPONDING: Input dispatching timed out\n\"main\" prio=5")
        assertEquals(frozen, frozen.forSending())
    }

    @Test fun `what ended before the first start with the crash log is no news`() {
        val exits = listOf(30L, 20L, 10L)
        assertEquals(emptyList(), newExits(exits, null) { it })
        assertEquals(listOf(20L, 30L), newExits(exits, 10) { it })
        assertEquals(exits.reversed(), newExits(exits, 0) { it })
        assertEquals(emptyList(), newExits(exits, 30) { it })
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
        assertTrue("Caused by: java.lang.IllegalStateException\n" in body(url))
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
