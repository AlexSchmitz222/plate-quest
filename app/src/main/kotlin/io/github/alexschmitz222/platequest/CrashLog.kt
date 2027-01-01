// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import io.github.alexschmitz222.platequest.core.CrashFiles
import io.github.alexschmitz222.platequest.core.CrashReport
import io.github.alexschmitz222.platequest.core.Trail
import io.github.alexschmitz222.platequest.core.newExits
import org.maplibre.compose.logging.MapLogging
import java.io.File

/** Installs the crash log before anything else runs, so that the car, the widget and an assistant are covered too. */
class PlateQuestApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        // MapLibre logs every tile it cannot load with its place, which would tell where the map was looked at.
        MapLogging.logger = null
        CarVoice.watchConnection(this)
    }
}

/**
 * Keeps a report of every crash on the device; nothing is sent from here. The next start shows it (CrashScreen.kt)
 * and offers to open a GitHub issue in the browser.
 */
object CrashLog {
    private const val TAG = "CrashLog"
    private const val LAST_EXIT = "last_exit"
    private const val LAST_VERSION = "last_version"
    private val trail = Trail()
    private lateinit var app: Context

    val files by lazy { CrashFiles(File(app.filesDir, "crashes")) }

    fun install(context: Application) {
        app = context
        // A fault in the log itself must never keep the app from starting.
        runCatching { collectExits() }.onFailure { Log.w(TAG, "could not read earlier exits", it) }
        val system = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { files.save(report(System.currentTimeMillis(), CrashReport.Kind.CRASH, trail.snapshot(), error.stackTraceToString())) }
                .onFailure { Log.e(TAG, "could not store the crash", it) }
            // The system still has to end the process and show its own message.
            system?.uncaughtException(thread, error)
        }
    }

    /** Notes what the app is doing, for the next report. [event] is fixed English, never something the user typed. */
    fun mark(event: String) {
        trail.add(event)
        // A native crash or a freeze leaves no chance to write; the system keeps these few bytes for the next start.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) runCatching {
            val summary = trail.snapshot().takeLast(3).joinToString("\n").toByteArray()
            app.getSystemService(ActivityManager::class.java).setProcessStateSummary(summary.copyOfRange(0, minOf(summary.size, 128)))
        }
    }

    /** An error the app survives: only its kind goes into the trail, its message could quote the user's data. */
    fun note(what: String, error: Throwable) {
        Log.w(TAG, what, error)
        mark("$what: ${error.javaClass.simpleName}")
    }

    private fun report(millis: Long, kind: CrashReport.Kind, trail: List<String>, trace: String, version: String = BuildConfig.VERSION_NAME) = CrashReport(
        millis, kind, version,
        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}",
        trail, CrashReport.trim(trace),
    )

    /** Crashes in native code (the map) and freezes never reach the handler above; Android 11 and up remembers them. */
    private fun collectExits() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val preferences = app.getSharedPreferences("crashlog", Context.MODE_PRIVATE)
        val last = if (preferences.contains(LAST_EXIT)) preferences.getLong(LAST_EXIT, 0) else null
        // What ended was the version that started last, not the one an update has just brought.
        val version = preferences.getString(LAST_VERSION, null) ?: "before ${BuildConfig.VERSION_NAME}"
        val exits = app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 10)
        newExits(exits, last) { it.timestamp }.forEach { exit ->
            val kind = when (exit.reason) {
                ApplicationExitInfo.REASON_CRASH_NATIVE -> CrashReport.Kind.NATIVE_CRASH
                ApplicationExitInfo.REASON_ANR -> CrashReport.Kind.NOT_RESPONDING
                else -> return@forEach
            }
            // Only the trace of a freeze is text; that of a native crash is a binary tombstone.
            val details = if (kind == CrashReport.Kind.NOT_RESPONDING) exit.traceInputStream?.bufferedReader()?.use { reader ->
                reader.lineSequence().dropWhile { !it.startsWith("\"main\"") }.takeWhile { it.isNotBlank() }.joinToString("\n")
            } else null
            val before = exit.processStateSummary?.decodeToString()?.lines().orEmpty()
            files.save(report(exit.timestamp, kind, before, listOfNotNull("${kind.name}: ${exit.description.orEmpty()}", details).joinToString("\n"), version))
        }
        // Written at once: the app may crash right after this.
        preferences.edit(commit = true) {
            putLong(LAST_EXIT, exits.maxOfOrNull { it.timestamp } ?: last ?: 0)
            putString(LAST_VERSION, BuildConfig.VERSION_NAME)
        }
    }
}
