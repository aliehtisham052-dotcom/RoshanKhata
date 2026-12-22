package com.innovation313.roshankhata.data

/**
 * The batch numbers that lead nowhere, cleared (B-01 and H6-01, 22 Dec 2026).
 *
 * A sale's line keeps the number of the supplier-bill line it was sold from (billItemId). It is a note between two rows,
 * not a foreign key, so a bill deleted for good (by Empty bin, by the 30-day sweep, or by the other device through live
 * sync) left the note pointing at nothing, and every later backup of the book was refused as incomplete. These
 * statements clear such a note and change nothing else: the sale, its goods and its money stay as they were. They may
 * run any number of times.
 *
 * Run by [KhataDao.clearLostPointers] (the bin's purge, and before every backup), by the book as it opens ([mendStored])
 * and by live sync after a parcel is applied. A test holds the DAO's own text to this list.
 */
object PointerMend {

    private const val LOST = "billItemId IS NOT NULL AND billItemId NOT IN (SELECT id FROM bill_items)"

    /** Every table that names a batch. */
    private val TABLES = listOf("transactions", "entry_items", "sale_items", "sale_return_items", "stock_adjustments")

    /** One UPDATE for each table. */
    val SQL: List<String> = TABLES.map { "UPDATE $it SET billItemId = NULL WHERE $LOST" }

    /** Asks whether any row needs [SQL] at all: 1 or 0. */
    val NEEDED: String = "SELECT " + TABLES.joinToString(" OR ") { "EXISTS (SELECT 1 FROM $it WHERE $LOST)" }

    /**
     * The mending pass on opening a book: a book already holed is put right, once, and a sound one is only read. Kept
     * out of live sync's log as [UnitWords.repairStored] is, for its reason: each device mends its own copy alike, and
     * the same change arriving from both would read as a conflict.
     */
    fun mendStored(needed: (String) -> Boolean, inTransaction: (() -> Unit) -> Unit, exec: (String) -> Unit) {
        // A book from before one of these tables cannot be asked, and needs nothing.
        if (!runCatching { needed(NEEDED) }.getOrDefault(false)) return
        runCatching {
            inTransaction {
                val muted = runCatching { exec(UnitWords.MUTE) }.isSuccess
                for (sql in SQL) runCatching { exec(sql) }
                if (muted) exec(UnitWords.UNMUTE)
            }
        }
    }
}
