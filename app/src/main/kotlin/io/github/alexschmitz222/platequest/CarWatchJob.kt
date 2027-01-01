// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Waits for Android Auto after a car was noticed, then shows the voice message; or waits for its end, then takes the message
 * away. It is a job because the connection takes longer than a broadcast receiver may run. It asks Android Auto's own state,
 * so a Bluetooth device that is no car only costs the waiting.
 */
class CarWatchJob : JobService() {
    private val scope = CoroutineScope(Dispatchers.IO)
    private var watch: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        watch = scope.launch {
            if (params.extras.getBoolean(ARRIVING)) arrive(params.extras.getBoolean(IS_CAR)) else leave()
            jobFinished(params, false)
        }
        return true
    }

    /** Stopped by Android or replaced by a newer one (the car left before Android Auto was there): nothing to make up for. */
    override fun onStopJob(params: JobParameters): Boolean { watch?.cancel(); return false }

    private suspend fun arrive(isCar: Boolean) {
        if (waitFor(projection = true)) {
            // Android Auto reports the connection before its screen is up; a message from before that does not pop up.
            delay(SETTLE_MILLIS)
            if (CarVoice.projectionActive(this)) CarVoice.carDetected(this)
        } else if (isCar) CarVoice.logConnection(this, CarEvent.NO_ANDROID_AUTO)
    }

    private suspend fun leave() { if (waitFor(projection = false)) CarVoice.carLeft(this) }

    private suspend fun waitFor(projection: Boolean): Boolean = withTimeoutOrNull(WAIT_MILLIS) {
        while (CarVoice.projectionActive(this@CarWatchJob) != projection) delay(POLL_MILLIS)
        true
    } ?: false

    companion object {
        private const val ID = 1
        private const val ARRIVING = "arriving"
        private const val IS_CAR = "car"
        private const val WAIT_MILLIS = 5 * 60_000L
        private const val POLL_MILLIS = 3_000L
        private const val SETTLE_MILLIS = 8_000L

        /** Starts waiting; what was waited for before is dropped. [isCar] says that it surely is a car, which makes a vain wait worth a log line. */
        fun start(context: Context, arriving: Boolean, isCar: Boolean = false) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            val extras = PersistableBundle().apply { putBoolean(ARRIVING, arriving); putBoolean(IS_CAR, isCar) }
            fun job() = JobInfo.Builder(ID, ComponentName(context, CarWatchJob::class.java)).setExtras(extras)
            // At once where Android allows it; it refuses that to an app that has used up its share, which then waits its turn.
            val atOnce = Build.VERSION.SDK_INT >= 31 && scheduler.schedule(job().setExpedited(true).build()) == JobScheduler.RESULT_SUCCESS
            if (!atOnce) scheduler.schedule(job().setMinimumLatency(0).setOverrideDeadline(0).build())
        }
    }
}
