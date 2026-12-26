// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The optional update notice: one request to GitHub's public release API at every start (on by default, can be turned
 * off; never before the introduction was seen) and when the user asks for it with the button. It sends nothing but the request itself (GitHub sees the IP address); nothing is downloaded
 * or installed, the banner only links to the release page.
 */
object UpdateCheck {
    const val REPO = "https://github.com/AlexSchmitz222/plate-quest"
    /** The new-issue page; the app only opens it in the browser, nothing is sent from here. */
    const val NEW_ISSUE = "https://github.com/AlexSchmitz222/plate-quest/issues/new/choose"
    /** The empty new-issue form, which a crash report fills in. */
    const val ISSUES_NEW = "https://github.com/AlexSchmitz222/plate-quest/issues/new"
    const val RELEASES_PAGE = "https://github.com/AlexSchmitz222/plate-quest/releases/latest"
    private const val API = "https://api.github.com/repos/AlexSchmitz222/plate-quest/releases/latest"

    /** The tag of the newest release (for example "v0.6.0"), or null when it could not be read. */
    fun latestTag(): String? = runCatching {
        val connection = URL(API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "PlateQuest")
            if (connection.responseCode != 200) return null
            val body = connection.inputStream.use { it.readBytes().decodeToString() }
            JSONObject(body).optString("tag_name").takeIf { it.matches(Regex("v?[0-9]+(\\.[0-9]+)*")) }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
