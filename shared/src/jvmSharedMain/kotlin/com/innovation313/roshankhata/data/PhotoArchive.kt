package com.innovation313.roshankhata.data

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The plain-file half of the photo archive (22 Dec 2026, audit D-02 and D-15): what tells one set of photos from
 * another, the zip itself, and a picture put in the place of an older one. No Android, so it is tested on the JVM.
 */
object PhotoArchive {
    /** One day for every entry: a zip entry without a time gets the clock's, and two archives of the same photos differ. */
    private const val ENTRY_TIME = 946_684_800_000L // 1 Jan 2000

    /**
     * The photos as one line, taken from their names, sizes and times, never from a zip's bytes (those hold the clock,
     * so an unchanged set was sent again every time). Null when there are none.
     */
    fun signature(sources: List<Pair<String, File>>): String? {
        if (sources.isEmpty()) return null
        val md = MessageDigest.getInstance("SHA-256")
        for ((name, file) in sources.sortedBy { it.first }) {
            md.update("$name\t${file.length()}\t${file.lastModified()}\n".toByteArray(Charsets.UTF_8))
        }
        return "list:" + md.digest().joinToString("") { "%02x".format(it) }
    }

    /** [sources] written to [out] as a zip, in name order; [out] is closed. */
    fun zip(sources: List<Pair<String, File>>, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            for ((name, file) in sources.sortedBy { it.first }) {
                zip.putNextEntry(ZipEntry(name).apply { time = ENTRY_TIME })
                file.inputStream().buffered().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * [input] written to [target] only once it is whole: to a new file beside it, forced to the disk, then renamed over
     * it. At most [room] bytes. Returns the count written, or null when it is larger; then, and when anything throws,
     * the picture that was there is still there. [input] is left open.
     */
    fun putInPlace(input: InputStream, target: File, room: Long): Long? {
        val dir = target.absoluteFile.parentFile ?: throw java.io.IOException("no folder for ${target.name}")
        dir.mkdirs()
        // Starts with a dot and ends in .tmp, as ImageFiles.replace names its own: the archive leaves such files out.
        val tmp = File.createTempFile(".${target.name}.", ".tmp", dir)
        try {
            val count = FileOutputStream(tmp).use { file ->
                val out = file.buffered()
                val buf = ByteArray(1 shl 16)
                var n = 0L
                while (true) {
                    val r = input.read(buf)
                    if (r < 0) break
                    n += r
                    if (n > room) return null
                    out.write(buf, 0, r)
                }
                out.flush()
                file.fd.sync()
                n
            }
            try { replaceFile(tmp, target) } catch (e: java.io.IOException) { throw java.io.IOException("not renamed: ${target.name}", e) }
            return count
        } finally {
            tmp.delete()
        }
    }
}
