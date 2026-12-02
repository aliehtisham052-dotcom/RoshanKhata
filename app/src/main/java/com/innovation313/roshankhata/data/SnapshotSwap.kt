package com.innovation313.roshankhata.data

import java.io.File

/**
 * The last step of a daily-copy restore: the folded copy ([tmp], "<book>.restoring") takes the place of the book.
 * Plain files only, so a test can run every order of it without Android (BC-245, 24 Nov 2026).
 *
 * The old book's write-ahead log belongs to the OLD file: left beside the new one SQLite would replay it over the
 * restored book. But it also holds committed writes of the old book, so it is never deleted before the new file is in
 * place and never lost when the rename fails:
 *
 *  1. the log is MOVED aside ("<book>-wal.old"), the shared-memory index (rebuilt from the log, no data) is deleted;
 *  2. one rename puts the copy over the book;
 *  3. only a rename that went through deletes the aside log; one that failed (or threw) puts the log back, so the
 *     live book is exactly as it was and the owner has lost nothing.
 *
 * A rollback journal ("<book>-journal", a book on Android 7-8 or a low-RAM phone, or one whose last write was cut
 * short) is the same kind of file (2 Dec 2026, the review of C2, L2): a hot journal left beside the NEW book would be
 * "rolled back" into it on the next open and tear it. It goes aside and comes back exactly as the log does ([LOGS]).
 *
 * A process killed between 1 and 2 leaves the log aside, the copy still named ".restoring" and the old book:
 * [recover] (to be called before the book is opened) puts the log back in that case, or removes it when the rename
 * had gone through.
 */
object SnapshotSwap {

    /** The files beside a book that may hold its committed (or half-written) pages: moved with it, never left behind. */
    val LOGS = listOf("-wal", "-journal")

    /** True when [tmp] is now the book. Never throws for a failed rename; the logs are back where they were then. */
    fun swap(live: File, tmp: File, rename: (File, File) -> Boolean = { from, to -> from.renameTo(to) }): Boolean {
        val shm = File(live.path + "-shm")
        // A log left aside by an earlier killed run is dealt with first (it may hold the only copy of those writes).
        recover(live)
        val moved = ArrayList<Pair<File, File>>()
        for (side in LOGS) {
            val log = File(live.path + side)
            if (!log.exists()) continue
            val aside = File(live.path + side + ".old")
            aside.delete()
            val ok = try { rename(log, aside) } catch (e: Exception) { putBack(moved); throw e }
            // A log that cannot be moved aside could not be kept: the book is left exactly as it is.
            if (!ok) { putBack(moved); return false }
            moved += log to aside
        }
        shm.delete()
        val done = try { rename(tmp, live) } catch (e: Exception) { putBack(moved); throw e }
        if (!done) { putBack(moved); return false }
        for ((_, aside) in moved) aside.delete()
        return true
    }

    private fun putBack(moved: List<Pair<File, File>>) {
        for ((log, aside) in moved) if (aside.exists() && !log.exists()) aside.renameTo(log)
    }

    /**
     * After a run killed inside [swap]: the copy still waiting as ".restoring" means the rename never happened, so
     * the logs aside go back to their place; no ".restoring" means the book was replaced and the old logs are dropped.
     * Call it before the book is opened, never while it is open.
     */
    fun recover(live: File) {
        val waiting = File(live.path + ".restoring").exists()
        for (side in LOGS) {
            val aside = File(live.path + side + ".old")
            if (!aside.exists()) continue
            val log = File(live.path + side)
            if (waiting && live.exists()) {
                if (!log.exists()) aside.renameTo(log)
            } else if (live.exists()) {
                aside.delete()
            }
        }
    }

    /**
     * [f]'s bytes on the storage itself, not only in the kernel's cache (2 Dec 2026, the review of C2): a copy is
     * renamed into a name the restore relies on only after this, so a power cut never leaves a name pointing at a
     * file that was never written out. A missing file is left alone (never created). Throws when the disk refuses.
     */
    fun syncFile(f: File) {
        if (!f.isFile) return
        java.io.FileOutputStream(f, true).use { it.fd.sync() }
    }
}
