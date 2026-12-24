package com.innovation313.roshankhata.data

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A khata sale ("I gave") turned into the rows of a new invoice.
 *
 * Only a starting point: every row lands in the invoice editor, where the
 * owner reads and edits it before anything is saved. The rules keep the
 * rows honest rather than clever:
 *
 *  - A line with a recorded rate keeps that rate. Never recalculated.
 *  - A bonus (free) line keeps its name at rate 0, so the invoice still
 *    shows that it was handed over without charging for it.
 *  - Exactly ONE line without a rate takes whatever is left of the entry's
 *    amount after the priced lines — the only case where the rate is not a
 *    guess. Two or more unpriced lines get rate 0 and the owner fills them.
 *  - An entry with no goods lines (an older one, or a plain amount) becomes
 *    one row: its goods text or note, quantity as recorded or 1, at the rate
 *    that makes the row equal the entry's amount.
 *
 * The invoice id is 0 here; the DAO sets it on save.
 */
object EntryInvoice {

    /** The batches this sale was tagged to, by bill line: what [rows] writes on the invoice's lines. */
    suspend fun batches(dao: KhataDao, entry: LedgerEntry, items: List<EntryItem>): Map<Long, String> =
        (items.map { it.billItemId } + entry.billItemId).filterNotNull().distinct()
            .mapNotNull { id -> dao.getBillItem(id)?.batchNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { id to it } }.toMap()

    fun rows(entry: LedgerEntry, items: List<EntryItem>, batches: Map<Long, String> = emptyMap()): List<InvoiceItem> {
        val lines = items.sortedWith(compareBy({ it.lineNo }, { it.id }))
            .filter { !it.itemName.isNullOrBlank() || it.rate != null }
        if (lines.isEmpty()) return listOf(single(entry).copy(batchNumber = batches[entry.billItemId]))

        val unpriced = lines.filter { !it.isBonus && it.rate == null }
        val pricedTotal = lines.filter { !it.isBonus && it.rate != null }
            .fold(BigDecimal.ZERO) { sum, l ->
                sum.add(BigDecimal.valueOf(LineMath.lineTotal(qty(l.quantity), l.rate) ?: 0.0))
            }
        val leftover = BigDecimal.valueOf(entry.amount).subtract(pricedTotal)

        return lines.map { l ->
            val q = qty(l.quantity)
            val rate = when {
                l.isBonus -> 0.0
                l.rate != null -> l.rate
                unpriced.size == 1 && leftover.signum() > 0 -> divide(leftover, q)
                else -> 0.0
            }
            InvoiceItem(invoiceId = 0, itemName = l.itemName.orEmpty().trim(), quantity = q, unit = l.unit, rate = rate, batchNumber = batches[l.billItemId])
        }
    }

    private fun single(entry: LedgerEntry): InvoiceItem {
        val q = qty(entry.quantity)
        val name = entry.itemName?.takeIf { it.isNotBlank() } ?: entry.note.orEmpty()
        return InvoiceItem(
            invoiceId = 0,
            itemName = name.trim(),
            quantity = q,
            unit = entry.unit,
            rate = divide(BigDecimal.valueOf(entry.amount), q)
        )
    }

    /** A missing or non-positive quantity counts as one. */
    private fun qty(q: Double?): Double = q?.takeIf { it > 0 } ?: 1.0

    private fun divide(total: BigDecimal, q: Double): Double =
        // A derived rate keeps six places, as a cost's does ([Cost.RATE_DECIMALS], BC-3054): 10,000 for 300 kg at 33.33 was 9,999.
        total.divide(BigDecimal.valueOf(q), Cost.RATE_DECIMALS, RoundingMode.HALF_UP).toDouble()

    /**
     * [start] (a new invoice from [entry]) brought to what the khata sale came to (BC-3054), as the debit note is (RK-016): goods of
     * 1,000 written at an agreed 900 opened at 1,000 and nothing said so. Less than the goods is a discount; more is an added line
     * named [adjustLabel]. With a line whose rate is not known (0, for the owner to fill) nothing is added: the rest is its price.
     */
    fun agreed(start: Invoice, entry: LedgerEntry, items: List<EntryItem>, rows: List<InvoiceItem>, adjustLabel: String): Invoice {
        val gap = LineMath.round(entry.amount - InvoiceMath.subtotalOf(rows))
        val rateOpen = rows.count { it.rate == 0.0 } > items.count { it.isBonus || it.rate == 0.0 }
        return when {
            Money.isNegative(gap) -> start.copy(discountAmount = -gap)
            Money.isPositive(gap) && !rateOpen -> start.copy(additionalChargeLabel = adjustLabel, additionalChargeAmount = gap)
            else -> start
        }
    }
}
