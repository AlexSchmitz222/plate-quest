// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.core.net.toUri

// A device may have no browser or no file picker (or have it disabled); that must be a message, not a crash.

/** Opens [url] in the browser, or says that nothing on the device can. */
fun Context.openLink(url: String) = startOrSay(R.string.no_app_for_link) { startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }

/** Opens another app's screen or a page of the system's settings, or says that the device has none. */
fun Context.openScreen(intent: Intent) = startOrSay(R.string.no_app_for_action) { startActivity(intent) }

/** [ActivityResultLauncher.launch] for another app's screen (a file picker, the speech recogniser). */
fun <I> ActivityResultLauncher<I>.launchSafely(context: Context, input: I) = context.startOrSay(R.string.no_app_for_action) { launch(input) }

private fun Context.startOrSay(message: Int, start: () -> Unit) {
    try {
        start()
    } catch (e: ActivityNotFoundException) {
        CrashLog.note("start activity", e)
        Toast.makeText(inAppLanguage(), inAppLanguage().getString(message), Toast.LENGTH_LONG).show()
    }
}
