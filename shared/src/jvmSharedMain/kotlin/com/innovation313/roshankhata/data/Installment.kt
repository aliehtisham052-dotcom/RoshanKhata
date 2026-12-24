package com.innovation313.roshankhata.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A payment plan against a party: an amount they have agreed to pay off over
 * time, in instalments.
 *
 * This is a PROMISE, not a debt. The debt already lives in the ledger, put
 * there when the goods went out. A plan is only the arrangement for clearing
 * it — so creating one must not add a single rupee to what anyone owes, and
 * recording a payment against it posts exactly one ledger entry, not two.
 * Getting this wrong would double-count the debt, and the customer would be
 * chased for money they never owed.
 */
@Entity(
    tableName = "payment_plans",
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
data class PaymentPlan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partyId: Long,

    /** The total the party has agreed to clear under this plan. */
    val totalAmount: Double,

    /** What they said they would pay each time. A guide, not a rule. */
    val installmentAmount: Double? = null,

    val note: String? = null,

    /** When the next payment is expected. Null if no date was agreed. */
    val nextDueDate: Long? = null,

    val createdAt: Long = System.currentTimeMillis(),

    val isClosed: Boolean = false,
    val closedAt: Long? = null,

    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next()
)

/**
 * One payment made against a plan.
 *
 * Each carries the id of the ledger entry it created, so the two can never
 * drift apart: undo the payment and the ledger entry goes with it.
 */
@Entity(
    tableName = "installments",
    foreignKeys = [
        ForeignKey(
            entity = PaymentPlan::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("planId"), Index("uid")]
)
data class Installment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,

    val amount: Double,

    /** The ledger entry this payment created. The single source of truth. */
    val ledgerEntryId: Long,

    val paidAt: Long = System.currentTimeMillis(),
    val note: String? = null,

    val isDeleted: Boolean = false,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next()
)

/**
 * A plan, or an instalment on one, that would go the wrong way (22 Dec 2026, RK-002): a plan is money owed to the shop.
 * [Why.YOU_OWE]: the shop owes this party. [Why.OWES_NOTHING] is kept for the forms' own use; the book never refuses for it.
 * [Why.GONE]: the plan was closed or deleted meanwhile, on the other device (23 Dec 2026, BC-3105).
 */
class PlanRefused(val why: Why) : IllegalArgumentException("plan refused: $why") {
    enum class Why { OWES_NOTHING, YOU_OWE, GONE }
}

/** A plan with its progress, for display. */
data class PlanProgress(
    val id: Long,
    val partyId: Long,
    val partyName: String,
    val totalAmount: Double,
    val installmentAmount: Double?,
    val paidSoFar: Double,
    val nextDueDate: Long?,
    val note: String?,
    val isClosed: Boolean
) {
    val remaining: Double get() = (totalAmount - paidSoFar).coerceAtLeast(0.0)

    /**
     * Something is still to be paid on it: more than half the shop's coin left (the bell's own test since 3 Nov 2026, M14). An
     * open plan can be paid up and not yet closed (an instalment that came in by live sync, a total edited down).
     */
    val leftToPay: Boolean get() = totalAmount - paidSoFar > Money.halfCoin

    /**
     * Due by [end] (D15-02, 15 Dec 2026, F74): its next day is before [end] AND something is left to pay. ONE rule for the bell's
     * rows, the daily notice's count and the assistant's plans card; the card counted a paid-up open plan as due, the bell did
     * not. A plan with no day set is never due. Each caller keeps its own [end] (the bell's is tomorrow's first moment).
     */
    fun isDueBefore(end: Long): Boolean = (nextDueDate ?: Long.MAX_VALUE) < end && leftToPay

    /** The Plans row's bar, 0 to 100 ([percentOf]); the same on the phone (PlanAdapter) and the computer (RecordsPanes). */
    val percentPaid: Int get() = percentOf(paidSoFar, totalAmount)

    companion object {
        private val HUNDRED = java.math.BigDecimal(100)

        /**
         * Paid of total as a whole percent, ROUNDED half up in exact decimal arithmetic (D15-01, BC-1052, 15 Dec 2026). The bar cut
         * a binary quotient with toInt: 29 of 100 is 0.28999… x 100 in binary and showed 28. Two guards keep the bar honest at
         * its ends: it reads 100 only when nothing is left (by [Money]: half the shop's coin), and 0 only when nothing is paid,
         * so 99.6% paid shows 99 (no full bar on a plan with money left) and 0.1% shows 1. No total (0 or less): 0, as before.
         */
        fun percentOf(paid: Double, total: Double): Int {
            if (!(total > 0.0) || paid.isNaN()) return 0
            if (!Money.isPositive(total - paid)) return 100
            if (!Money.isPositive(paid)) return 0
            val p = java.math.BigDecimal.valueOf(paid).multiply(HUNDRED)
                .divide(java.math.BigDecimal.valueOf(total), 0, java.math.RoundingMode.HALF_UP).toInt()
            return p.coerceIn(1, 99)
        }
    }
}
