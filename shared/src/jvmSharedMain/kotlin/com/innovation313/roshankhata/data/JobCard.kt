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
     * (two devices that each add a part then both stand), a new one is added, one taken off is binned.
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
