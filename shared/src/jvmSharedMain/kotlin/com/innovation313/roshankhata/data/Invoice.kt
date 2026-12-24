package com.innovation313.roshankhata.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * A printable bill handed to a customer — deliberately NOT the khata ledger.
 *
 * THE LEDGER IS THE MONEY everywhere else in this app; an invoice is the one
 * place that rule is set aside on purpose. A shopkeeper hands out an invoice
 * for a cash sale that never touches anyone's balance, or to quote a price
 * before anything is agreed — writing either into the ledger would put a debt
 * on a customer's account that was never owed. So [customerName] is a plain
 * snapshot copied from whichever party the owner picked or typed, not a link:
 * no partyId, no foreign key, nothing here ever changes a balance, and this
 * table has no view onto khata data at all beyond that one copied name.
 *
 * [invoiceNumber] follows [SupplierBill]/[LedgerEntry]'s own pattern — read
 * and reserved inside one @Transaction (see
 * [KhataDao.saveInvoiceWithItems]) so two near-simultaneous invoices can
 * never collide on the same printed number.
 *
 * Since schema 40 (29 Oct 2026) the row is every customer-facing document,
 * not the invoice alone: [kind] says whether it is a quotation, a proforma
 * invoice, a sales order, a delivery challan or the invoice ([DocKind]), each
 * numbered in its own series; [status] where it stands ([DocStatus]); and
 * [sourceDocId] which document it was made from. The invoice IS the
 * document — one table, one editor, ten designs, one sync, one backup.
 */
// isDeleted+kind+invoiceDate: schema 41 (30 Oct 2026) — the Documents page's kind pills and newest-first window.
@Entity(tableName = "invoices", indices = [Index("uid"), Index("sourceDocId"), Index(value = ["isDeleted", "kind", "invoiceDate"])])
data class Invoice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    /** The number: as the owner typed it, else given by [KhataDao.saveInvoiceWithItems] when it is blank. */
    val invoiceNumber: String = "",

    /** A snapshot of a name — see the class doc. Never a link back to a party. */
    val customerName: String,
    val customerPhone: String? = null,

    /** Date on the document. May not be the moment it was entered. */
    val invoiceDate: Long = System.currentTimeMillis(),

    /** When payment is expected. Null when nothing was agreed — most cash sales. */
    val dueDate: Long? = null,

    /**
     * Percent, not an amount — 5.0 means 5%. Applied to the item subtotal.
     * Null means the template that shows a tax line simply omits it, rather
     * than printing a 0% row on every invoice a shop that never charges tax
     * creates.
     */
    val taxPercent: Double? = null,

    /** Same shape as [taxPercent], applied before it. Null omits the line. */
    val discountPercent: Double? = null,

    /**
     * A single extra line — freight, labour, loading — added after tax, not
     * a percentage of anything. Both null or both set; there is no meaning
     * to an amount with no label or a label with no amount, so the UI keeps
     * them together.
     */
    val additionalChargeLabel: String? = null,
    val additionalChargeAmount: Double? = null,

    /**
     * What has actually been handed over against this invoice, if the
     * owner records it here — separate from the khata ledger, which is
     * still the only place a real payment is tracked for a customer who
     * has an account. Null means nothing was recorded, not that nothing was
     * paid; a template shows a Balance Due line only when this is set.
     */
    val receivedAmount: Double? = null,

    val note: String? = null,

    /** Which print design this invoice uses. Templates are numbered from 1. */
    val templateId: Int = 1,

    val createdAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,

    /**
     * The khata sale this invoice was made from (v22), or null for one typed
     * from scratch. Lets that entry open its existing invoice instead of
     * making a second one for the same sale. A plain number, not a foreign
     * key: the customer name on an invoice is already a snapshot, and binning
     * the entry must not touch a document that may have been handed over.
     */
    val sourceEntryId: Long? = null,

    /**
     * A discount in money rather than percent (v31, 13 Oct 2026): "Rs 50 off".
     * When set it is the discount and [discountPercent] is ignored, so an
     * invoice carries one kind or the other, never both. Never more than the
     * item subtotal. Null on every invoice made before v31.
     */
    val discountAmount: Double? = null,

    /**
     * This row's identity across copies of the book (schema 36): a random id
     * given once, kept by every backup and restore, the same on the phone and
     * the computer for a row that came from one copy. What a restore compares
     * to say what would be lost, and what a merge matches rows by. Null only
     * for a moment on a row restored from an old file; restoreAll fills it.
     */
    val uid: String? = Uid.next(),

    /**
     * Which document this row is (schema 40): one of [DocKind.saved]. Every
     * row written before is [DocKind.INVOICE]. Decides the number's series
     * (Q-, PI-, SO-, DC-, INV-), the heading on paper, and whether prices are
     * printed at all (a challan's are not).
     */
    @ColumnInfo(defaultValue = "INVOICE") val kind: String = DocKind.INVOICE,

    /**
     * Where the document stands (schema 40): [DocStatus.OPEN] until the
     * customer agrees ([DocStatus.ACCEPTED]), it is stepped on
     * ([DocStatus.CONVERTED]) or dropped ([DocStatus.CANCELLED]). Changed only
     * in the DAO, from the state that allows it (lesson 52); a converted or
     * cancelled document is never edited again.
     */
    @ColumnInfo(defaultValue = "OPEN") val status: String = DocStatus.OPEN,

    /**
     * The document this one was made from by [KhataDao.convertDocument]
     * (schema 40) — the quotation behind a sales order, the challan behind an
     * invoice — or null for one started from scratch. A plain row id like
     * [sourceEntryId], not a foreign key: the source stays on record, marked
     * converted, and binning it must not touch a document already handed over.
     * Travels as a uid in live sync and is re-pointed on a merge.
     */
    val sourceDocId: Long? = null
)

/**
 * One priced line on an invoice.
 *
 * Free text, the same as a bill's [BillItem.productName] — an invoice line is
 * whatever the owner is selling today, not necessarily a [Product] this shop
 * tracks stock for. No expiry and no link to stock: those exist to
 * protect purchased-in stock against an Insecticide Act inspection, which is
 * not what a customer-facing price document is for. A batch number may be
 * written on it ([batchNumber], schema 47); it moves no stock.
 */
@Entity(
    tableName = "invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = Invoice::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("invoiceId"), Index("uid")]
)
data class InvoiceItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val itemName: String,
    val quantity: Double,
    val unit: String? = null,
    val rate: Double,
    val isDeleted: Boolean = false,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next(),
    /** The batch, as printed on the pack (schema 47). Null: none was written, and the paper says nothing of it. */
    val batchNumber: String? = null
)

/**
 * Line total. An extension, not a column — same reasoning as
 * [BillItem.lineTotal]: Room would otherwise try to map it as one.
 */
val InvoiceItem.lineTotal: Double
    // To the shop's coin, in decimals: the figure the paper prints for the line, a ticket's and a bill's own rule (BC-3057).
    get() = if (quantity.isFinite() && rate.isFinite()) LineMath.lineTotal(quantity, rate) ?: 0.0 else quantity * rate

/**
 * Subtotal, discount, tax, additional charge, and the final figure — one
 * place, so the PDF, the list screens (through [InvoiceWithLines], BC-1310) and the plain-text view
 * all agree on what "the total" means. Discount applies to the item subtotal;
 * tax applies after discount; the additional charge (freight, labour) is
 * added last, after tax, the ordinary invoicing convention for a charge
 * that is not itself part of what was sold.
 *
 * [received] and [balanceDue] are about payment, not pricing — kept in the
 * same place anyway because a template showing one total figure needs both
 * halves computed the same consistent way, not derived separately by
 * whichever screen happens to need it.
 */
data class InvoiceTotals(
    val subtotal: Double,
    val discountAmount: Double,
    val taxAmount: Double,
    val additionalCharge: Double,
    val grandTotal: Double,
    val received: Double,
    val balanceDue: Double
)

object InvoiceMath {
    fun totals(
        items: List<InvoiceItem>,
        discountPercent: Double?,
        taxPercent: Double?,
        additionalChargeAmount: Double? = null,
        receivedAmount: Double? = null,
        discountAmount: Double? = null
    ): InvoiceTotals {
        // L68 (8 Nov 2026 review): each step to the shop's smallest coin, so the parts add up to the total and a
        // balance due never reads -0.01 (84.25 + 18% = 15.17 tax, 99.42 total).
        val subtotal = subtotalOf(items)
        val discountAmount = if (discountAmount != null) {
            LineMath.round(discountAmount).coerceIn(0.0, subtotal.coerceAtLeast(0.0))
        } else {
            // A percentage past 100 or below 0 cannot make a negative total (M131 / L131).
            discountPercent?.takeIf { it != 0.0 }?.let { Money.percentOf(subtotal, it).coerceIn(0.0, subtotal.coerceAtLeast(0.0)) } ?: 0.0
        }
        val afterDiscount = LineMath.round(subtotal - discountAmount)
        val taxAmount = taxPercent?.takeIf { it != 0.0 }?.let { Money.percentOf(afterDiscount, it) } ?: 0.0
        val charge = LineMath.round(additionalChargeAmount ?: 0.0)
        val grandTotal = LineMath.round(afterDiscount + taxAmount + charge)
        val received = LineMath.round(receivedAmount ?: 0.0)
        return InvoiceTotals(
            subtotal, discountAmount, taxAmount, charge, grandTotal,
            received, LineMath.round(grandTotal - received)
        )
    }

    /**
     * The lines' sum (BC-1310, 15 Dec 2026, batch F2). Each line is added as the figure it prints as, to the coin (BC-3057: two lines of
     * 1.5 x 33.33 print 50.00 each and came to 99.99), so the printed lines make the printed sum, and the sum does not hang on the order the lines are read in: the editor holds them as typed, the paper reads them by id and
     * the list reads them through a relation in no promised order, and a binary sum of the same lines in two orders can fall either side of a
     * half coin. Invented: 2.5 kg at 10.01 (25.025) and 1 at 0.10 are 25.13 in any order.
     */
    fun subtotalOf(items: List<InvoiceItem>): Double {
        val totals = items.map { it.lineTotal }
        if (totals.any { !it.isFinite() }) return LineMath.round(totals.sum())
        return totals.fold(java.math.BigDecimal.ZERO) { sum, t -> sum.add(java.math.BigDecimal.valueOf(t)) }
            .setScale(LineMath.scale(), java.math.RoundingMode.HALF_UP).toDouble()
    }
}

/** This invoice's totals over [items], with every pricing field it carries. */
fun Invoice.totals(items: List<InvoiceItem>): InvoiceTotals = InvoiceMath.totals(
    items, discountPercent, taxPercent, additionalChargeAmount, receivedAmount, discountAmount
)

// Invoice.discountLabel() formats with the app's Format, so it lives in the
// app (data/InvoiceLabels.kt), KMP Phase 3.

/**
 * A document and every line it ever had, as the list screens read it (BC-1310, 15 Dec 2026, batch F2): the row's total is made from the live lines
 * by [InvoiceMath], the editor's and the PDF's own rule, never by a second copy of the arithmetic in SQL. A relation cannot be filtered, so
 * the binned lines of earlier edits come too; [summary] keeps the live ones, as [KhataDao.invoiceItems] does.
 */
data class InvoiceWithLines(
    @Embedded val invoice: Invoice,
    @Relation(parentColumn = "id", entityColumn = "invoiceId")
    val items: List<InvoiceItem>
) {
    /** The list's row: the live lines counted and the total on paper. A function, not a property, so Room never takes it for a column. */
    fun summary(): InvoiceSummary {
        val live = items.filter { !it.isDeleted }
        return InvoiceSummary(
            invoice.id, invoice.invoiceNumber, invoice.customerName, invoice.invoiceDate, live.size,
            invoice.totals(live).grandTotal, invoice.kind, invoice.status
        )
    }
}

/** An invoice with enough of its items rolled up to show in a list without loading them all. */
data class InvoiceSummary(
    val id: Long,
    val invoiceNumber: String,
    val customerName: String,
    val invoiceDate: Long,
    val itemCount: Int,
    val grandTotal: Double,
    /** Which document and where it stands (schema 40) — the list says "Quotation · Accepted", not only a number. */
    val kind: String = DocKind.INVOICE,
    val status: String = DocStatus.OPEN
) {
    /**
     * Whether this row is an invoice made: an invoice that was not cancelled (BC-1311, 15 Dec 2026, batch F2). A quotation, an order or a challan
     * is not a sale, and a cancelled invoice was never one: every count and total of invoices made reads this one rule (the assistant's
     * invoices, activity and last-invoice cards, the computer's 'this month' money). The list itself still shows a cancelled one, marked so.
     */
    fun isInvoiceMade(): Boolean = kind == DocKind.INVOICE && status != DocStatus.CANCELLED

    companion object {
        /**
         * The money of [rows], each total as the list shows it (InvoiceMath's, BC-1310), added as decimals so the order the rows are
         * read in cannot move a paisa. Read by the computer's Documents page and the assistant's invoices card alike.
         */
        fun moneyOf(rows: List<InvoiceSummary>): Double =
            rows.fold(java.math.BigDecimal.ZERO) { s, r -> s.add(java.math.BigDecimal.valueOf(r.grandTotal)) }.toDouble()

        /**
         * This month's invoice money (D15-19, BC-1302, 16 Dec 2026): the invoices made ([isInvoiceMade]) dated in this month so far
         * ([MonthWindow.thisMonth], the month start up to now). An invoice post-dated past now, this month or the next, is in no month's
         * figure until its day; the assistant's invoices card for this month reads the same rows.
         */
        fun monthMoney(rows: List<InvoiceSummary>, now: Long = System.currentTimeMillis(), tz: java.util.TimeZone = java.util.TimeZone.getDefault()): Double =
            moneyOf(rows.filter { it.isInvoiceMade() && MonthWindow.inThisMonth(it.invoiceDate, now, tz) })
    }
}

/**
 * The one place an invoice number is built, the same shape as [EntryNumber].
 * A separate sequence from receipt numbers on purpose: an invoice is not a
 * khata entry, and the two should never look like the same series to a
 * customer holding both kinds of paper.
 */
object InvoiceNumber {
    /** The next invoice number — [DocKind.INVOICE]'s series, as every caller before schema 40 asked for it. */
    fun next(existingCount: Int): String = next(DocKind.INVOICE, existingCount)

    /**
     * The next number in [kind]'s own series (schema 40): its prefix
     * ([DocKind.prefix]), six digits, and this device's letter while the book
     * syncs ([NumberMark]) — Q-000001, SO-000013-B. A quotation and an
     * invoice never share a number: a customer holding both sees two series.
     */
    fun next(kind: String, existingCount: Int): String =
        DocKind.prefix(kind) + "%06d".format(Digits.FIGURES, existingCount + 1) + NumberMark.suffix()
}
