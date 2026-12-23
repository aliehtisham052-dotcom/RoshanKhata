package com.innovation313.roshankhata.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest

/**
 * The whole cashbook's Money in and Money out as the Cashbook screen (phone CashbookActivity, computer CashbookPane), the computer's
 * Home and the assistant's whole-book cashbook card say them (F19): every live row up to now, [0, now + 1) (D15-25, BC-1414 fixed
 * 16 Dec 2026). They added every live row, those dated ahead included, so an expense of 300.30 dated tonight was in Money out at noon.
 * Invented: rent 1,000.00 this morning and tea 300.30 dated tonight: Money out 1,000.00 at noon, 1,300.30 from tonight.
 */
object CashTotals {

    /** How often an open screen reads again, so a row dated ahead comes in when its time comes without any change to the book. */
    const val TICK_MS = 60_000L

    /** The Cashbook's periods, in the order of its chips (23 Dec 2026, BC-2950); it opens on ALL, as it always did. */
    val PERIODS = listOf(PartyWhen.TODAY, PartyWhen.THIS_WEEK, PartyWhen.THIS_MONTH, PartyWhen.ALL)

    /** [period]'s first moment (null: the whole book). The week starts where the shop's country starts it ([PartyWhen.window]). */
    fun start(period: PartyWhen, now: Long = System.currentTimeMillis()): Long? = period.window(now)?.first

    /** (Money in, Money out) of every live row of [period] up to [now]: [KhataDao.cashbookTotalOver] over [start, now + 1). */
    suspend fun soFar(dao: KhataDao, now: Long = System.currentTimeMillis(), period: PartyWhen = PartyWhen.ALL): Pair<Double, Double> {
        val from = start(period, now) ?: 0L
        return dao.cashbookTotalOver(true, from, now + 1) to dao.cashbookTotalOver(false, from, now + 1)
    }

    /** [soFar], read again whenever the cashbook changes and once a [tick] while the screen is open: at midnight Today is the new day. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(
        dao: KhataDao, tick: Long = TICK_MS, period: PartyWhen = PartyWhen.ALL, clock: () -> Long = { System.currentTimeMillis() }
    ): Flow<Pair<Double, Double>> =
        combine(dao.observeCashIncome(), dao.observeCashExpense(), ticks(tick)) { _, _, _ -> Unit }
            .mapLatest { soFar(dao, clock(), period) }
            .distinctUntilChanged()

    /** The newest [limit] rows as [period]'s list ([CashPage.of]), again on a change and once a [tick]. */
    fun observePage(
        dao: KhataDao, limit: Int, period: PartyWhen, tick: Long = TICK_MS, clock: () -> Long = { System.currentTimeMillis() }
    ): Flow<CashPage> =
        combine(dao.observeCashPage(limit), ticks(tick)) { rows, _ -> CashPage.of(rows, limit, period, clock()) }.distinctUntilChanged()

    private fun ticks(every: Long): Flow<Long> = flow { var n = 0L; while (true) { emit(n++); delay(every) } }
}

/**
 * The Cashbook's list for a period: the [rows] shown, cut from the newest [read] rows of the book (the screen's window, [ListWindow]);
 * [ahead]: how many newer rows, dated after today, were left out before the first one; [whole]: no row of the period is still unread.
 */
data class CashPage(val rows: List<CashEntry>, val read: Int, val ahead: Int, val whole: Boolean) {
    companion object {
        /**
         * [page]: the newest [limit] rows, newest first. A row dated later today stays in Today's list, as in the whole book's, and
         * its money is counted when its time comes ([CashTotals]). One dated tomorrow is in the whole book's list only.
         */
        fun of(page: List<CashEntry>, limit: Int, period: PartyWhen, now: Long): CashPage {
            val from = CashTotals.start(period, now) ?: return CashPage(page, page.size, 0, page.size < limit)
            val end = PartyWhen.TODAY.window(now)!!.last
            val rows = page.filter { it.timestamp in from..end }
            return CashPage(rows, page.size, page.count { it.timestamp > end }, page.size < limit || page.last().timestamp < from)
        }
    }
}
