package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.EntryItem
import com.innovation313.roshankhata.data.EntryWithItems
import com.innovation313.roshankhata.data.LedgerEntry
import com.innovation313.roshankhata.data.SupplierBill

/**
 * The entry or the bill as its edit form first opened with it (23 Dec 2026, BC-3302). A phone turned in the middle of an edit
 * builds the form again from the book, and the book may have moved: the old typing over the new row would read as changes the
 * owner never made. Kept for as long as the app lives; after a restart the row as it then stands is the measure.
 */
object EditOpened {
    private var entry: EntryWithItems? = null
    private var bill: SupplierBill? = null

    /** [now] for a form opened afresh; for one built [again], what it first opened with. */
    fun entry(now: LedgerEntry, items: List<EntryItem>, again: Boolean): EntryWithItems =
        entry?.takeIf { again && it.entry.id == now.id } ?: EntryWithItems(now, items).also { entry = it }

    fun bill(now: SupplierBill, again: Boolean): SupplierBill = bill?.takeIf { again && it.id == now.id } ?: now.also { bill = it }
}
