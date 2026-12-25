// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * The file the finds are kept in, with the state before the last change next to it. A damaged file must neither keep
 * the app from starting nor be overwritten silently: the previous state takes over and the damaged file is kept.
 */
class AtlasFile(private val directory: File) {
    /** What reading a damaged file led to. */
    enum class Recovery {
        /** The state before the last change was taken. */
        BACKUP,

        /** There was no readable earlier state either; the collection starts empty. */
        EMPTY,
    }

    private val file = File(directory, "atlas.json")
    private val backup = File(directory, "atlas.backup.json")
    private val damaged = File(directory, "atlas.damaged.json")

    /** The stored finds; [onRecovery] hears of a damaged file, once: afterwards the file is whole again. */
    fun load(onRecovery: (Recovery) -> Unit = {}): Atlas {
        if (!file.exists()) return Atlas()
        // Only a file that was read and makes no sense is damaged; one that cannot be read right now is left alone.
        val text = file.readText()
        parse(text)?.let { return it }
        val previous = if (backup.exists()) parse(backup.readText()) else null
        file.copyTo(damaged, overwrite = true)
        val atlas = previous ?: Atlas()
        write(file, AtlasExport.export(atlas))
        onRecovery(if (previous != null) Recovery.BACKUP else Recovery.EMPTY)
        return atlas
    }

    /** Stores [atlas] and keeps the state it replaces, which must be readable (callers [load] before they change it). */
    fun save(atlas: Atlas) {
        if (file.exists()) write(backup, file.readText(), sync = false)
        write(file, AtlasExport.export(atlas))
    }

    fun delete() {
        listOf(file, backup, damaged).forEach { it.delete() }
    }

    private fun parse(text: String): Atlas? = runCatching { AtlasExport.import(text) }.getOrNull()

    /**
     * All or nothing: written to a new file, then put in place of the old one. [sync] waits until it is on the disk;
     * the backup does without (every letter of a note is a change), it is only needed when the file itself is damaged.
     */
    private fun write(target: File, text: String, sync: Boolean = true) {
        val tmp = File.createTempFile("atlas", ".tmp", directory)
        try {
            FileOutputStream(tmp).use { it.write(text.toByteArray()); if (sync) it.fd.sync() }
            if (!tmp.renameTo(target)) throw IOException("could not replace ${target.name}")
        } finally {
            tmp.delete()
        }
    }
}
