package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.CounterDraft
import com.innovation313.roshankhata.data.Product
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.CRC32

/**
 * The open counter ticket on the disk (22 Dec 2026, BC-2202): it lived in memory only, so a power cut in the middle of a
 * twenty-line sale lost all of it. A small file beside the book ("counter_ticket_<shop>.txt") holds what is typed
 * ([CounterDraft.snapshot], the phone's own record of a ticket), and goes when the ticket is rung up, held or cleared.
 *
 * It is never posted from here: a ticket brought back is a ticket typed in, and every figure, price check and PIN is asked
 * again by the counter. A ticket whose sale was written just as the power went is known by the moment on it
 * ([posting], the sale's own timestamp) and is not offered twice.
 */
internal class CounterJournal(val file: File) {

    /** What was found: the ticket as typed, when it was last written, and the time of the sale it was being rung up as (null: it was not). */
    class Kept(val fields: List<String>, val at: Long, val postingAt: Long?)

    private val lock = Any()

    /** The ticket as it stands now. A disk that refuses is no reason to stop a sale: false, and the counter goes on. */
    fun write(fields: List<String>, postingAt: Long? = null, now: Long = System.currentTimeMillis()): Boolean = synchronized(lock) {
        runCatching {
            val body = (listOf(now.toString(), postingAt?.toString().orEmpty()) + fields).joinToString("\n") { escape(it) }
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            FileOutputStream(tmp).use { o -> o.write((MARK + " " + crc(body) + "\n" + body).toByteArray(Charsets.UTF_8)); o.fd.sync() }
            // No .bak on purpose: an older ticket left behind in one could be offered after it was sold.
            try { Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
            catch (e: java.nio.file.AtomicMoveNotSupportedException) { Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING) }
            true
        }.getOrDefault(false)
    }

    @Volatile private var writing = false

    /**
     * The ticket is being written to the book as of [at] (the sale's own timestamp): said on the disk first, so a sale that
     * was written just before the power went is known when the app opens again. Until [settled], [keep] leaves the file alone.
     */
    fun posting(at: Long, fields: List<String>) { synchronized(lock) { writing = true; write(fields, at) } }

    /** The book has answered, yes or no: the file follows the till again. */
    fun settled() { writing = false }

    /** The till's changes, a moment after each. */
    fun keep(fields: List<String>) { synchronized(lock) { if (!writing) write(fields) } }

    fun forget() { synchronized(lock) { runCatching { file.delete() }; runCatching { File(file.path + ".tmp").delete() } } }

    /** The ticket on the disk, or null: none, torn, damaged, older than [MAX_AGE_MS], or written by a clock far ahead. */
    fun read(now: Long = System.currentTimeMillis()): Kept? = synchronized(lock) {
        runCatching {
            if (!file.isFile || file.length() > MAX_BYTES) return@runCatching null
            val text = file.readText(Charsets.UTF_8)
            val head = text.substringBefore('\n')
            val body = text.substringAfter('\n', "")
            if (head != MARK + " " + crc(body)) return@runCatching null
            val f = body.split('\n').map { unescape(it) }
            val at = f[0].toLong()
            if (now - at > MAX_AGE_MS || at - now > DAY_MS) return@runCatching null
            Kept(f.drop(2), at, f[1].toLongOrNull())
        }.getOrNull()
    }

    companion object {
        private const val MARK = "roshan-counter-1"
        private const val DAY_MS = 24L * 60 * 60 * 1000 // 24 h on purpose: a saved ticket's age is time that truly passed
        /** A ticket a week old is nobody's at the counter any more. */
        const val MAX_AGE_MS = 7 * DAY_MS
        private const val MAX_BYTES = 2_000_000L

        fun fileOf(home: File, business: Long) = File(home, "counter_ticket_$business.txt")

        private val all = HashMap<String, CounterJournal>()

        /** The one journal of a shop's counter: the page that rings up and the window that keeps the file must agree on [posting]. */
        fun of(home: File, business: Long): CounterJournal = synchronized(all) { all.getOrPut(fileOf(home, business).absolutePath) { CounterJournal(fileOf(home, business)) } }

        private val live = HashMap<String, () -> Unit>()

        /** The window's own way to empty its till, for [bookReplaced]; null takes it back. */
        fun listen(home: File, business: Long, onReplaced: (() -> Unit)?) = synchronized(live) {
            val key = fileOf(home, business).absolutePath
            if (onReplaced == null) live.remove(key) else live[key] = onReplaced
            Unit
        }

        /**
         * The book under the counter was replaced (a restore): the ticket's customer, products and held bill are row numbers
         * of the book that is gone, and may now be other people's. The file goes and the window empties its till.
         */
        fun bookReplaced(home: File, business: Long) {
            val f = fileOf(home, business)
            of(home, business).forget()
            synchronized(live) { live[f.absolutePath] }?.invoke()
        }

        /** Whether anything on the till is worth a question tomorrow: goods or money, not a customer's name alone. */
        fun worth(draft: CounterDraft): Boolean = draft.lines.isNotEmpty() || draft.payments.any { it.amount.isNotBlank() }

        /**
         * [kept] back on the till as typed. What no longer answers in the book is let go, never guessed: a customer who is
         * not there under that name (the sale is a walk-in's until one is chosen), a product now called something else (the
         * line is one typed by hand, which asks for the price permission), a held bill no longer held. False: nothing usable.
         */
        fun bringBack(
            kept: Kept, draft: CounterDraft, products: List<Product>, onHand: Map<Long, Double?>,
            partyName: (Long) -> String?, stillHeld: (Long) -> Boolean
        ): Boolean {
            if (!draft.restore(kept.fields)) return false
            draft.partyId?.let { id ->
                val now = partyName(id)
                if (now == null || !same(now, draft.partyName.orEmpty())) {
                    draft.partyId = null; draft.partyName = null; draft.due = null; draft.pointsUsed = 0.0
                }
            }
            if (draft.heldId?.let { stillHeld(it) } == false) draft.heldId = null
            val byId = products.associateBy { it.id }
            for (i in draft.lines.indices) {
                val l = draft.lines[i]
                val id = l.productId ?: continue
                if (byId[id]?.let { same(it.name, l.name) } != true)
                    draft.lines[i] = CounterDraft.Line(null, l.name, l.qty, l.unit, l.rate, l.discount, taxRate = l.taxRate, taxIncluded = l.taxIncluded)
            }
            draft.relink(products, onHand)
            return true
        }

        private fun same(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)
        private fun crc(s: String): String = CRC32().apply { update(s.toByteArray(Charsets.UTF_8)) }.value.toString(16)
        private fun escape(s: String) = s.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r")
        private fun unescape(s: String): String {
            if ('\\' !in s) return s
            val out = StringBuilder(s.length)
            var i = 0
            while (i < s.length) {
                val ch = s[i++]
                if (ch != '\\' || i >= s.length) { out.append(ch); continue }
                when (val n = s[i++]) { 'n' -> out.append('\n'); 'r' -> out.append('\r'); else -> out.append(n) }
            }
            return out.toString()
        }
    }
}
