package com.innovation313.roshankhata.data

/**
 * What version 47 adds (24 Dec 2026), as the SQL both migrations run — see [Schema32]:
 *
 *  - invoice_items.batchNumber: the batch a line on an invoice was given from, as printed on the pack, for a shop whose
 *    customer or inspector asks for it on the paper. Free text and optional; null on every line written before, and an
 *    invoice with none looks as it did. It is what the paper says and nothing more: no stock is counted by it.
 *
 * Travels in a live sync (the column list is read from the table; both devices must be at 47, as at every version) and in
 * the backup, which stays format 21: an older version restores the file and passes over the word it does not know.
 */
object Schema47 {
    val statements: List<String> = listOf("ALTER TABLE invoice_items ADD COLUMN batchNumber TEXT")
    val newColumns: Map<String, List<String>> = mapOf("invoice_items" to listOf("batchNumber"))
}
