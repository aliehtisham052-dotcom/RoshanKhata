package com.innovation313.roshankhata.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A counter sale (POS Phase 1, 21 Oct 2026, schema 32): one ticket rung up
 * at the counter — its lines, how it was paid, and what it posted.
 *
 * WHAT IT IS NOT. It is not a new ledger. The money still lives where it
 * always has: a customer's sale is a khata "I gave" entry with its goods
 * lines, each payment an "I got" against it (cash, bank, cheque, online),
 * and a walk-in's payments are cashbook income. The sale row is the DOCUMENT
 * that tied those writes together — the number printed on the receipt, the
 * figures as they stood that moment, and the ids of every row it posted, so
 * a void or a return can find and reverse exactly those rows and no others.
 *
 * IMMUTABLE ONCE POSTED. A posted sale is never edited: a wrong one is
 * voided ([SaleStatus.VOID], reason required, every posted row binned) and
 * rung again. The figures here are therefore a snapshot by design — a product's
 * price changing tomorrow, or a line's product being renamed, does not reach
 * back into a receipt already in a customer's hand.
 *
 * STOCK. For a customer's sale the goods lines are copied onto the khata
 * entry (entry_items), which the stock sums already read. For a walk-in sale
 * there is no khata entry, so [KhataDao.walkInSoldPerProductUnit] counts
 * sale_items of walk-in sales. Never both — SaleStockTest holds it.
 *
 * [grandTotal] is what the customer owes for this ticket; [paidTotal] what was
 * handed over now; the difference went to the customer's khata (and is zero,
 * always, for a walk-in — [SaleMath.check] refuses anything else).
 */
@Entity(
    tableName = "sales",
    indices = [Index("partyId"), Index("timestamp"), Index("status"), Index("uid"), Index("heldUid")]
)
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    /** Set by [KhataDao.postSale] itself ("S-000123"); the value passed in is ignored. */
    val saleNumber: String = "",

    /** Null = a walk-in with no account. No foreign key: a sale outlives a binned customer. */
    val partyId: Long? = null,

    /** The customer's name as it stood when the receipt was printed. */
    val customerName: String? = null,

    val timestamp: Long = System.currentTimeMillis(),

    /** Σ line totals before any discount. */
    val subtotal: Double,

    /** Bill-level discount in money (line discounts are inside the lines). */
    val discountAmount: Double = 0.0,

    /** Tax on (subtotal − discount), as a rate and as the money it came to. */
    val taxPercent: Double? = null,
    val taxAmount: Double = 0.0,

    /** The few paise added or dropped so the ticket ends on a whole figure. */
    val roundOff: Double = 0.0,

    val grandTotal: Double,

    /** Σ payments taken now. */
    val paidTotal: Double,

    /** One of [SaleStatus]. */
    val status: String = SaleStatus.DONE,

    val note: String? = null,

    /** The khata "I gave" entry this sale posted (customer sales only). */
    val ledgerEntryId: Long? = null,

    /** The printed invoice made from this sale, if the owner asked for one. */
    val invoiceId: Long? = null,

    /** Who rang it up (free text, as [LedgerEntry.createdBy]). */
    val createdBy: String? = null,

    /** Why and when it was voided; null while it stands. */
    val voidReason: String? = null,
    val voidedAt: Long? = null,

    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,

    /**
     * This row's identity across copies of the book (schema 36): a random id
     * given once, kept by every backup and restore, the same on the phone and
     * the computer for a row that came from one copy. What a restore compares
     * to say what would be lost, and what a merge matches rows by. Null only
     * for a moment on a row restored from an old file; restoreAll fills it.
     */
    val uid: String? = Uid.next(),

    /**
     * The held ticket this one came from (schema 46, 17 Nov 2026, the audit's L002): the uid of the first held row of its
     * line — a ticket parked, resumed and parked again keeps the first one's — so every device knows one held ticket by
     * one name. Set only by [KhataDao.postSale] and [KhataDao.holdSale]; null on a ticket rung up fresh, on a parked
     * ticket that was never resumed, and on every sale written before. A held uid already on a done sale is a ticket
     * already rung up ([CounterRefused.Why.HELD_GONE]); two done sales with one are a conflict for the owner.
     */
    val heldUid: String? = null,

    /** Who sold it, for his commission (schema 47): a row of staff, whoever stood at the till ([createdBy]). Null = nobody's. */
    val soldBy: Long? = null,
    /** His commission's percent on the day of the sale ([Commission]): changing it later moves no month already paid. */
    val commissionPercent: Double? = null,

    // ---- A job card (schema 47, [JobCard]): work taken in — a phone to mend, a suit to stitch. It is a held ticket
    // with a [jobState]: its lines are the parts and the labour, nothing of stock or money moves until its bill is rung
    // up from it as from any held ticket. All null on every other sale, the bill itself among them.
    val jobState: String? = null,
    /** What was handed over: "Samsung A15, black". */
    val jobItem: String? = null,
    /** What is wrong with it, or the work asked for. */
    val jobFault: String? = null,
    val jobPhone: String? = null,
    /** The day it was promised for, as a plain date ([DayNumber]: 20270115), the same day in every time zone. */
    val jobDue: Int? = null,
    /** The advance taken for it: a khata "I got" of the customer, the only place that money is written. */
    val jobAdvanceId: Long? = null
) {
    /** What went to the customer's account. Zero for a walk-in by construction. */
    val creditAmount: Double get() = LineMath.round(grandTotal - paidTotal)
}

/**
 * Stored as keys, never as the translated word (the same rule as
 * [PaymentMethod]): a ticket's state must read the same in every language.
 */
object SaleStatus {
    /** Posted: stock moved, money written. */
    const val DONE = "done"
    /** Parked at the counter — nothing posted yet; the next customer is served meanwhile. */
    const val HELD = "held"
    /** Cancelled after posting; every row it wrote is in the bin. */
    const val VOID = "void"
}

/**
 * One line of a sale. Free text plus an optional product, as a goods line is
 * everywhere else; [rate] and [discount] are per the moment of the sale.
 */
@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = Sale::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("saleId"), Index("productId"), Index("billItemId"), Index("uid")]
)
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    /** Where this line sits on the ticket, from 0 — the order it was rung. */
    val lineNo: Int = 0,
    val productId: Long? = null,
    val itemName: String,
    val quantity: Double,
    val unit: String? = null,
    /** Per [unit], before [discount]. */
    val rate: Double,
    /** Money off this line, not a percent. */
    val discount: Double = 0.0,
    /** The batch it came out of, where known (carries the expiry with it). */
    val billItemId: Long? = null,
    /**
     * What this unit cost the shop when it was rung up, where the book knew
     * it (the product's cost price, else its last purchase rate). A snapshot:
     * the profit on this ticket is fixed the day it was made.
     */
    val costRate: Double? = null,
    val isDeleted: Boolean = false,

    /**
     * The tax on this line (schema 36): its rate in percent, the money it came
     * to, and whether the line's price already held it. A line with no rate
     * carries no tax of its own (the ticket's own tax % may still apply).
     * Fixed at the sale, never recalculated.
     */
    val taxRate: Double? = null,
    val taxAmount: Double? = null,
    val taxIncluded: Boolean? = null,
    /** The numbers of the pieces sold on this line — IMEI, serial, chassis — one to a line of text (schema 47, [Serials]). */
    val serials: String? = null,
    /** The last day of their warranty, as a plain date ([DayNumber]); null = none was given. */
    val warrantyTill: Int? = null,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next()
) {
    /** quantity × rate − discount, to the paisa. */
    val lineTotal: Double get() = SaleMath.lineTotal(quantity, rate, discount)
}

/**
 * One payment on a sale. A ticket may carry several — 10,000 in cash and the
 * rest on the account, or cash and a bank transfer — each posted as its own
 * row in the khata or cashbook, remembered here by id.
 */
@Entity(
    tableName = "sale_payments",
    foreignKeys = [
        ForeignKey(
            entity = Sale::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("saleId"), Index("uid")]
)
data class SalePayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    /** One of [PaymentMethod]'s keys. */
    val method: String,
    val amount: Double,
    /** A transaction id, cheque number, last digits — whatever the owner noted. */
    val reference: String? = null,
    /** The khata "I got" row this became (customer sales). */
    val ledgerEntryId: Long? = null,
    /** The cashbook row this became (walk-in sales). */
    val cashEntryId: Long? = null,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next()
)

/** A sale with its lines and payments, as a screen or a receipt needs it. */
data class SaleWithLines(
    val sale: Sale,
    val items: List<SaleItem>,
    val payments: List<SalePayment>
)

/** A sale as the list shows it. */
data class SaleSummary(
    val id: Long,
    val saleNumber: String,
    val customerName: String?,
    val timestamp: Long,
    val grandTotal: Double,
    val paidTotal: Double,
    val status: String,
    val itemCount: Int
)

/**
 * The arithmetic of a ticket, in one place and tested, so the counter, the
 * receipt, the khata entry and the report never disagree on what a sale came to.
 *
 * Money is rounded to the paisa at every step with HALF_UP, as [LineMath]
 * does; the only unrounded figure is the rate itself.
 */
object SaleMath {

    fun lineTotal(quantity: Double, rate: Double, discount: Double = 0.0): Double =
        BigDecimal.valueOf(quantity).multiply(BigDecimal.valueOf(rate))
            .subtract(BigDecimal.valueOf(discount))
            .setScale(LineMath.scale(), RoundingMode.HALF_UP).toDouble()

    data class Totals(
        val subtotal: Double,
        val discount: Double,
        val taxable: Double,
        /** Tax added on top of the prices (the ticket's tax %, and lines whose prices do not hold their tax). */
        val tax: Double,
        val roundOff: Double,
        val grandTotal: Double,
        /** Tax already inside prices that hold it (schema 36): part of [taxable], shown, never added again. */
        val taxIncluded: Double = 0.0
    )

    /**
     * Subtotal → bill discount → tax → round-off → grand total.
     *
     * [discount] is capped at the subtotal (a ticket cannot come to less than
     * nothing) and never below zero. [roundToWhole] drops or adds the paise
     * so the customer is asked for a whole figure, as counters do; the
     * difference is kept as [Totals.roundOff] so the books still add up.
     */
    fun totals(
        lines: List<SaleItem>,
        discount: Double = 0.0,
        taxPercent: Double? = null,
        roundToWhole: Boolean = false
    ): Totals {
        val live = lines.filter { !it.isDeleted }
        val subtotal = LineMath.round(live.sumOf { it.lineTotal })
        val disc = LineMath.round(discount.coerceIn(0.0, subtotal.coerceAtLeast(0.0)))
        val taxable = LineMath.round(subtotal - disc)
        val ownRates = live.any { (it.taxRate ?: 0.0) > 0.0 }
        val (tax, included) = if (!ownRates) {
            // The ticket's tax % on the whole, as it always was.
            (taxPercent?.takeIf { it > 0.0 }?.let { Money.percentOf(taxable, it) } ?: 0.0) to 0.0
        } else {
            val taxes = lineTaxes(live, disc, taxPercent)
            var added = 0.0
            var inside = 0.0
            live.forEachIndexed { i, l -> if (l.taxIncluded == true && (l.taxRate ?: 0.0) > 0.0) inside += taxes[i] else added += taxes[i] }
            LineMath.round(added) to LineMath.round(inside)
        }
        val exact = LineMath.round(taxable + tax)
        // Half up, as counters round (22 Oct 2026, the review: Math.rint rounds half to even — 100.50 to 100, 101.50 to 102).
        val grand = if (roundToWhole) java.math.BigDecimal.valueOf(exact).setScale(0, java.math.RoundingMode.HALF_UP).toDouble() else exact
        return Totals(subtotal, disc, taxable, tax, LineMath.round(grand - exact), LineMath.round(grand), included)
    }

    /**
     * Each live line's tax (schema 36), in line order: the bill discount is
     * shared over the lines by their worth first. A line with its own rate:
     * inside its price when [SaleItem.taxIncluded] (r / (100 + r) of it), else
     * on top (r / 100). A line without one takes the ticket's [taxPercent], on
     * top. Rounded to the paisa line by line.
     */
    fun lineTaxes(lines: List<SaleItem>, discount: Double, taxPercent: Double?): List<Double> {
        val live = lines.filter { !it.isDeleted }
        val subtotal = LineMath.round(live.sumOf { it.lineTotal })
        if (subtotal <= 0.0) return live.map { 0.0 }
        val kept = BigDecimal.valueOf(subtotal).subtract(BigDecimal.valueOf(discount.coerceIn(0.0, subtotal)))
        // Line x what the discount left / subtotal x rate / 100 (or / (100 + rate) inside a price), multiplied out in decimals and
        // divided once (BC-2791): 850 of a 1,200 ticket less 10 at 18% is 151.725, and by way of a binary share it lost its half coin.
        fun tax(l: SaleItem, rate: Double, over: BigDecimal): Double = BigDecimal.valueOf(l.lineTotal).multiply(kept).multiply(BigDecimal.valueOf(rate))
            .divide(BigDecimal.valueOf(subtotal).multiply(over), LineMath.scale(), RoundingMode.HALF_UP).toDouble()
        val hundred = BigDecimal(100)
        return live.map { l ->
            val r = l.taxRate?.takeIf { it > 0.0 }
            when {
                r != null && l.taxIncluded == true -> tax(l, r, hundred.add(BigDecimal.valueOf(r)))
                r != null -> tax(l, r, hundred)
                taxPercent != null && taxPercent > 0.0 -> tax(l, taxPercent, hundred)
                else -> 0.0
            }
        }
    }

    /**
     * The most one line may carry (23 Oct 2026, the review): a barcode scanned
     * into a focused quantity box typed a 13-digit quantity that passed every
     * check onto a customer's account. No shop sells a million of anything on
     * one line, nor at a thousand million a unit (a rial is a thousandth of a dollar: 150,000,000 is an ordinary rate); past these it is a slip.
     */
    const val MAX_QTY = 1_000_000.0
    const val MAX_RATE = 1_000_000_000.0

    /** Why a ticket cannot be posted; the screen words each one. */
    enum class Problem {
        NO_LINES, BAD_QUANTITY, BAD_RATE, BAD_DISCOUNT, BAD_PAYMENT, BAD_METHOD,
        OVERPAID, WALK_IN_UNPAID, EMPTY_NAME,
        /** The counter's own (21 Oct 2026): a figure typed that is not one, caught before it counts as nothing. */
        RATE_MISSING, UNREADABLE_DISCOUNT, BAD_TAX, UNREADABLE_PAYMENT,
        /** More numbers than pieces on a line, or one number twice on the ticket ([Serials], schema 47). */
        SERIALS_OVER, SERIAL_TWICE,
        /** A warranty typed that is not 1 to 600 months: it was dropped without a word (BC-3843). */
        BAD_WARRANTY
    }

    /** Why a posted ticket may not be voided (21 Oct 2026); null from [KhataDao.voidRefusal] when it may. */
    enum class VoidRefusal {
        /** Not a posted ticket (held, already void, binned). */
        NOT_DONE,
        /** Goods from it have come back: voiding would give them back twice. */
        HAS_RETURNS,
        /** Its day has been closed: the closed day's figures stay as counted; a return is dated today. */
        DAY_CLOSED,
        /**
         * The shift it was rung up in has been closed (23 Oct 2026, the review): its cash was counted
         * in that drawer, and a void now would take it out of today's with neither shift saying so.
         * A return, dated now, is counted in the drawer that hands the money back.
         */
        SHIFT_CLOSED
    }

    /**
     * A ticket refused for one of the counter's own checks, carrying the
     * problem so a screen can say it in words (23 Oct 2026, the review: the
     * English message reached an Urdu till). The message stays as it was.
     */
    class Refused(val problem: Problem) : IllegalArgumentException("sale refused: $problem")

    /**
     * Every check a sale must pass before anything is written. Returns the
     * first problem found, or null when the ticket is sound. The DAO runs this
     * again inside the transaction — the screen's check is a courtesy, the
     * DAO's is the guarantee.
     */
    /** Half the shop's smallest coin: 0.005 for Rs, 0.0005 for KWD (m74); it was 0.005 for every currency. */
    private val tolerance: Double get() = 0.5 / Math.pow(10.0, Currency.decimals().toDouble())

    fun check(
        lines: List<SaleItem>,
        payments: List<SalePayment>,
        grandTotal: Double,
        hasParty: Boolean
    ): Problem? {
        val live = lines.filter { !it.isDeleted }
        if (live.isEmpty()) return Problem.NO_LINES
        for (l in live) {
            if (l.itemName.isBlank()) return Problem.EMPTY_NAME
            if (!l.quantity.isFinite() || l.quantity <= 0.0 || l.quantity > MAX_QTY) return Problem.BAD_QUANTITY
            if (!l.rate.isFinite() || l.rate < 0.0 || l.rate > MAX_RATE) return Problem.BAD_RATE
            if (l.discount < 0.0 || l.discount > l.quantity * l.rate + tolerance) return Problem.BAD_DISCOUNT
        }
        for (p in payments) {
            if (p.amount <= 0.0 || p.amount.isNaN()) return Problem.BAD_PAYMENT
            if (p.method !in PaymentMethod.ALL) return Problem.BAD_METHOD
        }
        val paid = LineMath.round(payments.sumOf { it.amount })
        if (paid > grandTotal + tolerance) return Problem.OVERPAID
        if (!hasParty && paid < grandTotal - tolerance) return Problem.WALK_IN_UNPAID
        return null
    }

    /** Σ payments, to the paisa. */
    fun paid(payments: List<SalePayment>): Double = LineMath.round(payments.sumOf { it.amount })

    /** The profit this ticket made, where every line's cost is known; null otherwise. */
    fun profit(items: List<SaleItem>, totals: Totals): Double? {
        var cost = BigDecimal.ZERO
        for (i in items.filter { !it.isDeleted }) {
            val c = i.costRate ?: return null
            cost = cost.add(BigDecimal.valueOf(c).multiply(BigDecimal.valueOf(i.quantity)))
        }
        // Tax inside the prices is the government's, not the shop's; the ticket's rounding is the shop's (BC-2902).
        return LineMath.round(totals.taxable - totals.taxIncluded + totals.roundOff - cost.toDouble())
    }
}

/**
 * The one place a sale number is built — its own series, apart from receipts
 * (RK-) and invoices (INV-): a counter ticket is neither.
 */
object SaleNumber {
    const val PREFIX = "S-"
    fun next(highest: Int): String = PREFIX + "%06d".format(Digits.FIGURES, highest + 1) + NumberMark.suffix()
}

/**
 * A counter write the data layer refused, with the reason a screen can put
 * into the till's own language (23 Oct 2026, the review: "sale refused: the
 * customer is in the recycle bin" reached an Urdu counter in English, and a
 * failed sale said "The backup could not be created"). The message stays
 * English for the log; screens word [why] ([com.innovation313.roshankhata.screens.counterFailWord]).
 */
class CounterRefused(val why: Why, message: String) : IllegalArgumentException(message) {
    enum class Why {
        /** The ticket's (or the return's) customer is in the recycle bin. */
        CUSTOMER_BINNED,
        /** The held ticket was rung up or dropped already (on this counter or another). */
        HELD_GONE,
        /** The ticket is no longer a posted one (voided, binned) — a return against it is refused. */
        NOT_POSTED,
        /** The return's customer or lines are not the ticket's own. */
        NOT_THIS_TICKET,
        /** The signed-in user may not do this, and nobody allowed it ([Access.can]). */
        NOT_ALLOWED
    }
}

/**
 * Who did what (POS Phase 1; the full screen is Phase 5). Every write a
 * shopkeeper would want to answer for later — a sale, a void, a discount
 * past the usual, a restore — leaves one row here. Append-only: nothing
 * updates or deletes a row short of a restore replacing the whole book.
 */
@Entity(tableName = "audit_log", indices = [Index("timestamp"), Index(value = ["refTable", "refId"])])
data class AuditLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    /** Who, as the app knew it (null until staff logins exist). */
    val user: String? = null,
    /** One of [AuditAction]. */
    val action: String,
    /** Which table and row it concerns ("sales", 12). */
    val refTable: String? = null,
    val refId: Long? = null,
    /** A short, language-free note: "S-000123 12,450.00". */
    val detail: String? = null,

    /**
     * The chain (schema 36): SHA-256 of the previous row's hash and this
     * row's own fields. An edited or removed row breaks every hash after it,
     * which [AuditChain.verify] finds. It shows tampering; it does not stop a
     * determined rewrite of the whole file, and says so.
     */
    val hash: String? = null
)

/** How many rows of one action the log holds over a span ([KhataDao.auditActionCountsBetween], BC-1272). */
data class AuditActionCount(val action: String, val n: Int)

object AuditAction {
    const val SALE_POSTED = "sale_posted"
    const val SALE_VOIDED = "sale_voided"
    const val SALE_HELD = "sale_held"
    const val RETURN_POSTED = "return_posted"
    const val RETURN_VOIDED = "return_voided"
    const val DISCOUNT_OVERRIDE = "discount_override"
    const val MANAGER_OVERRIDE = "manager_override"
    const val PRICE_CHANGED = "price_changed"
    const val SIGN_IN = "sign_in"
    const val RESTORE = "restore"
    const val EXPORT = "export"
    const val STOCK_COUNT = "stock_count"
    const val STOCK_ADJUSTED = "stock_adjusted"
    const val ORDER_RECEIVED = "order_received"
    // The owner's PIN and counter mode (21 Oct 2026, the critical review).
    const val OWNER_PIN_SET = "owner_pin_set"
    /** A book on a counter without an owner PIN took the one the counter keeps (22 Oct 2026, the review). */
    const val OWNER_PIN_ADOPTED = "owner_pin_adopted"
    const val COUNTER_ON = "counter_on"
    const val COUNTER_OFF = "counter_off"
    /** Five wrong PINs in a row: the device waits. */
    const val PIN_WAIT = "pin_wait"
    const val SIGN_OUT = "sign_out"
    const val SHIFT_OPENED = "shift_opened"
    const val SHIFT_CLOSED = "shift_closed"
    const val TRANSFER_OUT = "transfer_out"
    const val TRANSFER_IN = "transfer_in"
    const val BOOK_MERGED = "book_merged"
    // What is already written, changed or removed, and the cashbook (21 Oct 2026, the critical review):
    // until then an edit or a delete left no trace of who did it.
    const val ENTRY_EDITED = "entry_edited"
    const val ENTRY_DELETED = "entry_deleted"
    /** A hand-written khata entry (8 Nov review M44): until then only edits and deletes were written down. */
    const val ENTRY_ADDED = "entry_added"
    /** An entry marked an opening balance, or back to an ordinary one (schema 45): detail "NORMAL>OPENING" ([EntryKind]). */
    const val ENTRY_KIND_CHANGED = "entry_kind_changed"
    const val CASH_ADDED = "cash_added"
    const val CASH_EDITED = "cash_edited"
    const val CASH_DELETED = "cash_deleted"
    const val PARTY_DELETED = "party_deleted"
    /** Customers merged into one (3 Nov 2026 audit, L14): money moved between accounts, with nothing written down. */
    const val PARTY_MERGED = "party_merged"
    /** The last import's people sent back to the bin ([KhataDao.undoImport]); detail how many. */
    const val IMPORT_UNDONE = "import_undone"
    const val PARTY_TYPE_CHANGED = "party_type_changed"
    /** Added from a screen, without a PIN, with who did it (17 Nov 2026, the owner's yes). */
    const val PARTY_ADDED = "party_added"
    const val PRODUCT_ADDED = "product_added"
    /** A product's details changed from its form (22 Dec 2026): refId the product, detail its name (then " . who allowed it"). */
    const val PRODUCT_EDITED = "product_edited"
    /** The tie button ([KhataDao.linkGoodsToProducts], D8, 25 Nov 2026): goods lines tied to products; detail the count (then " . who allowed it"). */
    const val GOODS_LINKED = "goods_linked"
    const val BILL_ADDED = "bill_added"
    const val PLAN_ADDED = "plan_added"
    /** A plan's next payment day changed or cleared; detail the day's millis or nothing. */
    const val PLAN_NEXT_DUE = "plan_next_due"
    /** A plan marked complete, opened again or deleted from a screen (22 Dec 2026, RK-036, RK-129): refId the plan. */
    const val PLAN_CLOSED = "plan_closed"
    const val PLAN_REOPENED = "plan_reopened"
    const val PLAN_DELETED = "plan_deleted"
    /** A cheque typed in (22 Dec 2026, RK-036): refId the cheque, detail its amount. */
    const val CHEQUE_ADDED = "cheque_added"
    /** A party's details changed, and his credit limit (detail the new limit, none when taken off): refId the party (22 Dec 2026). */
    const val PARTY_EDITED = "party_edited"
    const val CREDIT_LIMIT = "credit_limit"
    /** Staff: added, changed, taken off the list, paid, a payment deleted (22 Dec 2026, H4-20): refId the row, never a PIN. */
    const val STAFF_ADDED = "staff_added"
    const val STAFF_EDITED = "staff_edited"
    const val STAFF_REMOVED = "staff_removed"
    const val STAFF_PAID = "staff_paid"
    const val STAFF_PAY_DELETED = "staff_pay_deleted"
    /** The shop's signature taken again; its name, address or bank details changed (22 Dec 2026). Written by the screens. */
    const val SIGNATURE_REPLACED = "signature_replaced"
    const val SHOP_DETAILS = "shop_details"
    const val CHEQUE_DELETED = "cheque_deleted"
    /** A pending cheque corrected ([KhataDao.editPendingCheque], 17 Nov 2026): refId the cheque, detail its amount. */
    const val CHEQUE_EDITED = "cheque_edited"
    /**
     * A cheque settled by hand (17 Nov 2026, BC-220): refTable "cheques", refId the cheque, detail its amount
     * ([auditAmount]). Written by [KhataDao.clearCheque] and [KhataDao.settleCheque] in their own transaction, so every
     * caller on both platforms is covered. Cleared also posted a khata entry, carrying the same name.
     */
    const val CHEQUE_CLEARED = "cheque_cleared"
    const val CHEQUE_BOUNCED = "cheque_bounced"
    const val CHEQUE_CANCELLED = "cheque_cancelled"
    const val CHEQUE_REOPENED = "cheque_reopened"
    /** A cleared cheque's clearing taken back ([KhataDao.takeBackClearing], 23 Dec 2026): refId the cheque, detail its amount and whose PIN allowed it. */
    const val CHEQUE_UNCLEARED = "cheque_uncleared"
    const val BIN_RESTORED = "bin_restored"
    const val BIN_PURGED = "bin_purged"
    const val BIN_EMPTIED = "bin_emptied"
    const val DAY_CLOSED = "day_closed"
    /**
     * A day's count corrected after the close (21 Dec 2026 review, L2, BC-1575; [KhataDao.correctDayClose]): refTable
     * "day_close", refId the count, detail as DAY_CLOSED's ("new (old / old difference)"). Its own name so "closed by"
     * ([KhataDao.dayCloseUser]) keeps naming who closed the day, not who corrected the figure.
     */
    const val DAY_COUNT_CORRECTED = "day_count_corrected"
    /** Customers brought in from another app's file (22 Oct 2026, the review: it wrote nothing down). */
    const val IMPORT = "import"
    const val BILL_DELETED = "bill_deleted"
    const val BILL_EDITED = "bill_edited"
    /** A line taken off a supplier's bill ([KhataDao.removeBillItemAudited], 23 Dec 2026): refId the bill, detail the goods. */
    const val BILL_LINE_REMOVED = "bill_line_removed"
    /** The documents (schema 40, 29 Oct 2026): a step taken, a customer's yes, a document dropped. */
    const val DOC_ADDED = "doc_added"
    const val DOC_EDITED = "doc_edited"
    const val DOC_CONVERTED = "doc_converted"
    const val DOC_ACCEPTED = "doc_accepted"
    const val DOC_CANCELLED = "doc_cancelled"
    const val DOC_DELETED = "doc_deleted"
    /** A promised day set for a party (PromiseLog): refId the party, detail the day's millis. */
    const val PROMISE_SET = "promise_set"
    /**
     * A customer's khata link put on the hosting, or taken back (8 Nov 2026, the owner's test: both read "Exported").
     * refTable "parties", refId the customer; no detail (the name is looked up when the row is shown). Rows
     * written before this are EXPORT rows on "parties" whose detail begins with the menu's words.
     */
    const val KHATA_LINK_SENT = "khata_link_sent"
    const val KHATA_LINK_STOPPED = "khata_link_stopped"
    /**
     * What nobody was asked about and nothing wrote down (22 Dec 2026, the owner's decision): an order saved, sent or
     * closed; a held bill removed; own barcodes given to products; a document's design; a scheme's claim marked or unmarked.
     * Written by the *Audited writes of [KhataDao], in the write's own transaction.
     */
    const val ORDER_SAVED = "order_saved"
    const val ORDER_SENT = "order_sent"
    const val ORDER_CLOSED = "order_closed"
    const val HELD_DROPPED = "held_dropped"
    const val BARCODES_GIVEN = "barcodes_given"
    const val DOC_DESIGN = "doc_design"
    const val SCHEME_CLAIMED = "scheme_claimed"
    const val SCHEME_UNCLAIMED = "scheme_unclaimed"
    /** A job card written or corrected, moved on, taken off the list ([JobCard], schema 47). */
    const val JOB_SAVED = "job_saved"
    const val JOB_STATE = "job_state"
    const val JOB_DELETED = "job_deleted"
}
