package com.innovation313.roshankhata.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * One month's sales, ready to draw as a bar.
 *
 * [shortLabel] is what fits under a bar on a phone ("Oct"); [fullLabel] is what
 * the reader needs when they tap it and two Octobers could be meant ("Oct 2025").
 * Month names stay in English like every other date in this app, so a date read
 * on the ledger and a date read on the chart are the same word.
 */
data class MonthSale(
    val shortLabel: String,
    val fullLabel: String,
    val total: Double
)

/**
 * Everything the Sale Insights screen shows, gathered in one place.
 *
 * All of it is computed on the device from the ledger the owner already has —
 * no server, no internet, no cost. It is arithmetic over their own entries, the
 * same sums a shopkeeper would do by hand at month's end, done instantly.
 */
data class SaleInsights(
    val thisMonthTotal: Double,
    val lastMonthTotal: Double,
    /** Last month up to the same moment of the month as now (8 Nov 2026 review, M13): the fair figure to compare with. */
    val lastMonthSoFar: Double = lastMonthTotal,
    val salesCount: Int,
    val topProducts: List<ProductStat>,
    val topCustomers: List<CustomerStat>,
    val todayGiven: Double = 0.0,
    val todayReceived: Double = 0.0,
    val todayCount: Int = 0,
    /** The last 12 months, oldest first — the month just gone at the end. */
    val monthlySales: List<MonthSale> = emptyList()
) {
    /**
     * The month-on-month change as a whole percentage, or null when there is nothing
     * to compare against (no sales last month). Showing "+∞%" against a zero
     * base would be noise, not insight. The rounding is [Insights.wholePercent], the one rule the
     * assistant's trend card reads too (BC-1230).
     */
    val changePercent: Int?
        get() = if (lastMonthSoFar <= 0.0) null
        else Insights.wholePercent(((thisMonthTotal - lastMonthSoFar) / lastMonthSoFar) * 100.0)
}

object Insights {

    /**
     * THE one rule for a change shown as a whole percent (BC-1230, owner's decision 15 Dec 2026): rounded to the nearest whole
     * percent, a half away from nought (12.5 reads 13, -12.5 reads -13, 12.9 reads 13, -12.9 reads -13). The Sale Insights page
     * (phone and computer, [SaleInsights.changePercent]) and the assistant's trend card (AnswerAdvisor) both read it, so the same
     * two spans never say 12% on one and 13% on the other. The double is first cut to nine decimals so that arithmetic noise
     * (12.499999999999998 for a true 12.5) cannot tip a half the wrong way.
     */
    fun wholePercent(percent: Double): Int {
        if (percent.isNaN() || percent.isInfinite()) return 0
        val whole = java.math.BigDecimal.valueOf(Math.abs(percent)).setScale(9, java.math.RoundingMode.HALF_UP)
            .setScale(0, java.math.RoundingMode.HALF_UP).toInt()
        return if (percent < 0) -whole else whole
    }

    /**
     * Start-of-month timestamp for [monthsAgo] months back from now. monthsAgo=0
     * is the first instant of the current month, 1 is the start of last month.
     */
    /** Start-of-today timestamp (local midnight). */
    private fun todayStart(): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun monthStart(monthsAgo: Int): Long {
        val c = Calendar.getInstance()
        c.add(Calendar.MONTH, -monthsAgo)
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    /** First instant of next month — the exclusive upper bound for "this month". */
    private fun nextMonthStart(): Long {
        val c = Calendar.getInstance()
        c.add(Calendar.MONTH, 1)
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    /**
     * The last 12 months of sales, oldest first, ending with the month in
     * progress.
     *
     * Twelve small indexed sums, not one big scan: the same query the month
     * total already uses, asked twelve times. A year is the shortest window in
     * which a seasonal trade can see its own season, which is the whole point
     * of drawing it.
     */
    private suspend fun lastTwelveMonths(dao: KhataDao): List<MonthSale> {

        return (11 downTo 0).map { monthsAgo ->
            val from = monthStart(monthsAgo)
            val to = if (monthsAgo == 0) nextMonthStart() else monthStart(monthsAgo - 1)
            MonthSale(
                shortLabel = DateWords.format("MMM", from),
                fullLabel = DateWords.format("MMM yyyy", from),
                total = dao.salesTotalBetween(from, to)
            )
        }
    }

    /**
     * Gather this month's insights. A single suspend call the UI can await; each
     * query is small and indexed on timestamp.
     */
    suspend fun thisMonth(dao: KhataDao): SaleInsights {
        val thisStart = monthStart(0)
        val thisEnd = nextMonthStart()
        val lastStart = monthStart(1)
        val now = System.currentTimeMillis()

        return SaleInsights(
            thisMonthTotal = dao.salesTotalBetween(thisStart, thisEnd),
            lastMonthTotal = dao.salesTotalBetween(lastStart, thisStart),
            // Ten days into this month against all thirty of the last read "67% less" every month (M13).
            lastMonthSoFar = dao.salesTotalBetween(lastStart, minOf(lastStart + (now - thisStart), thisStart)),
            salesCount = dao.salesCountBetween(thisStart, thisEnd),
            topProducts = dao.topProductsBetween(thisStart, thisEnd, 5),
            topCustomers = dao.topCustomersBetween(thisStart, thisEnd, 3),
            // L80 (8 Nov 2026 review): the sales rule, so a walk-in ticket and a khata sale both count, as Received does.
            todayGiven = dao.salesTotalBetween(todayStart(), now + 1),
            // Money from customers and walk-ins, not a supplier's credit bill (3 Nov 2026 audit, M15).
            todayReceived = dao.customerReceivedBetween(todayStart(), now),
            todayCount = dao.entryCountBetween(todayStart(), now),
            monthlySales = lastTwelveMonths(dao)
        )
    }
}
