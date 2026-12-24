package com.innovation313.roshankhata.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.innovation313.roshankhata.ui.Calc
import com.innovation313.roshankhata.ui.Format
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.Words

/**
 * A job card being written or corrected ([JobCard]), the one state both screens draw. Its parts and labour are a counter ticket
 * ([ticket]), so a part is priced, warned about and taxed exactly as it will be on the bill.
 */
class JobDraft(val id: Long = 0, val number: String? = null) {
    val ticket = CounterDraft()

    /** The book's word on whether a product's price holds its tax: a part put on the card is taxed as the counter would. Set before one is added. */
    var pricesIncludeTax: Boolean by ticket::pricesIncludeTax
    var item by mutableStateOf("")
    var fault by mutableStateOf("")
    var name by mutableStateOf("")
    var phone by mutableStateOf("")
    var due by mutableStateOf<Int?>(null)
    var note by mutableStateOf("")
    var state by mutableStateOf(JobCard.RECEIVED)
    /** Money taken now, as typed; and what an earlier save took, as the khata has it today. */
    var advance by mutableStateOf("")
    var method by mutableStateOf(PaymentMethod.CASH)
    var advanceBefore by mutableStateOf(0.0)
        private set
    /** The done ticket made from it: the card is then only read. */
    var billedBy by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)

    val isNew: Boolean get() = id == 0L
    /** The day its warranties are counted from; null on a new card: now. */
    private var takenAt: Long? = null
    /** The card as this form opened with it: what the other device writes meanwhile is not undone by Save (BC-3845). */
    private var opened: SaleWithLines? = null
    val advanceNow: Double get() = Calc.evalAmount(advance) ?: 0.0
    /** The customer stands while money of his is on this card. */
    val customerFixed: Boolean get() = Money.isPositive(advanceBefore)

    /** Chosen from the customers; null: the name as typed. */
    fun customer(p: PartyWithBalance?) {
        ticket.setParty(p?.id, p?.name, p?.priceTier)
        if (p != null) { name = p.name; if (phone.isBlank()) phone = p.phone.orEmpty() }
    }

    val problem: JobCard.Problem?
        get() = when {
            item.isBlank() -> JobCard.Problem.NO_ITEM
            name.isBlank() && ticket.partyId == null -> JobCard.Problem.NO_CUSTOMER
            // A price not known yet is left empty: the bill asks for it. One that cannot be read is said now.
            ticket.lines.any { it.name.isBlank() || it.qtyValue <= 0.0 || (it.rate.isNotBlank() && it.rateMissing) || it.rateValue < 0.0 || it.discountUnreadable || it.serialsOver || it.warrantyUnreadable } ->
                JobCard.Problem.BAD_LINE
            advance.isNotBlank() && Calc.evalAmount(advance) == null -> JobCard.Problem.BAD_ADVANCE
            else -> null
        }

    /** What [KhataDao.saveJob] is given. */
    fun toSale(): Sale = ticket.toSale().copy(
        id = id, partyId = ticket.partyId, customerName = name.trim(), note = note, jobState = state, jobItem = item, jobFault = fault, jobPhone = phone, jobDue = due
    )

    suspend fun save(dao: KhataDao): Long {
        val now = System.currentTimeMillis()
        return dao.saveJob(toSale(), ticket.lines.map { it.toItem(takenAt ?: now) }, advanceNow, method, now, opened)
    }

    /** What is typed, flat, to come back after a rebuilt screen; [restore] puts it back. */
    fun snapshot(): List<String> = listOf(KEPT, id.toString(), number.orEmpty(), item, fault, name, phone, due?.toString().orEmpty(), note, state, advance, method, advanceBefore.toString(), takenAt?.toString().orEmpty()) + kept(opened) + ticket.snapshot()

    companion object {
        private const val KEPT = "job1"
        private const val HEAD = 14
        private const val KEPT_SALE = 12
        private const val KEPT_LINE = 10

        /** What [JobCard.over] and [KhataDao.saveJob] ask of the card as it was opened, flat: how many fields, the card's own, then each line's. */
        private fun kept(o: SaleWithLines?): List<String> {
            if (o == null) return listOf("0")
            val s = o.sale
            val head = listOf(s.partyId, s.customerName, s.note, s.discountAmount, s.taxPercent, s.soldBy, s.jobState, s.jobItem, s.jobFault, s.jobPhone, s.jobDue, s.timestamp)
            val rows = o.items.flatMap { i -> listOf(i.id, i.productId, i.itemName, i.quantity, i.unit, i.rate, i.discount, i.serials, i.warrantyTill, i.taxRate) }
            return (listOf<Any?>(head.size + rows.size) + head + rows).map { it?.toString().orEmpty() }
        }

        private fun opened(id: Long, f: List<String>): SaleWithLines? {
            if (f.size < KEPT_SALE || (f.size - KEPT_SALE) % KEPT_LINE != 0) return null
            fun text(i: Int, a: List<String> = f) = a[i].ifEmpty { null }
            val sale = Sale(
                id = id, status = SaleStatus.HELD, subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, partyId = f[0].toLongOrNull(), customerName = text(1), note = text(2),
                discountAmount = f[3].toDoubleOrNull() ?: 0.0, taxPercent = f[4].toDoubleOrNull(), soldBy = f[5].toLongOrNull(), jobState = text(6), jobItem = text(7),
                jobFault = text(8), jobPhone = text(9), jobDue = f[10].toIntOrNull(), timestamp = f[11].toLongOrNull() ?: 0L
            )
            return SaleWithLines(sale, f.drop(KEPT_SALE).chunked(KEPT_LINE).map { a ->
                SaleItem(id = a[0].toLongOrNull() ?: 0L, saleId = id, productId = a[1].toLongOrNull(), itemName = a[2], quantity = a[3].toDoubleOrNull() ?: 0.0, unit = text(4, a),
                    rate = a[5].toDoubleOrNull() ?: 0.0, discount = a[6].toDoubleOrNull() ?: 0.0, serials = text(7, a), warrantyTill = a[8].toIntOrNull(), taxRate = a[9].toDoubleOrNull())
            }, emptyList())
        }

        fun restore(saved: List<String>): JobDraft? {
            if (saved.size <= HEAD || saved[0] != KEPT) return null
            val was = saved[HEAD].toIntOrNull()?.takeIf { it in 0 until saved.size - HEAD } ?: return null
            return JobDraft(saved[1].toLongOrNull() ?: 0L, saved[2].ifEmpty { null }).apply {
                item = saved[3]; fault = saved[4]; name = saved[5]; phone = saved[6]; due = saved[7].toIntOrNull(); note = saved[8]
                state = saved[9]; advance = saved[10]; method = saved[11]; advanceBefore = saved[12].toDoubleOrNull() ?: 0.0
                takenAt = saved[13].toLongOrNull()
                opened = opened(id, saved.subList(HEAD + 1, HEAD + 1 + was))
                ticket.restore(saved.drop(HEAD + 1 + was))
            }
        }

        /** The card [id] as saved, its products and shelf beside its lines; null when it is gone. */
        suspend fun of(dao: KhataDao, id: Long, products: List<Product>, onHand: Map<Long, Double?>): JobDraft? {
            val full = dao.saleWithLines(id)?.takeIf { it.sale.jobState != null && !it.sale.isDeleted } ?: return null
            val s = full.sale
            val tier = s.partyId?.let { dao.getParty(it)?.priceTier }
            val byId = products.associateBy { it.id }
            return JobDraft(id, s.saleNumber).apply {
                ticket.load(full, onHandOf = { onHand[it] }, productOf = { byId[it] }, tier = tier)
                item = s.jobItem.orEmpty(); fault = s.jobFault.orEmpty(); name = s.customerName.orEmpty(); phone = s.jobPhone.orEmpty()
                takenAt = s.timestamp; opened = full
                due = s.jobDue; note = s.note.orEmpty(); state = s.jobState ?: JobCard.RECEIVED
                advanceBefore = dao.jobAdvance(id)
                billedBy = s.uid?.let { dao.doneSaleFromHeld(it) }?.let { dao.getSale(it)?.saleNumber }
            }
        }
    }
}

/** What a customer is handed when he leaves his phone, and told when it is ready. */
object JobSlip {
    fun text(words: Words, shop: String, j: JobRow): String {
        val lines = ArrayList<String>()
        if (shop.isNotBlank()) lines += shop.trim()
        lines += words.text(W.tool_jobs) + " " + Format.ltr(j.number)
        j.customer?.let { lines += Format.name(it) }
        if (j.state == JobCard.READY && !j.isBilled) lines += words.text(W.job_ready_msg, Format.isolate(j.item.orEmpty()))
        else {
            lines += words.text(W.job_item) + ": " + j.item.orEmpty()
            j.fault?.takeIf { it.isNotBlank() }?.let { lines += words.text(W.job_fault) + ": " + it }
            j.due?.let { DayNumber.millis(it) }?.let { lines += words.text(W.job_due) + ": " + Format.dateOnly(it) }
        }
        // No price said yet is no price of nothing.
        if (Money.isPositive(j.total)) lines += words.text(W.pos_grand_total) + ": " + Format.moneyLtr(j.total)
        if (Money.isPositive(j.advance)) lines += words.text(W.job_advance_has, Format.moneyLtr(j.advance))
        if (Money.isPositive(j.total - j.advance) && Money.isPositive(j.advance)) lines += words.text(W.job_to_collect) + ": " + Format.moneyLtr(j.total - j.advance)
        return lines.joinToString("\n")
    }
}

/** A sold line's numbers and warranty in words, for a receipt and an invoice; empty for a line with neither. */
object SerialWords {
    fun lines(words: Words, i: SaleItem): List<String> = listOfNotNull(
        Serials.of(i.serials).takeIf { it.isNotEmpty() }?.let { words.text(W.serial_label) + ": " + it.joinToString(", ") { n -> Format.ltr(n) } },
        i.warrantyTill?.let { DayNumber.millis(it) }?.let { words.text(W.warranty_till, Format.dateOnly(it)) }
    )
}
