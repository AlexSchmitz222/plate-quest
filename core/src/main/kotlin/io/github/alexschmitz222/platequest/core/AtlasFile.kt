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

    /**
     * The stored finds, to show them; [onRecovery] hears of a damaged file, once: afterwards the file is whole again.
     * Null if the storage refuses: the file cannot be read right now, or it is damaged and cannot be repaired. Nothing is
     * lost then, the next call tries again. Never store a change of what this returned: that is what [update] is for.
     */
    fun load(onProblem: (IOException) -> Unit = {}, onRecovery: (Recovery) -> Unit = {}): Atlas? =
        try {
            read(onRecovery)
        } catch (e: IOException) {
            onProblem(e)
            null
        }

    /**
     * Changes the stored finds. An [IOException] says that nothing was stored: the old finds are still there. That includes
     * finds that cannot be read, so that a change never replaces them with a collection that only looks empty.
     */
    fun update(onRecovery: (Recovery) -> Unit = {}, change: (Atlas) -> Atlas): Atlas {
        val atlas = change(read(onRecovery))
        save(atlas)
        return atlas
    }

    private fun read(onRecovery: (Recovery) -> Unit): Atlas {
        if (!file.exists()) return Atlas()
        // Only a file that was read and makes no sense is damaged; one that cannot be read right now is left alone.
        val bytes = file.readBytes()
        parse(bytes)?.let { return it }
        val previous = if (backup.exists()) parse(backup.readBytes()) else null
        write(damaged, bytes)
        val atlas = previous ?: Atlas()
        write(file, AtlasExport.export(atlas).toByteArray())
        onRecovery(if (previous != null) Recovery.BACKUP else Recovery.EMPTY)
        return atlas
    }

    /** Stores [atlas] and keeps the state it replaces, which must be readable ([read] saw to that). */
    private fun save(atlas: Atlas) {
        if (file.exists()) write(backup, file.readBytes(), sync = false)
        write(file, AtlasExport.export(atlas).toByteArray())
    }

    fun delete() {
        listOf(file, backup, damaged).forEach { it.delete() }
    }

    private fun parse(bytes: ByteArray): Atlas? = runCatching { AtlasExport.import(bytes.decodeToString()) }.getOrNull()

    /**
     * All or nothing: written to a new file, then put in place of the old one. [sync] waits until it is on the disk;
     * the backup does without (every letter of a note is a change), it is only needed when the file itself is damaged.
     */
    private fun write(target: File, bytes: ByteArray, sync: Boolean = true) {
        val tmp = File.createTempFile("atlas", ".tmp", directory)
        try {
            FileOutputStream(tmp).use { it.write(bytes); if (sync) it.fd.sync() }
            if (!tmp.renameTo(target)) throw IOException("could not replace ${target.name}")
        } finally {
            tmp.delete()
        }
    }
}
