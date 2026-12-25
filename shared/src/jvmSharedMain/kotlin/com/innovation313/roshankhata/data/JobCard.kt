package com.innovation313.roshankhata.data

/**
 * A job card (schema 47): a phone left to be mended, cloth to be stitched — who left it, what is to be done, for which day,
 * the parts and the labour, the advance, and how far the work is.
 *
 * IT IS A HELD TICKET with a [Sale.jobState], so nothing new holds goods or money: its lines are sale lines that no stock sum and
 * no report counts until its bill is rung up. The bill is an ordinary counter ticket made from it ([Sale.heldUid]), under every
 * rule a held ticket has: two devices cannot bill one job twice.
 *
 * BILLED IS NOT WRITTEN on the card: it is "a done ticket came from this one" ([JobRow.saleId]). Void that ticket and the job is
 * open again by itself.
 *
 * THE ADVANCE is a khata "I got" of the customer from the day it is taken ([Sale.jobAdvanceId]) and is written nowhere else, so an
 * advance needs a customer's account: a name typed on the card becomes one. The bill is charged in full and the account nets the two.
 * Example: 500 taken, a bill of 2,000: the customer owes 1,500. A job called off leaves the 500 as his credit.
 */
object JobCard {
    const val RECEIVED = "received"
    const val WORKING = "working"
    const val READY = "ready"
    /** Handed back without a bill: not worth mending, or called off. */
    const val CLOSED = "closed"
    val STATES = listOf(RECEIVED, WORKING, READY, CLOSED)

    const val PREFIX = "J-"
    fun number(highest: Int): String = PREFIX + "%06d".format(Digits.FIGURES, highest + 1) + NumberMark.suffix()

    /** Why a card is not saved, for the screen's words. */
    enum class Problem { NO_ITEM, NO_CUSTOMER, BAD_LINE, BAD_ADVANCE, BILLED, GONE }
    class Refused(val problem: Problem) : IllegalArgumentException("job refused: $problem")

    /**
     * The lines of [now] set beside the card's lines as saved ([was]), so a card is corrected in place: a line kept keeps its row
     * (two devices that each add a part apart then both stand, and live sync adds the card up again), a new one is added, one taken off is binned.
     */
    fun match(was: List<SaleItem>, now: List<SaleItem>): Triple<List<SaleItem>, List<SaleItem>, List<SaleItem>> {
        val free = was.toMutableList()
        val changed = ArrayList<SaleItem>()
        val added = ArrayList<SaleItem>()
        now.forEachIndexed { i, l ->
            val old = free.firstOrNull { l.id != 0L && it.id == l.id }
                ?: free.firstOrNull { l.id == 0L && it.productId == l.productId && it.itemName == l.itemName }
            if (old == null) added += l.copy(id = 0, lineNo = i)
            else { free -= old; changed += l.copy(id = old.id, uid = old.uid, saleId = old.saleId, lineNo = i, isDeleted = false) }
        }
        return Triple(changed, added, free)
    }

    private fun text(s: String?) = s?.trim()?.takeIf { it.isNotEmpty() }
    private fun <T> pick(opened: T, form: T, now: T): T = if (opened == form) now else form

    /** What a form says of the card's own fields over the card as it stands [now]: only what differs from the card it [opened] with (BC-3845). */
    fun over(opened: Sale, form: Sale, now: Sale): Sale {
        val moved = opened.partyId != form.partyId || text(opened.customerName) != text(form.customerName)
        return form.copy(
            partyId = if (moved) form.partyId else now.partyId, customerName = if (moved) form.customerName else now.customerName,
            note = pick(text(opened.note), text(form.note), now.note), discountAmount = pick(opened.discountAmount, form.discountAmount, now.discountAmount),
            taxPercent = pick(opened.taxPercent, form.taxPercent, now.taxPercent), soldBy = pick(opened.soldBy, form.soldBy, now.soldBy),
            jobState = pick(opened.jobState, form.jobState, now.jobState), jobItem = pick(text(opened.jobItem), text(form.jobItem), now.jobItem),
            jobFault = pick(text(opened.jobFault), text(form.jobFault), now.jobFault), jobPhone = pick(text(opened.jobPhone), text(form.jobPhone), now.jobPhone),
            jobDue = pick(opened.jobDue, form.jobDue, now.jobDue)
        )
    }

    private fun sameText(a: SaleItem, b: SaleItem) = a.quantity == b.quantity && a.rate == b.rate && a.discount == b.discount && a.unit == b.unit &&
        a.serials == b.serials && a.warrantyTill == b.warrantyTill && a.taxRate == b.taxRate

    /**
     * A form's lines over the card as it stands [now], when the form opened with [opened] (BC-3845): a part the other device added meanwhile
     * stays, one it took off stays off unless it was changed here, and a line not touched on the form is left as it stands.
     */
    fun over(opened: List<SaleItem>, form: List<SaleItem>, now: List<SaleItem>): List<SaleItem> {
        val free = opened.toMutableList()
        val out = ArrayList<SaleItem>()
        for (l in form) {
            val o = free.firstOrNull { it.productId == l.productId && it.itemName == l.itemName && sameText(it, l) }
                ?: free.firstOrNull { it.productId == l.productId && it.itemName == l.itemName }
            if (o == null) { out += l; continue }
            free -= o
            val s = now.firstOrNull { it.id == o.id }
            if (sameText(o, l)) { if (s != null) out += s } else out += l.copy(id = s?.id ?: 0)
        }
        return out + now.filter { s -> opened.none { it.id == s.id } }
    }

    /** Open cards by the day they were promised for, the late ones first; then those with no day; the finished last, newest first. */
    fun sorted(rows: List<JobRow>): List<JobRow> = rows.sortedWith(
        compareBy<JobRow> { it.isDone }.thenBy { if (it.isDone) 0 else it.due ?: Int.MAX_VALUE }.thenByDescending { it.takenAt }
    )
}

/** A job card as the list shows it. */
data class JobRow(
    val id: Long,
    val number: String,
    val partyId: Long?,
    val customer: String?,
    val phone: String?,
    val item: String?,
    val fault: String?,
    val state: String,
    val due: Int?,
    val takenAt: Long,
    val total: Double,
    /** The advance as the khata has it today: an entry corrected or binned there is so here. */
    val advance: Double,
    /** The done ticket made from it, and its number; null while it is open. */
    val saleId: Long?,
    val saleNumber: String?
) {
    val isBilled: Boolean get() = saleId != null
    val isDone: Boolean get() = isBilled || state == JobCard.CLOSED
    fun isLate(today: Int): Boolean = !isDone && state != JobCard.READY && due != null && due < today
}
