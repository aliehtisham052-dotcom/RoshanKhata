package com.innovation313.roshankhata.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A correction to the shelf (POS Phase 6, schema 35): a count that found
 * fewer (or more) than the book said, a bag torn, a bottle expired and
 * thrown out, a theft. Signed — plus puts goods on the shelf, minus takes
 * them off — and never without a reason. The stock sums add these to
 * bought − sold, so the figure on screen is the shelf as it was last found.
 * Append-only: a wrong adjustment is corrected by another, as a ledger is.
 */
@Entity(tableName = "stock_adjustments", indices = [Index("productId"), Index("timestamp"), Index("uid")])
data class StockAdjustment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    /** Signed: +3 found three more, −2 two fewer. */
    val quantity: Double,
    val unit: String? = null,
    /** One of [AdjustReason]. */
    val reason: String,
    val note: String? = null,
    /** For a count: what the book said and what was found, so the row explains itself. */
    val bookQty: Double? = null,
    val countedQty: Double? = null,
    val createdBy: String? = null,
    val isDeleted: Boolean = false,

    /**
     * This row's identity across copies of the book (schema 36): a random id
     * given once, kept by every backup and restore, the same on the phone and
     * the computer for a row that came from one copy. What a restore compares
     * to say what would be lost, and what a merge matches rows by. Null only
     * for a moment on a row restored from an old file; restoreAll fills it.
     */
    val uid: String? = Uid.next(),

    /**
     * The batch this correction is of, when it is one batch's (schema 36): an
     * expired lot written off, so the batch's own count ([Fefo]) goes down
     * with the shelf's. Null for a correction of the product as a whole.
     */
    val billItemId: Long? = null
)

object AdjustReason {
    const val COUNT = "count"
    const val DAMAGE = "damage"
    const val EXPIRED = "expired"
    const val THEFT = "theft"
    const val OTHER = "other"
    val ALL = listOf(COUNT, DAMAGE, EXPIRED, THEFT, OTHER)
    /** Goods sent to or received from another shop of the owner's ([StockTransfer]); never chosen by hand. */
    const val TRANSFER = "transfer"
}

/**
 * A purchase order (POS Phase 6): what the shop asked a supplier for, before
 * any bill. Sent as a sheet or a message; when the goods arrive the order
 * becomes a supplier bill ([KhataDao.receiveOrder]) and is marked received.
 * Numbered PO-; a draft can be edited, a sent one only received or closed.
 */
@Entity(tableName = "purchase_orders", indices = [Index("partyId"), Index("status"), Index("timestamp"), Index("uid")])
data class PurchaseOrder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderNumber: String = "",
    val partyId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    /** One of [OrderStatus]. */
    val status: String = OrderStatus.DRAFT,
    val note: String? = null,
    /** The supplier bill this became when it arrived. */
    val billId: Long? = null,
    val createdBy: String? = null,
    val isDeleted: Boolean = false,

    /**
     * This row's identity across copies of the book (schema 36): a random id
     * given once, kept by every backup and restore, the same on the phone and
     * the computer for a row that came from one copy. What a restore compares
     * to say what would be lost, and what a merge matches rows by. Null only
     * for a moment on a row restored from an old file; restoreAll fills it.
     */
    val uid: String? = Uid.next()
)

object OrderStatus {
    const val DRAFT = "draft"
    const val SENT = "sent"
    const val RECEIVED = "received"
    const val CLOSED = "closed"
}

@Entity(
    tableName = "purchase_order_items",
    foreignKeys = [ForeignKey(entity = PurchaseOrder::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("orderId"), Index("productId"), Index("uid")]
)
data class PurchaseOrderItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val lineNo: Int = 0,
    val productId: Long? = null,
    val itemName: String,
    val quantity: Double,
    val unit: String? = null,
    /** The rate expected, where known. */
    val rate: Double? = null,
    val isDeleted: Boolean = false,
    /** This row's identity across devices and backups (schema 38, live sync). */
    val uid: String? = Uid.next()
) {
    val lineTotal: Double? get() = rate?.let { SaleMath.lineTotal(quantity, it) }
}

data class PurchaseOrderWithLines(val order: PurchaseOrder, val items: List<PurchaseOrderItem>)

data class OrderSummary(
    val id: Long, val orderNumber: String, val partyId: Long, val partyName: String, val timestamp: Long,
    val status: String, val itemCount: Int
)

object OrderNumber {
    fun next(highest: Int): String = "PO-%06d".format(Digits.FIGURES, highest + 1) + NumberMark.suffix()
}

/**
 * What the shelf is worth (POS Phase 6): on hand × what a unit cost the
 * shop — the product's cost price, else the weighted average of its purchase
 * rates ([Cost]: 100 at 10 and 100 at 12 cost 11), else its last rate. A product
 * whose cost nobody told the app is listed with no value, never a guessed
 * one; [known] says how much of the shelf the total covers.
 *
 * One contract with the units (written on [Units], items 3, 5 and 6): the figure is [Cost.value] (BigDecimal, once
 * to the coin), and a shelf counted in a unit the cost is not per has no value ([Row.of]).
 */
data class Valuation(val rows: List<Row>) {
    data class Row(val productId: Long, val name: String, val onHand: Double?, val unit: String?, val cost: Double?, val lowStockLevel: Double?) {
        val value: Double? get() = if (onHand != null && cost != null) Cost.value(onHand, cost) else null // L73: oversold stock is not negative value
        val isLow: Boolean get() = Valuation.isLow(onHand, lowStockLevel)

        companion object {
            /**
             * One product's row: its stock and the cost of one of ITS OWN unit ([cost], by [Cost.rule]). The shelf is
             * valued only when it is counted in that unit: stock that arrived in kilos for a product whose own unit
             * is the bag has a cost per bag, and 40 kg x a bag's cost is not a value (24 Nov 2026, B11).
             */
            fun of(stock: Stock.ProductStock, product: Product?, cost: Double?): Row {
                val own = product?.defaultUnit
                val counted = Units.agree(own, stock.unit)
                return Row(stock.productId, stock.name, stock.onHand, stock.unit, if (counted) cost else null, product?.lowStockLevel)
            }
        }
    }
    val total: Double get() = LineMath.round(rows.sumOf { it.value ?: 0.0 })
    val known: Int get() = rows.count { it.value != null }
    val low: List<Row> get() = rows.filter { it.isLow }

    companion object {
        /**
         * THE ONE "LOW" TEST (25 Nov 2026, BC-282): the shelf is known and the owner set a level and the shelf is AT or UNDER it.
         * The Products list, the stock page, "Order the low stock", Hudhud and the bell's low-stock row all say it; the bell
         * once kept a second copy of this comparison beside the first.
         */
        fun isLow(onHand: Double?, level: Double?): Boolean = onHand != null && level != null && onHand <= level

        suspend fun compute(dao: KhataDao): Valuation {
            val products = dao.productsOnce().associateBy { it.id }
            val stock = Stock.of(dao)
            val bought = dao.allPurchaseRates().groupBy({ it.productId }) { Cost.Purchase(it.qty, it.unit, it.rate) }
            return Valuation(stock.map { s ->
                val p = products[s.productId]
                // The owner's cost, else the weighted average purchase cost, else the last rate (Cost).
                Row.of(s, p, p?.let { Cost.rule(it, { bought[it.id].orEmpty() }, { bought[it.id].orEmpty() }) })
            }.let { NameOrder.sortedBy(it) { r -> r.name } })
        }
    }
}

/**
 * What a stock count writes (contract item 5, written on [Units]): the difference between the shelf as the book has
 * it ([book], in the product's own unit) and as it was found ([counted]) is a QUANTITY, kept to [Units.QTY_DECIMALS]
 * places — never rounded to the money's decimals (24 Nov 2026, B11: [KhataDao.recordCount] rounded it with
 * [LineMath.round], so in a shop with no decimals a count of 10.4 kg against 10 wrote nothing, and with two decimals
 * 0.125 kg of oil became 0.13).
 */
object StockCount {
    /** The signed adjustment a count writes, or null when the shelf was found as the book has it. */
    fun difference(book: Double, counted: Double): Double? {
        if (!book.isFinite() || !counted.isFinite() || counted < 0.0) return null
        return Units.roundQty(counted - book).takeIf { it != 0.0 }
    }

    /**
     * What each product has moved by everything but counts: the shelf by the book ([stock]) less the corrections counts
     * wrote. A count taken at ten and saved at noon is compared with the book of ten: this figure then, plus every count
     * now, so that what was sold in between stays sold, and a second count of the same shelf (a helper's, on another
     * device) is not added to the first (BC-3422). A product whose units do not convert has none.
     */
    suspend fun moved(dao: KhataDao, stock: List<Stock.ProductStock>): Map<Long, Double> {
        val counts = counts(dao)
        return stock.mapNotNull { s -> s.onHand?.let { s.productId to Units.roundQty(it - (counts[s.productId] ?: 0.0)) } }.toMap()
    }

    /** The corrections counts have written, per product, in its own unit. */
    suspend fun counts(dao: KhataDao): Map<Long, Double> {
        val rows = dao.countedPerProductUnit()
        if (rows.isEmpty()) return emptyMap()
        val products = dao.productsOnce().associateBy { it.id }
        return rows.groupBy { it.productId }.mapValues { (id, l) -> Units.roundQty(l.sumOf { Units.toBase(products[id], it.qty, it.unit).first }) }
    }
}

/** What version 35 adds (stock adjustments, purchase orders), as the SQL both migrations run — see [Schema32]. */
object Schema35 {
    val statements: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `stock_adjustments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `productId` INTEGER NOT NULL, " +
            "`timestamp` INTEGER NOT NULL, `quantity` REAL NOT NULL, `unit` TEXT, `reason` TEXT NOT NULL, `note` TEXT, `bookQty` REAL, " +
            "`countedQty` REAL, `createdBy` TEXT, `isDeleted` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_stock_adjustments_productId` ON `stock_adjustments` (`productId`)",
        "CREATE INDEX IF NOT EXISTS `index_stock_adjustments_timestamp` ON `stock_adjustments` (`timestamp`)",
        "CREATE TABLE IF NOT EXISTS `purchase_orders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `orderNumber` TEXT NOT NULL, " +
            "`partyId` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `status` TEXT NOT NULL, `note` TEXT, `billId` INTEGER, " +
            "`createdBy` TEXT, `isDeleted` INTEGER NOT NULL)",
        "CREATE INDEX IF NOT EXISTS `index_purchase_orders_partyId` ON `purchase_orders` (`partyId`)",
        "CREATE INDEX IF NOT EXISTS `index_purchase_orders_status` ON `purchase_orders` (`status`)",
        "CREATE INDEX IF NOT EXISTS `index_purchase_orders_timestamp` ON `purchase_orders` (`timestamp`)",
        "CREATE TABLE IF NOT EXISTS `purchase_order_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `orderId` INTEGER NOT NULL, " +
            "`lineNo` INTEGER NOT NULL, `productId` INTEGER, `itemName` TEXT NOT NULL, `quantity` REAL NOT NULL, `unit` TEXT, `rate` REAL, " +
            "`isDeleted` INTEGER NOT NULL, FOREIGN KEY(`orderId`) REFERENCES `purchase_orders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_purchase_order_items_orderId` ON `purchase_order_items` (`orderId`)",
        "CREATE INDEX IF NOT EXISTS `index_purchase_order_items_productId` ON `purchase_order_items` (`productId`)"
    )
    val newTables = listOf("purchase_order_items", "purchase_orders", "stock_adjustments")
}
