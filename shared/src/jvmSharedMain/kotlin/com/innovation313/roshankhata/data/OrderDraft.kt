package com.innovation313.roshankhata.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/** The order as a message to the supplier. */
fun orderText(words: Words, shopName: String?, o: PurchaseOrderWithLines, partyName: String): String {
    val b = StringBuilder()
    b.append(words.text(W.po_message_head, Format.isolate(o.order.orderNumber), Format.isolate(shopName ?: words.text(W.app_name)))).append('\n')
    b.append(Format.dateOnly(o.order.timestamp)).append('\n').append(Format.name(partyName)).append("\n\n")
    o.items.forEachIndexed { i, l ->
        b.append(i + 1).append(". ").append(l.itemName).append(" — ").append(Calc.trim(l.quantity)).append(com.innovation313.roshankhata.data.UnitWords.label(l.unit).let { u -> if (u.isEmpty()) "" else " $u" })
        l.rate?.let { b.append(" @ ").append(Format.money(it)) }
        b.append('\n')
    }
    o.order.note?.let { b.append('\n').append(it).append('\n') }
    return b.toString()
}

/** The order being written: a supplier and its lines. */
class OrderDraft(val existing: PurchaseOrderWithLines?, val products: List<Product>) {
    class Line(val productId: Long?, name: String, qty: String, val unit: String?, rate: String) {
        var name by mutableStateOf(name)
        var qty by mutableStateOf(qty)
        var rate by mutableStateOf(rate)
    }
    var partyId by mutableStateOf(existing?.order?.partyId)
    var note by mutableStateOf(existing?.order?.note.orEmpty())
    val lines = mutableStateListOf<Line>().apply {
        existing?.items?.forEach { add(Line(it.productId, it.itemName, Calc.trim(it.quantity), it.unit, it.rate?.let { r -> Calc.trim(r) }.orEmpty())) }
    }
    fun add(p: Product, qty: Double = 1.0) {
        lines.firstOrNull { it.productId == p.id }?.let { it.qty = Calc.trim((Calc.evalAmount(it.qty) ?: 0.0) + qty); return }
        lines += Line(p.id, p.name, Calc.trim(qty), p.defaultUnit, p.costPrice?.let { Calc.trim(it) }.orEmpty())
    }
    fun toItems(): List<PurchaseOrderItem> = lines.map {
        PurchaseOrderItem(orderId = 0, productId = it.productId, itemName = it.name.trim(), quantity = Calc.evalAmount(it.qty) ?: 0.0, unit = it.unit, rate = Calc.evalAmount(it.rate))
    }.filter { it.itemName.isNotEmpty() && it.quantity > 0.0 }
    val valid: Boolean get() = partyId != null && toItems().isNotEmpty()

    /** Being written: Save waits, so two taps never make two orders (RK-213). The host sets it before it launches and clears it after. */
    var saving by mutableStateOf(false)

    /**
     * The first line that would be dropped or changed without a word (RK-209), or null: a quantity or rate that cannot be
     * read, or a line written with no name. A line added and left untouched is nobody's order and is passed over.
     */
    fun problem(): ReceiveMath.Problem? = ReceiveMath.problem(lines.map { ReceiveMath.Line(it.name, it.qty, it.rate) })

    /** The new order as typed, flat: supplier, note, then five fields a line (M88). An order being edited is not kept. */
    fun snapshot(): List<String> = listOf(partyId?.toString().orEmpty(), note) +
        lines.flatMap { listOf(it.productId?.toString().orEmpty(), it.name, it.qty, it.unit.orEmpty(), it.rate) }

    fun restore(saved: List<String>): Boolean {
        if (saved.size < 2) return false
        partyId = saved[0].toLongOrNull()
        note = saved[1]
        saved.drop(2).chunked(5).filter { it.size == 5 }.forEach { l ->
            lines += Line(l[0].toLongOrNull(), l[1], l[2], l[3].ifEmpty { null }, l[4])
        }
        return true
    }
}

/**
 * The goods of an order as they arrived (RK-209, RK-126): each line's quantity, rate, batch and expiry, and the paper
 * bill's number and total. Both platforms' forms may draw it; its figures and its reasons come from [ReceiveMath].
 */
class ReceiveDraft(val order: PurchaseOrderWithLines) {
    class Got(val item: PurchaseOrderItem) {
        var qty by mutableStateOf(Calc.trim(item.quantity))
        var rate by mutableStateOf(item.rate?.let { Calc.trim(it) }.orEmpty())
        var batch by mutableStateOf("")
        /** The batch's expiry as it arrived; none for goods that do not expire. */
        var expiry by mutableStateOf<Long?>(null)
    }

    val got: List<Got> = order.items.map { Got(it) }
    var billNumber by mutableStateOf("")
    /** The paper bill's own total as typed; blank follows the lines. */
    var billTotal by mutableStateOf("")
    /** Being written: Save waits. */
    var saving by mutableStateOf(false)

    private fun lines() = got.map { ReceiveMath.Line(it.item.itemName, it.qty, it.rate) }

    /** What the lines come to. */
    val linesTotal: Double get() = ReceiveMath.total(lines())
    /** The box holds something that is not a figure. */
    val totalUnreadable: Boolean get() = ReceiveMath.unreadable(billTotal)
    /** What the supplier is owed: the bill's own total where one is typed, else the lines'. */
    val total: Double get() = if (billTotal.isBlank() || totalUnreadable) linesTotal else LineMath.round(Calc.evalAmount(billTotal) ?: 0.0)

    fun problem(): ReceiveMath.Problem? = ReceiveMath.problem(lines())
    /** Goods that would be left out of what is owed: arrived with no rate, and no bill total typed to cover them. */
    fun noRate(): List<String> = if (billTotal.isBlank()) ReceiveMath.noRate(lines()) else emptyList()
    val arrived: Boolean get() = got.any { (Calc.evalAmount(it.qty) ?: 0.0) > 0.0 }

    fun toItems(): List<BillItem> = got.mapNotNull { g ->
        val q = Calc.evalAmount(g.qty) ?: return@mapNotNull null
        BillItem(
            billId = 0, productName = g.item.itemName, quantity = q, unit = g.item.unit, rate = Calc.evalAmount(g.rate),
            batchNumber = g.batch.trim().ifBlank { null }, expiryDate = g.expiry, productId = g.item.productId
        )
    }

    /** What is typed, flat, behind a mark that tells it from an order being written ([OrderDraft.snapshot]). */
    fun snapshot(): List<String> = listOf(KEPT, order.order.id.toString(), billNumber, billTotal) +
        got.flatMap { listOf(it.item.id.toString(), it.qty, it.rate, it.batch, it.expiry?.toString().orEmpty()) }

    /** Puts a [snapshot] of this same order back; false when it is another's. */
    fun restore(saved: List<String>): Boolean {
        if (orderIdOf(saved) != order.order.id) return false
        billNumber = saved[2]; billTotal = saved[3]
        saved.drop(4).chunked(5).filter { it.size == 5 }.forEach { f ->
            got.firstOrNull { it.item.id.toString() == f[0] }?.let { it.qty = f[1]; it.rate = f[2]; it.batch = f[3]; it.expiry = f[4].toLongOrNull() }
        }
        return true
    }

    companion object {
        private const val KEPT = "receive1"

        /** The order a kept list of received goods belongs to, or null when it is not one. */
        fun orderIdOf(saved: List<String>): Long? = if (saved.size >= 4 && saved[0] == KEPT) saved[1].toLongOrNull() else null
    }
}
