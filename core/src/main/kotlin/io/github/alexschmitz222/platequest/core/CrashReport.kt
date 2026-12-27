// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import java.net.URLEncoder

/**
 * What is known about one crash. [text] is stored and shown on the device; what leaves it is [forSending], without the
 * messages of the exceptions, so that it holds no finds, notes or places. The keys of the text are stable English.
 */
data class CrashReport(
    val millis: Long,
    val kind: Kind,
    val app: String,
    val device: String,
    /** The last things the app did before the crash, oldest first. */
    val trail: List<String>,
    val trace: String,
) {
    enum class Kind { CRASH, NATIVE_CRASH, NOT_RESPONDING }

    /** "IllegalStateException (Onboarding.kt:42)": the exception and the first line of our own code in the trace. */
    fun summary(): String {
        val first = trace.lineSequence().firstOrNull().orEmpty()
        // The cause closest to the root names the fault; wrappers around it say less.
        val cause = trace.lineSequence().lastOrNull { it.startsWith(CAUSED_BY) }?.removePrefix(CAUSED_BY) ?: first
        val name = cause.substringBefore(':').trim().substringAfterLast('.').substringAfterLast('$').ifEmpty { kind.name }
        val place = OWN_FRAME.find(trace)?.groupValues?.get(1)
        return if (place == null) name else "$name ($place)"
    }

    fun text(): String = buildString {
        appendLine("kind: ${kind.name}")
        appendLine("time: $millis")
        appendLine("app: $app")
        appendLine("device: $device")
        appendLine(TRAIL)
        trail.forEach { appendLine(it) }
        appendLine(TRACE)
        append(trace)
    }

    /** The report as it may leave the device. */
    fun forSending(): CrashReport = if (kind == Kind.CRASH) copy(trace = withoutMessages(trace)) else this

    /**
     * The "new issue" page with the report filled in, as [forSending] gives it. GitHub rejects long addresses, so the trace is shortened until
     * the address fits into [maxLength]; the causes are kept longest, they name the fault.
     */
    fun issueUrl(base: String, maxLength: Int = MAX_URL): String = forSending().filledIssue(base, maxLength)

    /** Only for a report [forSending]: the title is made from the trace too. */
    private fun filledIssue(base: String, maxLength: Int): String {
        fun url(body: String) = "$base?title=${encode("Crash: " + summary())}&body=${encode(body)}"
        fun body(trace: String) = "**What did you do when it happened?**\n\n\n---\n```\n${copy(trace = trace).text()}\n```\n"
        val full = url(body(trace))
        if (full.length <= maxLength) return full
        var lines = shortened(trace)
        while (true) {
            val candidate = url(body((lines + SHORTENED).joinToString("\n")))
            if (candidate.length <= maxLength || lines.size <= 1) return candidate
            lines = lines.dropLast(1)
        }
    }

    /** The exception lines first (with a few frames each), so that cutting from the end loses the least. */
    private fun shortened(trace: String): List<String> {
        val blocks = mutableListOf(mutableListOf<String>())
        trace.lines().forEach { line ->
            if (line.startsWith(CAUSED_BY)) blocks.add(mutableListOf())
            blocks.last().add(line)
        }
        return blocks.reversed().flatMap { it.take(FRAMES_PER_CAUSE) }
    }

    companion object {
        const val MAX_URL = 7000
        private const val TRAIL = "--- trail"
        private const val TRACE = "--- trace"
        private const val CAUSED_BY = "Caused by: "
        private const val SHORTENED = "(shortened; the app has the full report)"
        private const val FRAMES_PER_CAUSE = 12
        private const val MAX_MESSAGE = 300
        private const val MAX_TRACE_LINES = 200
        private val OWN_FRAME = Regex("""at io\.github\.alexschmitz222\.platequest\.[^\n(]*\(([\w.]+:\d+)\)""")

        private fun encode(text: String) = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

        // Strict on purpose: a message may have several lines, and one that only looks like a frame must not pass.
        private val EXCEPTION = Regex("""^[\w.$]+(?=:|$)""")
        private val CAUSE = Regex("""^(\s*(?:Caused by|Suppressed): [\w$]+(?:\.[\w$]+)+)(?=:|$)""")
        private val FRAME = Regex("""^\s+(?:at (?:[\w.@-]*/)*[\w$-]+(?:\.[\w$<>-]+)+\((?:Native Method|Unknown Source(?::\d+)?|[\w$.-]+:\d+|[\w$-]+\.(?:java|kt)|D8[$][$]SyntheticClass)\)|\.\.\. \d+ more)$""")

        /**
         * A Java stack trace with the names of the exceptions and the frames only. Their messages can quote what the user
         * collected ("M is not part of DE"), and that must not leave the device.
         */
        fun withoutMessages(trace: String): String = trace.lines().mapIndexedNotNull { i, line ->
            // Any other line after the first one is the rest of a message.
            if (FRAME.matches(line)) line else (if (i == 0) EXCEPTION else CAUSE).find(line)?.value
        }.joinToString("\n")

        /** A stack trace of a size that can be stored and read: messages can quote whole files. */
        fun trim(trace: String): String = trace.trimEnd().lines().take(MAX_TRACE_LINES)
            .joinToString("\n") { if (it.length > MAX_MESSAGE) it.take(MAX_MESSAGE) + "…" else it }

        /** Reads [text] back; null if it is not a report. */
        fun parse(text: String): CrashReport? {
            val lines = text.lines()
            val trailAt = lines.indexOf(TRAIL)
            val traceAt = lines.indexOf(TRACE)
            if (trailAt < 0 || traceAt < trailAt) return null
            val head = lines.take(trailAt).associate { it.substringBefore(": ") to it.substringAfter(": ", "") }
            return CrashReport(
                millis = head["time"]?.toLongOrNull() ?: return null,
                kind = Kind.entries.firstOrNull { it.name == head["kind"] } ?: return null,
                app = head["app"].orEmpty(),
                device = head["device"].orEmpty(),
                trail = lines.subList(trailAt + 1, traceAt),
                trace = lines.drop(traceAt + 1).joinToString("\n"),
            )
        }
    }
}

/**
 * The entries of [exits] that are newer than [last], oldest first. Without a [last] (the first start with the crash log)
 * there are none: what Android still remembers from before is no news.
 */
fun <T> newExits(exits: List<T>, last: Long?, time: (T) -> Long): List<T> =
    if (last == null) emptyList() else exits.filter { time(it) > last }.sortedBy(time)

/** The last [capacity] things the app did; written into a crash report. Safe to call from every thread. */
class Trail(private val capacity: Int = 30) {
    private val events = ArrayDeque<String>()

    @Synchronized fun add(event: String) {
        if (events.size >= capacity) events.removeFirst()
        events.addLast(event.replace('\n', ' '))
    }

    @Synchronized fun snapshot(): List<String> = events.toList()
}

/** The newest [keep] reports as files in [directory], and which of them the user has already been shown. */
class CrashFiles(private val directory: File, private val keep: Int = 5) {
    private val seen = File(directory, "seen")

    fun save(report: CrashReport) {
        directory.mkdirs()
        File(directory, "crash-${report.millis}.txt").writeText(report.text())
        files().drop(keep).forEach { it.delete() }
    }

    /** Newest first; a file that cannot be read is skipped. */
    fun all(): List<CrashReport> = files().mapNotNull { file -> runCatching { CrashReport.parse(file.readText()) }.getOrNull() }

    /** The newest report if the user has not been shown it yet. */
    fun unseen(): CrashReport? {
        val newest = all().firstOrNull() ?: return null
        val last = runCatching { seen.readText().trim().toLong() }.getOrDefault(0)
        return newest.takeIf { it.millis > last }
    }

    fun markSeen() {
        val newest = all().firstOrNull() ?: return
        seen.writeText(newest.millis.toString())
    }

    fun clear() {
        files().forEach { it.delete() }
        seen.delete()
    }

    private fun files(): List<File> = directory.listFiles { f -> f.name.startsWith("crash-") && f.name.endsWith(".txt") }
        .orEmpty().sortedByDescending { it.name.removePrefix("crash-").removeSuffix(".txt").toLongOrNull() ?: 0 }
}
