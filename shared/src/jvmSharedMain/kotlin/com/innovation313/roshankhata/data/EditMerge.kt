package com.innovation313.roshankhata.data

/**
 * A form that was open while the same row changed on the other device (23 Dec 2026, R6a-13, R6a-45; [KhataDao.editParty]'s
 * rule of 22 Dec, for entries and bills). The form's own copy of the row was written back whole: a note added on the computer
 * put the phone's 5,000 back to 500, and a bill deleted on the phone came alive with nobody owing it.
 *
 * What the form did not change stays as the row holds it now. A figure or a list of goods that BOTH changed, and not to the
 * same, is nobody's to choose: nothing is written ([EditRefused.Why.CHANGED]) and the owner looks at it again.
 */
class EditRefused(val why: Why) : IllegalStateException("edit refused: $why") {
    /** [GONE]: deleted, or in the bin. [CHANGED]: its amount or its goods were changed to something else meanwhile. */
    enum class Why { GONE, CHANGED }
}

object EditMerge {
    /** A form's field: [after] when the form changed it from [before], else what the row holds [now]. */
    private fun <T> taken(before: T, after: T, now: T): T = if (before == after) now else after

    /** The same, for what counts as money: two different changes are refused. */
    private fun <T> agreed(before: T, after: T, now: T, same: (T, T) -> Boolean): T = when {
        same(before, after) -> now
        same(before, now) || same(after, now) -> after
        else -> throw EditRefused(EditRefused.Why.CHANGED)
    }

    private val sameMoney = { a: Double, b: Double -> Money.isZero(a - b) }

    /** The goods as a person reads them: their row numbers, and a product found by the name, are no change of his. */
    private fun read(items: List<EntryItem>) = items.sortedWith(compareBy({ it.lineNo }, { it.id })).map {
        listOf(it.itemName?.trim().orEmpty(), it.quantity, it.unit?.trim().orEmpty(), it.rate, it.isBonus, it.billItemId)
    }

    /** The lines of a form come in its own order and mostly without numbers: they are put in that order first. */
    private fun numbered(items: List<EntryItem>) = items.mapIndexed { i, x -> x.copy(id = 0, lineNo = i) }

    fun items(before: List<EntryItem>, after: List<EntryItem>, now: List<EntryItem>): List<EntryItem> {
        val was = read(before); val said = read(numbered(after)); val stands = read(now)
        return when {
            // Nothing moved in the book: the form's list goes as it is, with the products it found.
            was == stands || said == stands -> after
            was == said -> now
            else -> throw EditRefused(EditRefused.Why.CHANGED)
        }
    }

    fun entry(before: LedgerEntry, after: LedgerEntry, now: LedgerEntry): LedgerEntry {
        // The way of paying and its number are one answer.
        val way = taken(before.paymentMethod to before.paymentRef, after.paymentMethod to after.paymentRef, now.paymentMethod to now.paymentRef)
        return now.copy(
            amount = agreed(before.amount, after.amount, now.amount, sameMoney),
            note = taken(before.note?.takeIf { it.isNotBlank() }, after.note, now.note),
            timestamp = taken(before.timestamp, after.timestamp, now.timestamp),
            isQarzeHasna = taken(before.isQarzeHasna, after.isQarzeHasna, now.isQarzeHasna),
            recovery = taken(before.recovery, after.recovery, now.recovery),
            billPhotoPath = taken(before.billPhotoPath, after.billPhotoPath, now.billPhotoPath),
            paymentMethod = way.first,
            paymentRef = way.second,
            rateType = taken(before.rateType, after.rateType, now.rateType),
            // A form says Money or not, never the kinds behind it ([EntryKind.shown]).
            entryKind = if (EntryKind.shown(before.entryKind) == EntryKind.shown(after.entryKind)) now.entryKind else after.entryKind
        )
    }

    /** A bill's five fields on the form; whose it is, its khata entry, its picture and the bin are the row's own. */
    fun bill(before: SupplierBill, after: SupplierBill, now: SupplierBill): SupplierBill = now.copy(
        billNumber = taken(before.billNumber?.takeIf { it.isNotBlank() }, after.billNumber, now.billNumber),
        totalAmount = agreed(before.totalAmount, after.totalAmount, now.totalAmount, sameMoney),
        billDate = taken(before.billDate, after.billDate, now.billDate),
        dueDate = taken(before.dueDate, after.dueDate, now.dueDate),
        note = taken(before.note?.takeIf { it.isNotBlank() }, after.note, now.note)
    )
}
