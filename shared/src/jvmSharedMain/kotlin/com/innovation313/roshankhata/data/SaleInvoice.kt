package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * A counter ticket as an A4 invoice (21 Oct 2026, the critical review): the
 * customer who needs a proper bill for their own books gets one from the
 * sale, in the shop's invoice design, without the lines typed twice.
 *
 * The invoice adds up to exactly what the ticket did: its lines at their
 * rates; every discount (the lines' and the bill's) as one discount; the
 * ticket's tax % where it had one, or the lines' own tax and any round-off
 * as one extra line; what was paid as received. Tax that was inside the
 * prices is said in the note. One invoice per sale: asking again opens the
 * same one (the sale remembers it).
 */
object SaleInvoice {

    /** The sale's invoice id: the one it already has, or a new one made from it. Null for a sale that is not posted. */
    suspend fun of(dao: KhataDao, saleId: Long, words: Words): Long? {
        val full = dao.saleWithLines(saleId) ?: return null
        val s = full.sale
        if (s.status != SaleStatus.DONE || s.isDeleted) return null
        // A cancelled invoice is not the ticket's any more: a corrected one is made (30 Oct 2026, the review).
        s.invoiceId?.let { id -> dao.getInvoice(id)?.takeIf { !it.isDeleted && it.status != DocStatus.CANCELLED }?.let { return it.id } }
        val ownTax = full.items.any { (it.taxRate ?: 0.0) > 0.0 }
        val phone = s.partyId?.let { dao.getParty(it)?.phone }
        val discount = LineMath.round(full.items.sumOf { it.discount } + s.discountAmount)
        val tax = if (ownTax) s.taxAmount else 0.0
        val inside = full.items.filter { it.taxIncluded == true }.sumOf { it.taxAmount ?: 0.0 }
        fun paper(roundOff: Double): Invoice {
            val extra = LineMath.round(tax + roundOff)
            val label = when {
                ownTax && s.taxAmount > 0.0 && roundOff != 0.0 -> words.text(W.pos_tax_total) + " + " + words.text(W.pos_round_off)
                ownTax && s.taxAmount > 0.0 -> words.text(W.pos_tax_total)
                else -> words.text(W.pos_round_off)
            }
            return Invoice(
                customerName = s.customerName ?: words.text(W.pos_walk_in),
                customerPhone = phone,
                invoiceDate = s.timestamp,
                taxPercent = if (ownTax) null else s.taxPercent,
                discountAmount = discount.takeIf { it > 0.0 },
                additionalChargeLabel = label.takeIf { extra != 0.0 },
                additionalChargeAmount = extra.takeIf { it != 0.0 },
                receivedAmount = s.paidTotal,
                // Kept in the book, sent by sync and backup, typed over by the owner: no unseen marks in it (BC-2850).
                note = listOfNotNull(
                    s.saleNumber, s.note,
                    // Which pieces, and till when they are covered (schema 47): the paper a customer brings back with a claim.
                    full.items.mapNotNull { i -> SerialWords.lines(words, i).takeIf { it.isNotEmpty() }?.let { i.itemName + " (" + it.joinToString(", ") + ")" } }.takeIf { it.isNotEmpty() }?.joinToString("; "),
                    inside.takeIf { it > Money.halfCoin }?.let { words.text(W.pos_tax_included) + ": " + Format.money(it) }
                ).joinToString(" · ")
            )
        }
        val items = full.items.map { InvoiceItem(invoiceId = 0, itemName = it.itemName, quantity = it.quantity, unit = it.unit, rate = it.rate) }
        // The paper comes to what the ticket came to (22 Dec 2026, RK-014). The counter rounds each line, an invoice its
        // whole sum, so two lines of 1.5 x 33.33 were 100.00 on the ticket and 99.99 here, and a paid ticket printed a
        // balance of -0.01. The coin between them joins the round-off; an invoice already made is not touched.
        val plain = paper(s.roundOff)
        val coin = LineMath.round(s.grandTotal - plain.totals(items).grandTotal)
        val invoice = if (Money.isZero(coin)) plain else paper(LineMath.round(s.roundOff + coin))
        return dao.linkSaleInvoice(saleId, invoice, items)
    }
}
