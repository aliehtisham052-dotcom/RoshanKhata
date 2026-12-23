package com.innovation313.roshankhata.data

import java.io.File
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap

/**
 * "A transfer between two shops is open" (23 Dec 2026, RK-031), one small file each beside the books in [home]: the two
 * books are two files, and a power cut between their writes left the goods in both shops, or in neither, for good. The
 * mark is on the disk before the first book is written. It stays after the last too, saying so, until the next start has
 * read the transfer in both books: what a book wrote last may itself be lost when the power goes.
 */
class TransferMarks(private val home: File) {

    private class Mark(val number: String, val from: Long, val to: Long, val at: Long, val done: Boolean)

    private fun file(number: String) = File(home, PREFIX + number + SUFFIX)

    private fun write(m: Mark) {
        val tmp = File(home, PREFIX + m.number + ".tmp")
        tmp.writer(Charsets.UTF_8).use { w ->
            Properties().apply {
                setProperty("number", m.number); setProperty("from", m.from.toString()); setProperty("to", m.to.toString())
                setProperty("at", m.at.toString()); setProperty("done", m.done.toString())
            }.store(w, null)
        }
        FileReplace.withoutBak(tmp, file(m.number))
    }

    private fun read(f: File): Mark? = runCatching {
        val p = Properties().apply { f.reader(Charsets.UTF_8).use { load(it) } }
        Mark(p.getProperty("number"), p.getProperty("from").toLong(), p.getProperty("to").toLong(), p.getProperty("at").toLong(), p.getProperty("done") == "true")
    }.getOrNull()

    /**
     * [send] with its transfer marked: open before it, done once it returned. One that failed keeps its open mark (its own
     * step back may have failed too). A mark that cannot be written stops the transfer before any book is touched.
     */
    suspend fun <R> during(number: String, from: Long, to: Long, at: Long, send: suspend () -> R): R {
        running += number
        try {
            write(Mark(number, from, to, at, done = false))
            val r = send()
            // The goods are in both books: a mark that cannot be renewed only means the plain rule at the next start.
            runCatching { write(Mark(number, from, to, at, done = true)) }
            return r
        } finally {
            running -= number
        }
    }

    /**
     * At the app's start: every transfer still marked is settled ([StockTransfer.settle]) and its mark goes. [withBooks]
     * opens the two shops' books for the block and answers false when one of them is not there any more (a shop deleted
     * since): nothing to settle then. A book that does not open now keeps the mark for the next start. How many were
     * taken back.
     */
    suspend fun settleAll(withBooks: suspend (from: Long, to: Long, block: suspend (KhataDao, KhataDao) -> Unit) -> Boolean): Int {
        var back = 0
        val marks = home.listFiles { f -> f.name.startsWith(PREFIX) && f.name.endsWith(SUFFIX) }.orEmpty().sortedBy { it.name }
        for (f in marks) {
            val m = read(f)
            // Not a mark anybody can read: nothing can be done with it.
            if (m == null) { f.delete(); continue }
            if (m.number in running) continue
            try {
                withBooks(m.from, m.to) { from, to -> if (StockTransfer.settle(m.number, m.at, m.done, from, to)) back++ }
                f.delete()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Tried again at the next start.
            }
        }
        return back
    }

    private companion object {
        const val PREFIX = "transfer_"
        const val SUFFIX = ".open"
        /** Being written now, in this run of the app: a change of shop at that moment must not take one back half way. */
        val running: MutableSet<String> = ConcurrentHashMap.newKeySet()
    }
}
