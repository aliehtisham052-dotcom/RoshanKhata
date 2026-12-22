package com.innovation313.roshankhata.data

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The computer's small settings files, replaced so that a power cut leaves the old file or the new one, never an empty
 * name (22 Dec 2026, audit D-12 and W4-13): the new file is forced to the disk before it takes the name, and the one it
 * replaces is kept beside it as "<name>.bak", which [readOrBak] reads when the main file is damaged.
 */
object FileReplace {

    /** [tmp] takes [target]'s place; the file that was there is kept as "<target>.bak" when it is not itself damaged. */
    fun atomically(tmp: File, target: File) {
        force(tmp)
        if (!damaged(target)) {
            // A .bak that cannot be made never stops the save itself.
            runCatching {
                val next = File(target.path + ".bak.tmp")
                Files.copy(target.toPath(), next.toPath(), StandardCopyOption.REPLACE_EXISTING)
                force(next)
                move(next, bakOf(target))
            }
        }
        move(tmp, target)
    }

    /** [atomically] without a .bak, for a list whose removed lines must not stay behind in one. */
    internal fun withoutBak(tmp: File, target: File) {
        force(tmp)
        move(tmp, target)
    }

    /**
     * [read] is given [target]; when that is empty, blanked, throws or answers false, the .bak, which is then also put
     * back as [target] so the next save does not start from the damaged one. False when neither could be read. A
     * [target] that is not there at all was removed on purpose (or never made): its .bak is not read. [read] may be
     * called twice: it must start afresh each time.
     */
    fun readOrBak(target: File, read: (File) -> Boolean): Boolean {
        if (!target.exists()) return false
        if (!damaged(target) && tried(target, read)) return true
        val bak = bakOf(target)
        if (damaged(bak) || !tried(bak, read)) return false
        runCatching {
            val tmp = File(target.path + ".tmp")
            Files.copy(bak.toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING)
            force(tmp)
            move(tmp, target)
        }
        return true
    }

    private fun bakOf(target: File) = File(target.path + ".bak")

    private fun tried(file: File, read: (File) -> Boolean): Boolean = try { read(file) } catch (e: Exception) { false }

    /** Not there, empty, or its first byte is a zero: what a power cut leaves of a text file whose data never came. */
    private fun damaged(file: File): Boolean = try {
        !file.isFile || file.length() == 0L || file.inputStream().use { it.read() } == 0
    } catch (e: java.io.IOException) {
        true
    }

    private fun force(file: File) = RandomAccessFile(file, "rw").use { it.channel.force(true) }

    /** One move over the old name, atomic where the disk allows it. */
    private fun move(from: File, to: File) {
        try {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: Exception) {
            Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
