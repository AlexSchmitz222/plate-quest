// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

// Java hands on the words of the system only (they are never translated): "write failed: ENOSPC (No space left on device)".
private val FULL = listOf("No space left on device", "ENOSPC", "Quota exceeded", "EDQUOT")

/** Whether writing failed because there is no space left; everything else is a fault the user cannot clear up by deleting. */
val IOException.isStorageFull: Boolean
    get() = generateSequence<Throwable>(this) { it.cause }.take(5)
        .any { error -> FULL.any { error.message.orEmpty().contains(it, ignoreCase = true) } }

/** Everything that is left in the stream, or null if that is more than [limit] bytes (it stops reading there). */
fun InputStream.readAtMost(limit: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer)
        if (count < 0) return out.toByteArray()
        if (out.size() + count > limit) return null
        out.write(buffer, 0, count)
    }
}
