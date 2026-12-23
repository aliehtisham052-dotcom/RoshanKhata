package com.innovation313.roshankhata.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

/** Entries given to customers with only an amount written, no goods ([KhataDao.amountOnlySalesBetween]): how many, and their sum. */
data class AmountOnlySales(val count: Int = 0, val total: Double = 0.0) {
    val any: Boolean get() = count > 0
}

/**
 * Everything the Sale Insights screen shows, gathered in one place.
 *
 * All of it is computed on the device from the ledger the owner already has —
 * no server, no internet, no cost. It is arithmetic over their own entries, the
 * same sums a shopkeeper would do by hand at month's end, done instantly.
 */
data class SaleInsights(
    /** This month so far ([MonthWindow.thisMonth], D15-19): the month start up to the moment of reading. */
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
    /** The last 12 months, oldest first; the month in progress, so far (MonthWindow), at the end. */
    val monthlySales: List<MonthSale> = emptyList(),
    /** What of [thisMonthTotal] was written as an amount only: the Sales & purchase register leaves it out and says so (BC-2508). */
    val amountOnly: AmountOnlySales = AmountOnlySales()
) {
    /**
     * This month's sales that name their goods: the Sales & purchase register's own total. Beside [amountOnly] on the page, two
     * figures with two names that make [thisMonthTotal] (the owner, 23 Dec 2026, BC-2903).
     */
    val goodsSales: Double get() = Money.round(thisMonthTotal - amountOnly.total)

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

    /** Start-of-today timestamp (local midnight) of the day [now] is in. */
    private fun todayStart(now: Long, tz: TimeZone): Long {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = now
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    /**
     * The last 12 months of sales, oldest first, ending with the month in
     * progress, which is this month SO FAR ([MonthWindow.thisMonth], D15-19): its bar is the page's month figure.
     *
     * Twelve small indexed sums, not one big scan: the same query the month
     * total already uses, asked twelve times. A year is the shortest window in
     * which a seasonal trade can see its own season, which is the whole point
     * of drawing it.
     */
    private suspend fun lastTwelveMonths(dao: KhataDao, now: Long, tz: TimeZone): List<MonthSale> {

        return (11 downTo 0).map { monthsAgo ->
            val from = MonthWindow.startOf(now, tz, monthsAgo)
            val to = if (monthsAgo == 0) MonthWindow.thisMonth(now, tz).second else MonthWindow.startOf(now, tz, monthsAgo - 1)
            MonthSale(
                shortLabel = DateWords.format("MMM", from),
                fullLabel = DateWords.format("MMM yyyy", from),
                total = dao.salesTotalBetween(from, to)
            )
        }
    }

    /**
     * Gather this month's insights. A single suspend call the UI can await; each
     * query is small and indexed on timestamp. "This month" is the one rule [MonthWindow.thisMonth] (D15-19, BC-1300): the month
     * start up to now, the same as last month so far, so a sale dated later this month is in no figure here until its day, and
     * the page says what the assistant's trend card says. [now] and [tz] are the clock's (a test gives its own).
     */
    suspend fun thisMonth(dao: KhataDao, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): SaleInsights {
        val (thisStart, thisEnd) = MonthWindow.thisMonth(now, tz)
        val (lastStart, lastEnd) = MonthWindow.lastMonth(now, tz)
        val (_, soFarEnd) = MonthWindow.lastMonthSoFar(now, tz)
        val today = todayStart(now, tz)

        return SaleInsights(
            thisMonthTotal = dao.salesTotalBetween(thisStart, thisEnd),
            lastMonthTotal = dao.salesTotalBetween(lastStart, lastEnd),
            // Ten days into this month against all thirty of the last read "67% less" every month (M13).
            lastMonthSoFar = dao.salesTotalBetween(lastStart, soFarEnd),
            salesCount = dao.salesCountBetween(thisStart, thisEnd),
            topProducts = dao.topProductsBetween(thisStart, thisEnd, 5),
            topCustomers = dao.topCustomersBetween(thisStart, thisEnd, 3),
            // L80 (8 Nov 2026 review): the sales rule, so a walk-in ticket and a khata sale both count, as Received does.
            todayGiven = dao.salesTotalBetween(today, now + 1),
            // Money from customers and walk-ins, not a supplier's credit bill (3 Nov 2026 audit, M15).
            // The day so far with the moment of reading, as 'Given today' and the assistant's cards (BC-1413, 16 Dec 2026).
            todayReceived = dao.customerReceivedBetween(today, now + 1),
            todayCount = dao.entryCountBetween(today, now + 1),
            monthlySales = lastTwelveMonths(dao, now, tz),
            amountOnly = dao.amountOnlySalesBetween(thisStart, thisEnd)
        )
    }
}
