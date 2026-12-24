package com.innovation313.roshankhata.data

import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.io.Writer
import java.security.MessageDigest

/**
 * The check sum of a backup's text (BC-2307, the owner, 22 Dec 2026). A plain backup was only readable JSON: one digit
 * changed on a bad memory card (4,500 to 4,700) was still a readable file and was restored as it stood. Every backup
 * written from now on ends with the SHA-256 of all its text before that last line, and says near its top that it has one:
 *
 *     { "hasCheckSum": true, ... ,
 *       "checkSum": "sha256:<64 hex digits>"
 *     }
 *
 * A file whose sum differs is refused before anything of the book is touched ([BackupCodec.ImportResult.Why.CHANGED]); so is
 * one that says it has a sum and does not end with it. A file that says nothing of a sum is an older release's and is read
 * exactly as before. Two more keys of the root object and no change of the format's number: an older release passes over
 * names it does not know and restores the file as it always did.
 *
 * A carriage return is not counted: some ways of sending a text file turn a line's end into two characters, and no text
 * inside the file holds a bare one (JSON writes it as \r). Blank space after the last brace is passed over too.
 *
 * It tells of damage, not of an enemy: whoever rewrites a plain file on purpose can write its sum again. Against that there
 * is the locked backup ([BackupSeal]), whose own check stands around this one.
 */
object BackupSum {
    /** At the top of the file: it ends with a sum. */
    const val FLAG = "hasCheckSum"
    const val KEY = "checkSum"

    private const val OPEN = ",\n  \"$KEY\": \"sha256:"
    private const val CLOSE = "\"\n}"
    private const val LENGTH = 64

    private fun hex(b: ByteArray): String = buildString(b.size * 2) {
        for (x in b) { append("0123456789abcdef"[(x.toInt() shr 4) and 0xF]); append("0123456789abcdef"[x.toInt() and 0xF]) }
    }

    /** What is written to it goes on to [out] and is summed as the file's UTF-8 bytes. [end] closes the root object with the sum. */
    internal class Summing(private val out: Writer) : Writer() {
        private val digest = MessageDigest.getInstance("SHA-256")
        // The very encoder the file is written with, so a character it cannot write becomes the same byte in both.
        private val bytes = OutputStreamWriter(object : OutputStream() {
            override fun write(b: Int) { if (b != CR) digest.update(b.toByte()) }
            override fun write(b: ByteArray, off: Int, len: Int) = feed(b, off, len) { a, o, n -> digest.update(a, o, n) }
        }, Charsets.UTF_8)

        override fun write(text: CharArray, off: Int, len: Int) { out.write(text, off, len); bytes.write(text, off, len) }
        override fun flush() = out.flush()
        override fun close() = out.close()

        fun end() {
            bytes.flush()
            out.write(OPEN + hex(digest.digest()) + CLOSE)
        }
    }

    /** [input] as it is, summed as it is read, its last bytes held back: they may be the sum itself. */
    internal class Checking(input: InputStream) : FilterInputStream(input) {
        private val digest = MessageDigest.getInstance("SHA-256")
        private var tail = ByteArray(0)

        override fun read(): Int {
            val one = ByteArray(1)
            while (true) { val n = read(one, 0, 1); if (n < 0) return -1; if (n == 1) return one[0].toInt() and 0xFF }
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = `in`.read(b, off, len)
            if (n > 0) feed(b, off, n, ::take)
            return n
        }

        override fun skip(n: Long): Long {
            val b = ByteArray(minOf(n, 8_192L).toInt().coerceAtLeast(0))
            return if (b.isEmpty()) 0L else read(b, 0, b.size).coerceAtLeast(0).toLong()
        }

        override fun markSupported() = false

        private fun take(b: ByteArray, off: Int, len: Int) {
            val all = tail.size + len
            if (all <= HELD) { tail += b.copyOfRange(off, off + len); return }
            val out = all - HELD
            val fromTail = minOf(out, tail.size)
            digest.update(tail, 0, fromTail)
            digest.update(b, off, out - fromTail)
            tail = tail.copyOfRange(fromTail, tail.size) + b.copyOfRange(off + out - fromTail, off + len)
        }

        /** Reads what is left of the file, then: whether it is as it was written. [flag] is what the file says at its top. */
        fun sound(flag: Any?, key: Any?): Boolean {
            val b = ByteArray(8_192)
            while (read(b, 0, b.size) >= 0) Unit
            // Bytes, not letters: each byte is one character here, so a place in the text is a place in the bytes.
            val text = String(tail, Charsets.ISO_8859_1).trimEnd(' ', '\n', '\t')
            val at = text.length - OPEN.length - LENGTH - CLOSE.length
            val ends = at >= 0 && text.startsWith(OPEN, at) && text.endsWith(CLOSE)
            if (!ends) return flag == null && key == null
            digest.update(tail, 0, at)
            return hex(digest.digest()) == text.substring(at + OPEN.length, at + OPEN.length + LENGTH)
        }
    }

    /**
     * What a backup says of the book, hashed: the same for the same book whenever it was written (23 Dec 2026, BC-3017).
     * The time of writing near the top is left out, and with it the sum at the end, which is taken over that time too: since
     * the sum came (22 Dec) no two backups of an unchanged book hashed alike, and the whole book went up again every day,
     * to Drive and to the heirs' store, for nothing.
     */
    class Content {
        private val digest = MessageDigest.getInstance("SHA-256")
        private var head: java.io.ByteArrayOutputStream? = java.io.ByteArrayOutputStream()
        private var tail = ByteArray(0)

        fun write(b: ByteArray, off: Int = 0, len: Int = b.size) {
            val h = head ?: return pass(b, off, len)
            h.write(b, off, len)
            if (h.size() >= HEAD) openHead()
        }

        private fun openHead() {
            val h = head ?: return
            head = null
            val text = String(h.toByteArray(), Charsets.ISO_8859_1).replace(WRITTEN_AT, "").toByteArray(Charsets.ISO_8859_1)
            pass(text, 0, text.size)
        }

        /** The last bytes are held back: they may be the sum. */
        private fun pass(b: ByteArray, off: Int, len: Int) {
            val all = tail + b.copyOfRange(off, off + len)
            val out = (all.size - LAST).coerceAtLeast(0)
            digest.update(all, 0, out)
            tail = all.copyOfRange(out, all.size)
        }

        fun done(): String {
            openHead()
            val at = tail.size - LAST
            val text = String(tail, Charsets.ISO_8859_1)
            val summed = at >= 0 && text.startsWith(OPEN) && text.endsWith(CLOSE)
            digest.update(tail, 0, if (summed) 0 else tail.size)
            return "sha256:" + hex(digest.digest())
        }
    }

    private const val HEAD = 8_192
    private val WRITTEN_AT = Regex("\"exportedAt\"\\s*:\\s*[0-9]+")
    private const val LAST = OPEN.length + LENGTH + CLOSE.length

    private const val CR = 0x0D
    /** The sum's line with room for the blank space after it. */
    private const val HELD = 1_024

    /** The bytes of [b] that count, a run at a time. */
    private inline fun feed(b: ByteArray, off: Int, len: Int, take: (ByteArray, Int, Int) -> Unit) {
        var from = off
        for (i in off until off + len) if (b[i].toInt() == CR) { if (i > from) take(b, from, i - from); from = i + 1 }
        if (off + len > from) take(b, from, off + len - from)
    }
}
