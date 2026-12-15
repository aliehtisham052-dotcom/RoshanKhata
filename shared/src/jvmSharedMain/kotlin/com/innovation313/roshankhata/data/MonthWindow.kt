package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.TimeZone

/**
 * THE one rule for "this month" of what has been done in the shop (the sales, the invoices made), D15-19 (BC-1300, BC-1302;
 * 16 Dec 2026, engine batch E side): the first moment of the month up to now, [first, now + 1), the same as "last month so far",
 * which the comparison already cut at the same moment of last month. An entry or an invoice dated later this month (post-dated),
 * or in a month still to come, is in no "this month" figure until its time comes.
 *
 * Every reader of this month's sales or invoice money asks this object, never a calendar of its own: the Sale Insights page (phone
 * InsightsActivity and computer InsightsPane through [Insights.thisMonth]: the month's figure, its count, its best goods and
 * customers, the bar of the month in progress), the assistant's trend card ([HudhudWhyAsk.spans]), its month sale card, its
 * comparisons, its best goods and a product's sold quantity, its invoices card, the sales report's Month period
 * (screens/SalesReportScreen periodWindow) and the computer's Documents page ("this month's" invoice money, RecordsPanes).
 *
 * Invented example: on 10 March a sale of 2,000.00 dated 20 March and an invoice of 3,000.00 dated 5 April are in no "this month"
 * figure; on 20 March the sale comes in, on 5 April the invoice is April's.
 *
 * Not here (BC-1360): the month's profit (Profit.thisMonth and its card) and the other cards that read the calendar month through
 * Hudhud.span still take the whole month; a month that is over is always the whole month.
 */
object MonthWindow {

    /** The first moment of the month [monthsBack] months before the one [now] is in (0 = this month), in [tz]. */
    fun startOf(now: Long, tz: TimeZone = TimeZone.getDefault(), monthsBack: Int = 0): Long =
        Calendar.getInstance(tz).apply {
            timeInMillis = now
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -monthsBack)
        }.timeInMillis

    /** This month so far: [first moment of the month, now + 1). The moment of reading is in it, the next millisecond is not. */
    fun thisMonth(now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long> =
        startOf(now, tz) to now + 1

    /** The whole of last month: [its first moment, this month's first moment). */
    fun lastMonth(now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long> =
        startOf(now, tz, 1) to startOf(now, tz)

    /**
     * Last month so far: last month from its first moment for as long as this month has run ([thisMonth]'s length), never past
     * the end of last month (the 31st of March reads all of February). The fair figure to set beside this month so far.
     */
    fun lastMonthSoFar(now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        val (start, end) = thisMonth(now, tz)
        val (lastStart, lastEnd) = lastMonth(now, tz)
        return lastStart to minOf(lastStart + (end - start), lastEnd)
    }

    /** Whether a moment [at] is in this month as the rule reads it. */
    fun inThisMonth(at: Long, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Boolean =
        thisMonth(now, tz).let { (from, to) -> at >= from && at < to }

    /**
     * The span of what was DONE over [window], as the assistant reads it: this month is [thisMonth]; every other window is
     * [Hudhud.span]'s own. For a span of sales or invoices only: a due date or a promise later this month is not done, but it is
     * due this month, so a reader of what is DUE keeps Hudhud.span.
     */
    fun done(window: VoiceQuestion.Window, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Pair<Long, Long> =
        if (window == VoiceQuestion.Window.THIS_MONTH) thisMonth(now, tz) else Hudhud.span(window, now, tz)
}
