package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.CancellationException

/**
 * "Aaj ka kaam" (23 Dec 2026, the owner: the app's six automations as one routine): the day's work read from the book in one
 * go and put in one order, each step with what is waiting, what is already done today and the prepared place it opens.
 *
 * It is made of the automations ([Automations]) and adds no figure of its own: every count and sum here is the one the step's
 * own reading gives, so the list, the notice and the page cannot disagree. A step is never ticked by hand: the reminders are
 * ticked by this device's own list of those opened today (whether one was sent the app cannot see), the rest by the book: the cheques settled today, the low products already on an order, the expired batches
 * written off today, the drawer counted. A reading that failed is [State.FAILED], never "nothing to do".
 *
 * It keeps [Automations]' rule: it tells. It sends no message, writes no row and saves no order.
 */
object Routine {

    enum class State {
        /** Something waits for the owner now. */
        WAITING,
        /** There was work today and the book shows it done. */
        DONE,
        /** Prepared, but its hour has not come (closing the day before the evening). */
        LATER,
        /** Good to know, nothing to finish today (batches that expire in the coming weeks). Not counted. */
        NOTE,
        /** Its reading failed: said as that, with Try again. */
        FAILED
    }

    /**
     * One step. [kind] is the automation it comes from, and with it the place it opens. [waiting] and [done] are counts of the
     * same thing (people, cheques, products, batches). [detail] is that automation's own reading, for the words.
     */
    data class Step(val kind: Automations.Kind, val state: State, val waiting: Int = 0, val done: Int = 0, val detail: Detail? = null)

    /** What the words of a step are made of. Without the right to the shop's figures the sums are not here at all ([Viewer.figures]). */
    sealed interface Detail {
        /** [total] null: not this person's to see. */
        data class Collect(val names: List<String>, val likely: Int, val total: Double?) : Detail
        /** The totals null: not this person's to see. */
        data class Cheques(val received: Int, val receivedTotal: Double?, val issued: Int, val issuedTotal: Double?, val late: Int, val names: List<String>) : Detail
        /** What is still to be ordered, as the ready draft will hold it. */
        data class Reorder(val names: List<String>) : Detail
        /** The batch closest to its day (an expired one first); [expired] of them are past it. */
        data class Expiry(val expired: Int, val soon: Int, val first: ExpiringBatch?) : Detail
        /** Null sums: not this person's to see. [yesterdayOpen]: yesterday's drawer was not counted. */
        data class DayEnd(val sales: Double?, val received: Double?, val drawer: Double?, val yesterdayOpen: Boolean, val hour: Int) : Detail
    }

    /** Who looks. */
    data class Viewer(
        /** A helper's read-only phone, or a counter nobody has signed in to: no list at all (as the automations say nothing there). */
        val none: Boolean,
        /** The shop's sums ([Access.Permission.REPORTS]). */
        val figures: Boolean
    ) {
        companion object {
            /** The person at this device now; [readOnly] is the helper's phone. */
            fun now(readOnly: Boolean): Viewer = Viewer(none = readOnly || Access.locked, figures = Access.can(Access.Permission.REPORTS))
        }
    }

    /** The day's list. [done] of [total] steps that can be finished today; notes, later steps and failed readings are in neither. */
    data class Day(val steps: List<Step>) {
        val done: Int get() = steps.count { it.state == State.DONE }
        val waiting: Int get() = steps.count { it.state == State.WAITING }
        val total: Int get() = done + waiting
        /** Everything that could be done is done. False on an empty day: that one says nothing is waiting. */
        val finished: Boolean get() = total > 0 && waiting == 0 && steps.none { it.state == State.FAILED }
        /** Nothing at all to show; a failed reading is something to show. */
        val empty: Boolean get() = steps.isEmpty()
        /** The step to do now: the first that waits. */
        val next: Step? get() = steps.firstOrNull { it.state == State.WAITING }
    }

    /** The order of a day's work, the drawer last. The month's report is no step: there is nothing in the book that finishes it. */
    val ORDER = listOf(
        Automations.Kind.COLLECT, Automations.Kind.CHEQUES, Automations.Kind.REORDER, Automations.Kind.EXPIRY, Automations.Kind.DAY_END
    )

    /**
     * Reads the day for [viewer]. [remindedToday] is the device's own list of reminders opened today, [radar] the Payment
     * Radar's switch, [closingHour] the closing summary's hour ([Automations.Settings.hour]). A step with nothing waiting and
     * nothing done is left out. Reads only; call it off the main thread.
     */
    suspend fun read(
        dao: KhataDao,
        viewer: Viewer,
        remindedToday: Set<Long>,
        radar: Boolean,
        closingHour: Int = Automations.Kind.DAY_END.defaultHour,
        now: Long = System.currentTimeMillis(),
        tz: TimeZone = TimeZone.getDefault(),
        onFailed: (Automations.Kind, Throwable) -> Unit = { _, _ -> }
    ): Day {
        if (viewer.none) return Day(emptyList())
        val steps = ArrayList<Step>()
        for (kind in ORDER) {
            val step = try {
                when (kind) {
                    Automations.Kind.COLLECT -> collect(dao, viewer, remindedToday, radar, now, tz)
                    Automations.Kind.CHEQUES -> cheques(dao, viewer, now, tz)
                    Automations.Kind.REORDER -> reorder(dao, now)
                    Automations.Kind.EXPIRY -> expiry(dao, now, tz)
                    Automations.Kind.DAY_END -> dayEnd(dao, viewer, closingHour, now, tz)
                    Automations.Kind.MONTH -> null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailed(kind, e)
                Step(kind, State.FAILED)
            }
            step?.let { steps += it }
        }
        return Day(steps)
    }

    /** Waiting while anything waits, else done when something was done today, else no step. */
    private fun step(kind: Automations.Kind, waiting: Int, done: Int, detail: Detail?): Step? = when {
        waiting > 0 -> Step(kind, State.WAITING, waiting, done, detail)
        done > 0 -> Step(kind, State.DONE, 0, done, detail)
        else -> null
    }

    private suspend fun collect(dao: KhataDao, viewer: Viewer, remindedToday: Set<Long>, radar: Boolean, now: Long, tz: TimeZone): Step? {
        // Who usually pays now is the Radar's reading, the owner's or a manager's (as Follow-up itself asks).
        val c = Automations.collect(dao, remindedToday, now, tz, radar = radar && viewer.figures)
        return step(Automations.Kind.COLLECT, c.count, c.reminded, Detail.Collect(c.names, c.likely, c.total.takeIf { viewer.figures }))
    }

    private suspend fun cheques(dao: KhataDao, viewer: Viewer, now: Long, tz: TimeZone): Step? {
        val c = Automations.cheques(dao, now, tz)
        // Settled today and due by today: banked, bounced or cancelled, its work is over. One cleared before its day was never on the list.
        val from = DayMath.startOfDay(now, tz)
        val end = ChequesDue.endOfToday(now, tz)
        val settled = dao.allChequesForBackup().count {
            !it.isDeleted && it.status != ChequeStatus.PENDING && it.dueDate < end && (it.settledAt ?: Long.MIN_VALUE) in from until end
        }
        return step(Automations.Kind.CHEQUES, c.count, settled, Detail.Cheques(
            c.received, c.receivedTotal.takeIf { viewer.figures }, c.issued, c.issuedTotal.takeIf { viewer.figures }, c.late, c.names
        ))
    }

    private suspend fun reorder(dao: KhataDao, now: Long): Step? {
        val s = Automations.shelf(dao, now)
        return step(Automations.Kind.REORDER, s.lines.size, s.onOrder, Detail.Reorder(s.lines.take(3).map { it.name }))
    }

    private suspend fun expiry(dao: KhataDao, now: Long, tz: TimeZone): Step? {
        val all = Automations.expiring(dao, now)
        val expired = all.count { it.expiryDate < DayMath.startOfDay(now, tz) } // the notice's own line between "soon" and "expired"
        val writtenOff = dao.adjustmentsBetween(DayMath.startOfDay(now, tz), ChequesDue.endOfToday(now, tz), 1_000)
            .filter { it.reason == AdjustReason.EXPIRED }.map { it.billItemId ?: it.id }.distinct().size
        val detail = Detail.Expiry(expired, all.size - expired, all.firstOrNull())
        // Only an expired batch on the shelf is work for today; one that expires in the coming weeks would stand unticked for two months.
        return step(Automations.Kind.EXPIRY, expired, writtenOff, detail)
            ?: if (all.isEmpty()) null else Step(Automations.Kind.EXPIRY, State.NOTE, detail = detail)
    }

    private suspend fun dayEnd(dao: KhataDao, viewer: Viewer, closingHour: Int, now: Long, tz: TimeZone): Step? {
        val d = Automations.dayEnd(dao, now, tz)
        val yesterday = !d.counted && LedgerAlerts.yesterdayOpen(dao, now, tz)
        val detail = Detail.DayEnd(
            d.sales.takeIf { viewer.figures }, d.received.takeIf { viewer.figures }, d.drawer.takeIf { viewer.figures }, yesterday, closingHour
        )
        val hour = Calendar.getInstance(tz).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return when {
            d.counted -> Step(Automations.Kind.DAY_END, State.DONE, 0, 1, detail)
            yesterday || (d.moved && hour >= closingHour) -> Step(Automations.Kind.DAY_END, State.WAITING, 1, 0, detail)
            d.moved -> Step(Automations.Kind.DAY_END, State.LATER, detail = detail)
            else -> null
        }
    }

    /**
     * The bell's rows this list already says, so one page never says a thing twice: the row's kind is a step here that could be
     * read. A row whose step is missing or failed stays (a late payer without a phone, a shelf that could not be read).
     */
    fun says(day: Day, kind: LedgerAlerts.Kind): Boolean = when (kind) {
        LedgerAlerts.Kind.CHEQUE -> Automations.Kind.CHEQUES
        LedgerAlerts.Kind.STOCK -> Automations.Kind.REORDER
        LedgerAlerts.Kind.EXPIRING -> Automations.Kind.EXPIRY
        LedgerAlerts.Kind.DRAWER -> Automations.Kind.DAY_END
        LedgerAlerts.Kind.PLAN, LedgerAlerts.Kind.BILL, LedgerAlerts.Kind.CASHFLOW, LedgerAlerts.Kind.SYNC -> null
    }?.let { k -> has(day, k) } ?: false

    /** The same for "N customers pay late" (its count is the platform's row, not [LedgerAlerts]'). */
    fun saysLate(day: Day): Boolean = has(day, Automations.Kind.COLLECT)

    private fun has(day: Day, kind: Automations.Kind) = day.steps.any { it.kind == kind && it.state != State.FAILED }
}
