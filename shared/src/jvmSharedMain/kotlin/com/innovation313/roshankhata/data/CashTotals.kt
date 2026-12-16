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

    /** (Money in, Money out) of every live row up to [now]: [KhataDao.cashbookTotalOver] over [0, now + 1). */
    suspend fun soFar(dao: KhataDao, now: Long = System.currentTimeMillis()): Pair<Double, Double> =
        dao.cashbookTotalOver(true, 0L, now + 1) to dao.cashbookTotalOver(false, 0L, now + 1)

    /** [soFar], read again whenever the cashbook changes and once a [tick] while the screen is open. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(dao: KhataDao, tick: Long = TICK_MS, clock: () -> Long = { System.currentTimeMillis() }): Flow<Pair<Double, Double>> =
        combine(dao.observeCashIncome(), dao.observeCashExpense(), flow { var n = 0L; while (true) { emit(n++); delay(tick) } }) { _, _, _ -> Unit }
            .mapLatest { soFar(dao, clock()) }
            .distinctUntilChanged()
}
