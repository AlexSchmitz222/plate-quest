// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.AtlasExport
import io.github.alexschmitz222.platequest.core.AtlasImport
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.ImportResult
import io.github.alexschmitz222.platequest.core.readAtMost
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/** The backup as a document the user picked. Reads and writes files: call it off the main thread. */
object BackupFile {
    /** A collection of every plate there is has less than 2 MB; far larger files would only fill the memory. */
    private const val MAX_BYTES = 20 * 1024 * 1024

    sealed interface Read {
        class Finds(val result: ImportResult) : Read
        data object TooLarge : Read
        data object Failed : Read
    }

    fun read(context: Context, uri: Uri, countries: List<Country>): Read = try {
        val stream = context.contentResolver.openInputStream(uri) ?: throw IOException("no stream")
        val bytes = stream.use { it.readAtMost(MAX_BYTES) }
        if (bytes == null) Read.TooLarge else Read.Finds(AtlasImport.read(bytes.decodeToString(), countries))
    } catch (e: Exception) {
        // Whatever another app hands over must not end this one; the message tells the user that it is no backup.
        CrashLog.note("import", e)
        Read.Failed
    } catch (e: OutOfMemoryError) {
        CrashLog.note("import", e)
        Read.Failed
    }

    /**
     * True only after everything is written, on the disk and closed. A document that could not be filled is removed again, but
     * not an older backup that the user wanted to replace, as long as nothing was written into it.
     */
    fun write(context: Context, uri: Uri, finds: Atlas): Boolean {
        val resolver = context.contentResolver
        var begun = false
        try {
            val bytes = AtlasExport.export(finds).toByteArray()
            val stream = resolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")
            stream.use {
                begun = true
                it.write(bytes)
                it.sync()
            }
            return true
        } catch (e: IOException) {
            CrashLog.note("export", e)
        } catch (e: SecurityException) {
            CrashLog.note("export", e)
        }
        // Not every provider can read it again or delete it.
        runCatching { if (begun || resolver.openInputStream(uri)?.use { it.read() } == -1) DocumentsContract.deleteDocument(resolver, uri) }
        return false
    }

    /** A full card or stick can take everything at first and fail only here; closing would hide that. */
    private fun OutputStream.sync() {
        val descriptor = (this as? FileOutputStream)?.fd ?: return
        try {
            Os.fsync(descriptor)
        } catch (e: ErrnoException) {
            // Not a file but a pipe to the app that stores it: there is nothing to wait for.
            if (e.errno != OsConstants.EINVAL && e.errno != OsConstants.EROFS) throw IOException(e)
        }
    }
}
