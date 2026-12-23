package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.ui.dot
import com.innovation313.roshankhata.ui.dotted
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/** A day's khata entry with its party and how the money moved (the day book's khata rows). */
data class DayBookEntry(
    val id: Long,
    val partyName: String,
    val isCustomer: Boolean,
    val amount: Double,
    val isGiven: Boolean,
    val note: String?,
    val entryNumber: String,
    val timestamp: Long,
    val paymentMethod: String?,
    val isQarzeHasna: Boolean,
    /** [EntryKind] (schema 45): an opening balance brought in that day is said as one, not as a sale. */
    val entryKind: String = EntryKind.NORMAL
)

/** A supplier bill paid in cash on delivery, with no khata entry of its own: money out of the drawer that day. */
data class DayBookBill(val id: Long, val billNumber: String?, val totalAmount: Double, val createdAt: Long, val partyName: String)

/** A staff payment (an advance or a salary) with the person's name. */
data class DayBookStaffPay(val id: Long, val staffName: String, val amount: Double, val kind: Int, val timestamp: Long, val note: String?)

/**
 * The day book (3 Nov 2026, the competitor study: the day report had the day's totals and no entries): every
 * money movement of one day in the order it happened — the khata's entries, the cashbook's rows (a walk-in's
 * ticket is one: its payments are cashbook income), the bills paid in cash on delivery and the staff paid — read
 * from the same rows as the day report (ZReport) and Close the day, so a line here and a figure there never
 * disagree. Nothing is summed here that the day report does not already say.
 */
object DayBook {

    enum class Kind { GAVE, GOT, CASH_IN, CASH_OUT, BILL_PAID, STAFF_PAID }

    data class Row(
        val at: Long,
        val kind: Kind,
        /** Who: the party, the cashbook's category, the supplier, the staff member. */
        val who: String,
        /** The way of paying, when the row says one (a key of [PaymentMethod]). */
        val method: String?,
        val amount: Double,
        /** Its number or note, when it has one. */
        val detail: String?,
        /** A khata entry's Qarz-e-Hasna mark. */
        val loan: Boolean = false,
        /** A khata entry that is an opening balance ([EntryKind.OPENING], schema 45): owed from before, not moved today. */
        val opening: Boolean = false,
        /** A staff payment's kind ([Payroll.ADVANCE] / [Payroll.SALARY]). */
        val staffKind: Int = 0,
        /** The row it was read from (an entry's, a cashbook row's, a bill's or a payment's id): with [kind], its key. */
        val ref: Long = 0,
        /**
         * A khata row's party is a customer (13 Nov 2026, Hudhud's "money in"): a supplier's "I got" is goods that came
         * on credit, not money. A row marked when his type was changed is read by its mark (BC-2900, BC-2904). True for
         * every row that is not a khata entry.
         */
        val customer: Boolean = true
    ) {
        /** Money that came to the shop: a khata "I got" or cashbook income. */
        val isIn: Boolean get() = kind == Kind.GOT || kind == Kind.CASH_IN
    }

    suspend fun rows(dao: KhataDao, from: Long, to: Long): List<Row> {
        val out = ArrayList<Row>()
        dao.dayBookEntries(from, to).forEach { e ->
            out += Row(e.timestamp, if (e.isGiven) Kind.GAVE else Kind.GOT, e.partyName, e.paymentMethod, e.amount,
                listOfNotNull(e.entryNumber.takeIf { it.isNotBlank() }, e.note?.takeIf { it.isNotBlank() }).dotted().ifEmpty { null },
                loan = e.isQarzeHasna, opening = e.entryKind == EntryKind.OPENING, ref = e.id, customer = EntryKind.asCustomer(e.entryKind, e.isCustomer))
        }
        dao.cashbookRowsBetween(from, to).forEach { c ->
            out += Row(c.timestamp, if (c.isIncome) Kind.CASH_IN else Kind.CASH_OUT, c.category, c.paymentMethod, c.amount,
                listOfNotNull(c.paymentRef?.takeIf { it.isNotBlank() }, c.note?.takeIf { it.isNotBlank() }).dotted().ifEmpty { null }, ref = c.id)
        }
        dao.cashBillsBetween(from, to).forEach { b ->
            out += Row(b.createdAt, Kind.BILL_PAID, b.partyName, PaymentMethod.CASH, b.totalAmount, b.billNumber?.takeIf { it.isNotBlank() }, ref = b.id)
        }
        dao.staffPaymentsBetween(from, to).forEach { s ->
            out += Row(s.timestamp, Kind.STAFF_PAID, s.staffName, PaymentMethod.CASH, s.amount, s.note?.takeIf { it.isNotBlank() }, staffKind = s.kind, ref = s.id)
        }
        return out.sortedBy { it.at }
    }

    /**
     * The day as a message (8 Nov 2026, the owner's WhatsApp photo): the shop and the date as a heading, the report in
     * its three blocks, one figure a line, then each entry short — "10:01 PM · who · what · amount". [bold] marks the
     * headings with WhatsApp's asterisks; the receipt printer gets them plain.
     */
    fun shareText(
        words: Words, shop: String, date: String, report: ZReport?, rows: List<Row>,
        money: (Double) -> String, time: (Long) -> String, entriesHeading: String, bold: Boolean
    ): String {
        fun b(t: String) = if (bold) "*$t*" else t
        val out = StringBuilder()
        if (shop.isNotBlank()) out.append(b(shop)).append('\n')
        out.append(b(words.text(W.z_title) dot date))
        report?.let { r ->
            r.sections(words, money, time).forEach { sec ->
                out.append("\n\n").append(b(sec.title))
                sec.rows.forEach { (k, v) ->
                    out.append('\n')
                    if (k.startsWith("  ")) out.append("  \u2022 ").append(k.trim()) else out.append(k)
                    out.append(": ").append(v)
                }
            }
            if (r.counted == null) out.append("\n\n").append(words.text(W.z_no_close))
        }
        out.append("\n\n").append(b(entriesHeading))
        rows.forEach { r ->
            out.append('\n').append(listOfNotNull(time(r.at), whoText(words, r).takeIf { it.isNotBlank() }, kindText(words, r), money(r.amount))
                .dotted())
        }
        return out.toString()
    }

    /** The row's kind in the owner's words, its way of paying beside it: "I Got · Cash". */
    fun kindText(words: Words, r: Row): String {
        val kind = when (r.kind) {
            Kind.GAVE -> words.text(W.i_gave)
            Kind.GOT -> words.text(W.i_got)
            Kind.CASH_IN -> words.text(W.cash_in)
            Kind.CASH_OUT -> words.text(W.cash_out)
            Kind.BILL_PAID -> words.text(W.bill_paid_cash)
            Kind.STAFF_PAID -> words.text(if (r.staffKind == Payroll.ADVANCE) W.staff_advance else W.staff_salary)
        }
        return listOfNotNull(
            kind,
            if (r.loan) words.text(W.pdf_stmt_qarze_hasna) else null,
            if (r.opening) words.text(W.pdf_stmt_opening) else null,
            // A bill or a staff payment is cash by its own rule: the way is not said twice.
            r.method?.takeIf { r.kind != Kind.BILL_PAID && r.kind != Kind.STAFF_PAID }?.let { PaymentMethod.label(words, it) }
        ).dotted()
    }

    /** Who, in the owner's words: the counter's own cashbook categories in his language, the rest as written. */
    fun whoText(words: Words, r: Row): String = when {
        r.kind == Kind.CASH_IN || r.kind == Kind.CASH_OUT -> when (r.who) {
            CashCategory.SALE -> words.text(W.cash_category_sale)
            CashCategory.RETURN -> words.text(W.cash_category_return)
            else -> r.who
        }
        else -> r.who
    }
}
