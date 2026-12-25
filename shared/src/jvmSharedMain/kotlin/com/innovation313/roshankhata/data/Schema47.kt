package com.innovation313.roshankhata.data

/**
 * What version 47 adds (24 Dec 2026), as the SQL both migrations run — see [Schema32]:
 *
 *  - invoice_items.batchNumber: the batch a line on an invoice was given from, as printed on the pack, for a shop whose
 *    customer or inspector asks for it on the paper. Free text and optional; null on every line written before, and an
 *    invoice with none looks as it did. It is what the paper says and nothing more: no stock is counted by it.
 *  - what the trades asked for (24 Dec 2026, the owner's word): services, job cards, serial numbers with a warranty, wholesale
 *    and dealer prices, commission. Sizes and colours needed none ([Product.parentId], [Schema36]). Every column is null, or 0
 *    for a service, on all that was written before, so no figure of an old book moves.
 *
 * Travels in a live sync (the column list is read from the table; both devices must be at 47, as at every version) and in
 * the backup, which stays format 21: an older version restores the file and passes over the word it does not know.
 */
object Schema47 {
    /** Every column this version adds: table, column, its type (and default, where it is never null). */
    private val columns: List<Triple<String, String, String>> = listOf(
        Triple("invoice_items", "batchNumber", "TEXT"),
        // Every trade's needs: work that is no stock, two more price lists, a warranty; the customer's list.
        Triple("products", "isService", "INTEGER NOT NULL DEFAULT 0"),
        Triple("products", "wholesalePrice", "REAL"),
        Triple("products", "dealerPrice", "REAL"),
        Triple("products", "warrantyMonths", "INTEGER"),
        Triple("parties", "priceTier", "TEXT"),
        // Who sold it and what he earns by it.
        Triple("staff", "commissionPercent", "REAL"),
        Triple("sales", "soldBy", "INTEGER"),
        Triple("sales", "commissionPercent", "REAL"),
        // The job card: a held ticket with a state.
        Triple("sales", "jobState", "TEXT"),
        Triple("sales", "jobItem", "TEXT"),
        Triple("sales", "jobFault", "TEXT"),
        Triple("sales", "jobPhone", "TEXT"),
        Triple("sales", "jobDue", "INTEGER"),
        Triple("sales", "jobAdvanceId", "INTEGER"),
        // The number of the very piece sold, its warranty, and which one came back.
        Triple("sale_items", "serials", "TEXT"),
        Triple("sale_items", "warrantyTill", "INTEGER"),
        Triple("sale_return_items", "serials", "TEXT")
    )
    val statements: List<String> = columns.map { (t, c, type) -> "ALTER TABLE $t ADD COLUMN $c $type" }
    val newColumns: Map<String, List<String>> = columns.groupBy({ it.first }, { it.second })
}
