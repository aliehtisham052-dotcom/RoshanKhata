package com.innovation313.roshankhata.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Loyalty points (schema 36): one row per change to a customer's points —
 * earned on a sale, spent on a sale, or set right by the owner. The balance
 * is their sum, as every balance in this app is. A void bins the rows its
 * sale wrote.
 */
@Entity(tableName = "loyalty", indices = [Index("partyId"), Index("saleId"), Index("uid")])
data class LoyaltyEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partyId: Long,
    val saleId: Long? = null,
    /** Signed: + earned, − spent. */
    val points: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String? = null,
    val isDeleted: Boolean = false,
    val uid: String? = Uid.next()
)

/** The book's loyalty rule, read from its settings; null rates mean loyalty is off. */
data class LoyaltyRule(val pointsPer100: Double, val pointValue: Double) {
    /** Points a ticket of [amount] earns, to the currency's own places (two for rupees, none for rupiah). */
    fun earned(amount: Double): Double = if (amount <= 0.0) 0.0 else LineMath.round(amount * pointsPer100 / 100.0)
    /** Money [points] are worth. */
    fun value(points: Double): Double = LineMath.round(points * pointValue)
    /**
     * The most points a ticket of [amount] may spend: never more than the ticket is worth, so cut DOWN (BC-3052). Rounded half up,
     * a point worth 3 on a ticket of 200 gave 66.67 points = 200.01, and the sale was refused with no reason to act on.
     */
    fun maxSpend(balance: Double, amount: Double): Double {
        if (pointValue <= 0.0 || amount <= 0.0 || balance <= 0.0) return 0.0
        val buys = java.math.BigDecimal.valueOf(amount).divide(java.math.BigDecimal.valueOf(pointValue), LineMath.scale(), java.math.RoundingMode.DOWN).toDouble()
        return minOf(LineMath.round(balance), buys)
    }
}

/** The book's loyalty rule, from its two settings: both set and above nothing, or loyalty is off. */
object Loyalty {
    fun rule(perHundred: String?, value: String?): LoyaltyRule? {
        val p = perHundred?.trim()?.let { Digits.parse(it) } ?: return null
        val v = value?.trim()?.let { Digits.parse(it) } ?: return null
        return if (p > 0.0 && v > 0.0) LoyaltyRule(p, v) else null
    }

    suspend fun rule(dao: KhataDao): LoyaltyRule? =
        rule(dao.settingValue(BookSettings.LOYALTY_POINTS_PER_100), dao.settingValue(BookSettings.LOYALTY_POINT_VALUE))

    /** The past worths kept at most; the oldest go first. */
    private const val WORTHS_KEPT = 40

    /**
     * [was] ("until=worth;until=worth", oldest first) with the worth [old] that ends [now] added; null when nothing changes. A
     * worth is kept as typed, so a decimal survives a change of the shop's currency.
     */
    fun keepWorth(was: String?, old: String?, new: String?, now: Long): String? {
        val before = old?.let { Digits.parse(it) }?.takeIf { it > 0.0 } ?: return null
        if (new?.let { Digits.parse(it) } == before) return null
        return (was.orEmpty().split(';').filter { it.isNotBlank() } + "$now=$before").takeLast(WORTHS_KEPT).joinToString(";")
    }

    /** What one point was worth at [at]: the first past worth that ended after it, else [today]'s; 0 when neither is known. */
    fun worthAt(was: String?, today: String?, at: Long): Double =
        was.orEmpty().split(';').firstNotNullOfOrNull { row ->
            val until = row.substringBefore('=').toLongOrNull() ?: return@firstNotNullOfOrNull null
            row.substringAfter('=', "").toDoubleOrNull()?.takeIf { until > at }
        } ?: today?.trim()?.let { Digits.parse(it) }?.takeIf { it > 0.0 } ?: 0.0

    /** What a ticket's points rows say: spent and earned. */
    fun ofSale(rows: List<LoyaltyEntry>): Pair<Double, Double> =
        LineMath.round(-rows.filter { it.points < 0 }.sumOf { it.points }) to LineMath.round(rows.filter { it.points > 0 }.sumOf { it.points })

    /** A ticket's points as its receipt says them: spent (and their worth), earned, and the customer's points now. */
    data class OnReceipt(val used: Double, val usedValue: Double, val earned: Double, val balance: Double)

    /**
     * Null when the ticket touched no points (loyalty off, a walk-in, nothing earned or spent). The ticket's OWN rows only (BC-1271, 15 Dec 2026,
     * batch F1): a later return of it writes rows under the same ticket, and a reprint read its claw-back as points used (and their worth as part of
     * the discount) and the points it gave back as points earned. Both counters (phone and computer) print through here.
     */
    suspend fun onReceipt(dao: KhataDao, sale: Sale): OnReceipt? {
        val partyId = sale.partyId ?: return null
        val rows = dao.ownLoyaltyOfSale(sale.id)
        if (rows.isEmpty()) return null
        val (used, earned) = ofSale(rows)
        // At the worth of the ticket's own day (BC-3069), whatever the rule is now. Never more than the ticket's own discount, which held it.
        val worth = worthAt(dao.settingValue(BookSettings.LOYALTY_POINT_VALUE_WAS), dao.settingValue(BookSettings.LOYALTY_POINT_VALUE), sale.timestamp)
        val value = minOf(LineMath.round(used * worth), sale.discountAmount)
        return OnReceipt(used, value, earned, LineMath.round(dao.loyaltyBalance(partyId)))
    }
}

