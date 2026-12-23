package com.innovation313.roshankhata.data

import java.io.File

/** Which damaged books, [oldestFirst], go when [keep] stay: never the first, nor the newest of the rest. */
object DamagedBooks {
    fun <T> toDrop(oldestFirst: List<T>, keep: Int): List<T> = oldestFirst.drop(1).dropLast((keep - 1).coerceAtLeast(0))
}

/**
 * The file found at a book's name after that book was moved aside as damaged (23 Dec 2026, BC-1574).
 *
 * Any file there used to pass for the healthy book. But Android opens a damaged book twice: when the first try calls it
 * damaged, the file is moved aside and the very same call opens the name again and MAKES an empty book there. The owner
 * then met an empty khata without a word while his daily copy was whole. So the file is asked what it holds.
 */
object MovedBook {
    /** Where a man's own work stands. Settings, the log and the day's close come with a new book by themselves. */
    val LEDGER = listOf("parties", "transactions", "cashbook", "sales", "products", "supplier_bills")

    /** The rows of [LEDGER] in one number. The tables this file has are asked first: an empty file has none. */
    const val HAS_TABLE = "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?"

    /**
     * Whether the file at the book's name is his book. [rows]: what it holds (null: cannot be read, or no ledger in it).
     * [placed]: the rebuild itself said it was putting a copy there. [copyRows]: what the newest usable daily copy holds,
     * asked only when it decides. A file with less in it than that copy was made by the system, not by the rebuild.
     */
    fun isHis(rows: Long?, placed: Boolean, copyRows: () -> Long?): Boolean =
        rows != null && rows > 0L && (placed || (copyRows() ?: 0L) <= rows)

    /**
     * [file] and its logs get another name, "<book>.stray-<stamp>", and nothing is deleted: a line may have been written
     * into it. Not counted among the damaged books kept (the oldest of those go). Null when it could not be moved.
     */
    fun setAside(file: File, stamp: String, sides: List<String> = listOf("-wal", "-shm", "-journal")): File? {
        var to = File("${file.path}.stray-$stamp")
        var n = 1
        while (to.exists()) to = File("${file.path}.stray-$stamp-${n++}")
        if (!file.renameTo(to)) return null
        for (side in sides) File(file.path + side).let { if (it.isFile) it.renameTo(File(to.path + side)) }
        return to
    }
}
