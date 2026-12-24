package com.innovation313.roshankhata.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A bill from a supplier: stock bought in, on credit or paid.
 *
 * Same rule as everywhere else in this app — THE LEDGER IS THE MONEY. A bill
 * does not hold a balance of its own. When stock arrives on credit, one ledger
 * entry is written recording what is now owed to that supplier, and the bill
 * points at it. Paying the bill writes one more entry, and no more. If the bill
 * kept its own running total alongside the ledger's, the two would drift, and
 * the owner would have two different answers to "what do I owe them?" — with no
 * way to tell which was true.
 *
 * What the bill adds, that a bare ledger entry cannot, is the paperwork: bill
 * number, batch numbers, expiry dates, what was actually in the delivery. That
 * is the part that matters when the Agriculture Department inspector walks in,
 * or when a batch turns out to be bad and needs tracing back to the supplier it
 * came from.
 */
@Entity(
    tableName = "supplier_bills",
    foreignKeys = [
        ForeignKey(
            entity = Party::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("partyId"), Index("uid")]
)
data class SupplierBill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    /** The supplier. A party, like anyone else in the ledger. */
    val partyId: Long,

    /** The supplier's own bill/invoice number, as printed on their paper. */
    val billNumber: String? = null,

    /** Total value of the bill. */
    val totalAmount: Double,

    /** Date on the bill itself, which may not be the day it was entered. */
    val billDate: Long = System.currentTimeMillis(),

    /** When payment is due. Null if no terms were agreed. */
    val dueDate: Long? = null,

    /**
     * The ledger entry recording what this bill put on account.
     *
     * Null when the bill was paid in cash on delivery — nothing was owed, so
     * nothing belongs in the ledger against the supplier.
     */
    val ledgerEntryId: Long? = null,

    /** True when the stock was paid for outright rather than taken on credit. */
    val isPaidInFull: Boolean = false,

    val note: String? = null,

    val createdAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,

    /**
     * The photographed bill, for a bill paid in CASH (v21). A credit bill's
     * picture lives on its khata entry (LedgerEntry.billPhotoPath), so it is
     * left null there — one picture, one owner. Absolute path under
     * filesDir/bills, re-pointed on an image restore like the entry's.
     */
    val photoPath: String? = null,

    /**
     * This row's identity across copies of the book (schema 36): a random id
     * given once, kept by every backup and restore, the same on the phone and
     * the computer for a row that came from one copy. What a restore compares
     * to say what would be lost, and what a merge matches rows by. Null only
     * for a moment on a row restored from an old file; restoreAll fills it.
     */
    val uid: String? = Uid.next()
)

/** A cash bill's photo path, for the image backup and its restore. */
data class SupplierBillPhoto(val id: Long, val photoPath: String?)

/**
 * One line on a supplier bill: a product, its batch, and when it expires.
 *
 * The batch number and expiry are the reason this table exists at all.
 *
 * Expiry is money: an expired drum of pesticide is a total loss, but the same
 * drum flagged two months early can still be sold, discounted, or returned to
 * the supplier while they will still take it back.
 *
 * The batch number is protection. The Agriculture Department inspects pesticide
 * shops and takes samples, and a misbranded sample brings action under the
 * Insecticide Act. If a batch turns out bad, the dealer needs to show exactly
 * which supplier it came from, on what date, at what rate — from a record, not
 * from memory and a drawer full of paper.
 */
@Entity(
    tableName = "bill_items",
    foreignKeys = [
        ForeignKey(
            entity = SupplierBill::class,
            parentColumns = ["id"],
            childColumns = ["billId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("billId"), Index("productId"), Index("uid")]
)
data class BillItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val billId: Long,

    /** Product name as the dealer knows it. */
    val productName: String,

    /**
     * Batch number, exactly as printed on the container.
     *
     * Optional, because a dealer entering an old bill from memory may simply
     * not have it — and a required field would only be filled with a guess,
     * which is worse than a blank. But the app asks for it every time, because
     * the day it is needed is the day it cannot be reconstructed.
     */
    val batchNumber: String? = null,

    /** When this batch expires. Optional for the same reason. */
    val expiryDate: Long? = null,

    val quantity: Double,

    /** Bottle, litre, kg, bag, packet. */
    val unit: String? = null,

    /** Purchase rate per unit. */
    val rate: Double? = null,

    val note: String? = null,

    /**
     * The product this line is of, once it is known.
     *
     * Nullable; [productName] above stays exactly as the dealer typed it off
     * the supplier's paper. Tying the line to a product is what lets stock
     * bought in be set against stock sold out, and what carries this line's
     * [batchNumber] forward to whoever ends up buying it.
     */
    val productId: Long? = null,

    val isDeleted: Boolean = false,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next()
)

/**
 * Line total, where a rate was recorded.
 *
 * An extension property, not a member. Room maps every property declared inside
 * an @Entity to a database column, and there is no lineTotal column — so
 * declaring it in the class body makes Room's code generation fail. Outside the
 * body it is just Kotlin, invisible to Room, and still reads the same at the
 * call site.
 */
val BillItem.lineTotal: Double?
    get() = rate?.let { it * quantity }

/** A bill with its supplier and what has actually been paid against it. */
data class BillSummary(
    val id: Long,
    val partyId: Long,
    val partyName: String,
    val billNumber: String?,
    val totalAmount: Double,
    val billDate: Long,
    val dueDate: Long?,
    val isPaidInFull: Boolean,
    /** The bill's khata entry (what it owes); null for a bill paid in cash on delivery. */
    val ledgerEntryId: Long? = null,
    /**
     * How a bill paid at once by bank, wallet, cheque or online was paid (the method of its entry's paired payment,
     * KhataDao.insertSupplierBill's paidBy); null for a cash bill and a credit bill.
     */
    val paidBy: String? = null,
    val itemCount: Int,
    val note: String?,
    /**
     * The supplier's CURRENT ledger balance — negative means money is still
     * owed to them, zero or positive means the account is clear. Read live from
     * the ledger, not stored on the bill, so a payment entered in the khata is
     * reflected here without touching the bill. Lets the list show a truthful
     * "settled" / "you owe" state instead of a stale paid flag. It is the whole
     * supplier's balance, not this one bill's, because payments in the ledger
     * are not tied to a particular bill.
     */
    val supplierBalance: Double = 0.0
)

/** One customer's purchases from one batch; see KhataDao.buyersOfBatch. */
data class BatchBuyer(
    val partyId: Long,
    val partyName: String,
    val phone: String?,
    val quantity: Double?,
    val unit: String?,
    val lastAt: Long
)

/**
 * One batch of a product that a sale can be tagged to, or a batch as [KhataDao.batchesOfProduct] reads it.
 *
 * As a choice it comes from [Fefo.options] (Marhala 3, 25 Oct 2026): [quantity] is what is LEFT of the batch
 * by the one rule, in [unit], and [soldFromBatch] is 0, so [remaining] says what the counter would say. A
 * batch with nothing left is still offered rather than hidden, since the owner may know something the count
 * does not (a few units held back, a recount not yet entered).
 */
data class BatchOption(
    val id: Long,
    val batchNumber: String?,
    val expiryDate: Long?,
    val quantity: Double,
    val unit: String?,
    val soldFromBatch: Double
) {
    val remaining: Double get() = quantity - soldFromBatch
}

/**
 * One batch as a compliance register wants to read it.
 *
 * [BatchOption] answers "which batch shall I sell from"; this answers "prove
 * what is on your shelf and what it legally is". Hence the four compliance
 * columns carried along from the product row, and hence the supplier and bill
 * date: an inspector's next question after "what is this" is "where did you
 * get it".
 *
 * All five product columns are nullable for two separate reasons, and both are
 * legitimate: the product row may not have them filled in yet, or the bill
 * line may never have been linked to a product row at all. Neither is an error
 * and neither hides the line — the register prints a dash and the owner can
 * see exactly which rows still need the label in hand.
 */
data class InspectorBatch(
    val itemId: Long,
    val productId: Long?,
    val productName: String,
    val company: String?,
    val productType: String?,
    val technicalName: String?,
    val registrationNumber: String?,
    val formulation: String?,
    val batchNumber: String?,
    val expiryDate: Long?,
    val quantity: Double,
    val unit: String?,
    val rate: Double?,
    val soldFromBatch: Double,
    val partyName: String,
    val billNumber: String?,
    val billDate: Long
) {
    /**
     * What is left of the batch: on the register's rows ([Fefo.register], Marhala 3) [quantity] already is
     * what is left by the one rule and [soldFromBatch] is 0. A row straight from [KhataDao.batchRowsOnce] is
     * what came, and this is then what came.
     */
    val remaining: Double get() = quantity - soldFromBatch

    val daysLeft: Int?
        get() = daysLeftOn(System.currentTimeMillis())

    /** Calendar days from [now]'s day to the expiry day: 0 on the day itself, minus after it; null with no expiry. */
    fun daysLeftOn(now: Long): Int? = expiryDate?.let { DayMath.daysBetween(now, it) }

    val hasExpired: Boolean get() = (daysLeft ?: 1) < 0
}

/**
 * A batch nearing or past its expiry.
 *
 * Deliberately carries the supplier's name and the bill it came on, because
 * "this expires soon" is only half the information the dealer needs. The other
 * half is who to return it to.
 */
data class ExpiringBatch(
    val itemId: Long,
    val productName: String,
    val batchNumber: String?,
    val expiryDate: Long,
    val quantity: Double,
    val unit: String?,
    val partyName: String,
    val billNumber: String?
) {
    /** Negative once it has expired. */
    val daysLeft: Int
        get() = daysLeftOn(System.currentTimeMillis())

    /** Calendar days from [now]'s day to the expiry day: 0 on the day itself, minus after it. */
    fun daysLeftOn(now: Long): Int = DayMath.daysBetween(now, expiryDate)

    val hasExpired: Boolean get() = daysLeft < 0
}

/** One bill, or one entry of goods sent back, with its money: what [KhataDao.registerPurchases] adds to the lines. */
data class PurchaseBillTotal(val date: Long, val billNumber: String?, val billId: Long, val supplierName: String, val total: Double)

/**
 * One bill line of a traced batch (22 Dec 2026, RK-151): what came, from whom, on which bill and when. [expiryDate] is
 * null when none was written; the row it replaces could not say so, and printed 1 January 1970.
 */
data class TraceRow(
    val itemId: Long,
    val productName: String,
    val batchNumber: String?,
    val expiryDate: Long?,
    val billDate: Long,
    /** What came in on the bill, not what is left. */
    val quantity: Double,
    val unit: String?,
    val partyName: String,
    val billNumber: String?
)

/**
 * One line of the sales register, for a period an inspector names.
 *
 * A sale here is a ledger "I Gave" entry that carried GOODS — a quantity or a
 * linked product — never a bare cash movement and never a benevolent loan
 * (qarz-e-hasna), because a register that counted those as sales would be a
 * document the owner signed his name under and could not defend. The
 * definition is deliberately narrow and the report states it in words rather
 * than leaving the reader to guess what was counted.
 *
 * The compliance columns come off the linked product where the sale was tagged
 * to one; both are nullable and print as a dash otherwise, the same honesty the
 * stock register keeps.
 */
data class SaleRegisterRow(
    val date: Long,
    val refNumber: String?,
    val partyName: String,
    val itemName: String?,
    val batchNumber: String?,
    val quantity: Double?,
    val unit: String?,
    val amount: Double,
    val company: String?,
    val registrationNumber: String?
)

/**
 * One line of the purchase register — a single item off a single supplier bill.
 *
 * Item-level rather than bill-level on purpose: a purchase register is read
 * "what came in, batch by batch", and a dealer tracing a bad batch back to the
 * bill it arrived on needs the line, not just the invoice total. The bill's own
 * header (number, date, supplier) rides along on every line of it.
 *
 * [lineAmount] is quantity times rate only where a rate was recorded; where it
 * was not, it is null and the register shows a dash rather than a zero, because
 * a zero would read as "bought for nothing" instead of "price not entered".
 */
data class PurchaseRegisterRow(
    val date: Long,
    val billNumber: String?,
    val billId: Long,
    val supplierName: String,
    val itemName: String,
    val batchNumber: String?,
    val expiryDate: Long?,
    val quantity: Double,
    val unit: String?,
    val rate: Double?,
    val company: String?,
    val registrationNumber: String?
) {
    /** Quantity times rate to the shop's coin ([LineMath], BC-3163: 3 x 1,950.10 was 5850.299999999999), or null when no rate was ever entered. */
    val lineAmount: Double? get() = LineMath.lineTotal(quantity, rate)

    /**
     * This row stands for a sum, not for goods counted (a bill's difference, a bill with no items, goods sent back;
     * [KhataDao.registerPurchases]): its quantity of one and its rate are only the sum's, so neither is written. [sumWords] are
     * those rows' three names. Goods bought with no unit written still have their quantity and rate (BC-2502).
     */
    fun isSum(sumWords: Set<String>): Boolean = unit == null && itemName in sumWords
}
