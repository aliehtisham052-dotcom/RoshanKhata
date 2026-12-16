// BC-1300 and BC-1302 (D15-19, fixed 16 Dec 2026, engine batch E side): ONE rule for "this month" of what was done (the sales, the invoices
// made), the month start up to now, the same as last month so far: MonthWindow. Plain Kotlin, no Room: it runs in the shared harness. The
// readers' sums over a book are AnswerFiguresInsightsTest#theMonthIsTheMonthStartUpToNowOnThePageTheCardsAndTheDocumentsPage (Room, CI).
package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class HudhudMonthWindowTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val karachi: TimeZone = TimeZone.getTimeZone("Asia/Karachi")

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, tz: TimeZone = utc, ms: Long = 0L): Long =
        Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, h, 0, 0) }.timeInMillis + ms

    /** Invented: on 10 March 2027 at noon a sale dated 20 March and an invoice dated 5 April are in no "this month" figure. */
    @Test
    fun thisMonthIsTheMonthStartUpToNow() {
        val now = at(2027, 3, 10, 12)
        assertEquals(at(2027, 3, 1) to now + 1, MonthWindow.thisMonth(now, utc))
        assertFalse("a sale dated 20 March is not in it yet", MonthWindow.inThisMonth(at(2027, 3, 20, 10), now, utc))
        assertFalse("an invoice dated 5 April is not", MonthWindow.inThisMonth(at(2027, 4, 5, 10), now, utc))
        assertTrue("the moment of reading is in it", MonthWindow.inThisMonth(now, now, utc))
        assertFalse("a millisecond after is not", MonthWindow.inThisMonth(now + 1, now, utc))
        assertTrue("the first moment of the month is", MonthWindow.inThisMonth(at(2027, 3, 1), now, utc))
        assertFalse("the last millisecond of February is not", MonthWindow.inThisMonth(at(2027, 3, 1) - 1, now, utc))
        // On 20 March the sale comes in.
        assertTrue(MonthWindow.inThisMonth(at(2027, 3, 20, 10), at(2027, 3, 20, 10), utc))
    }

    @Test
    fun lastMonthSoFarIsCutAtTheSameMomentAndNeverPastItsEnd() {
        val now = at(2027, 3, 10, 12)
        assertEquals(at(2027, 2, 1) to at(2027, 3, 1), MonthWindow.lastMonth(now, utc))
        assertEquals("as long as this month has run, the moment of reading included", at(2027, 2, 1) to at(2027, 2, 10, 12, ms = 1L),
            MonthWindow.lastMonthSoFar(now, utc))
        // 31 March is longer than February: the whole of February, never into March.
        assertEquals(at(2027, 2, 1) to at(2027, 3, 1), MonthWindow.lastMonthSoFar(at(2027, 3, 31, 23), utc))
        // The first moment of a month: one millisecond of each.
        assertEquals(at(2027, 2, 1) to at(2027, 2, 1, ms = 1L), MonthWindow.lastMonthSoFar(at(2027, 3, 1), utc))
        // January's last month is December of the year before.
        assertEquals(at(2026, 12, 1), MonthWindow.lastMonth(at(2027, 1, 15), utc).first)
        // The shop's own zone: Karachi's month starts at its own midnight.
        assertEquals(at(2027, 3, 1, tz = karachi), MonthWindow.thisMonth(at(2027, 3, 10, 12, karachi), karachi).first)
    }

    /** The trend card's two spans ARE the month rule (it read them before the fix too; now from the one place). */
    @Test
    fun theTrendCardsSpansAreTheMonthRule() {
        val now = at(2027, 3, 10, 12)
        val s = HudhudWhyAsk.spans(VoiceQuestion.Window.THIS_MONTH, now, utc)!!
        assertEquals(MonthWindow.thisMonth(now, utc), s.now)
        assertEquals(MonthWindow.lastMonthSoFar(now, utc), s.before)
        assertTrue(s.soFar)
        assertEquals(MonthWindow.thisMonth(now, utc), MonthWindow.done(VoiceQuestion.Window.THIS_MONTH, now, utc))
        assertEquals("today is the day so far (BC-1361)", MonthWindow.today(now, utc), MonthWindow.done(VoiceQuestion.Window.TODAY, now, utc))
        // A span that is over is the assistant's own whole span; a running one (this week, the last six months, this year, the whole
        // book) ends at now, as today and this month do (D15-25, BC-1410).
        for (w in VoiceQuestion.Window.values()) {
            val span = Hudhud.span(w, now, utc)
            val running = span.first <= now && now < span.second
            assertEquals(w.name, if (running) span.first to now + 1 else span, MonthWindow.done(w, now, utc))
        }
        for (w in listOf(VoiceQuestion.Window.YESTERDAY, VoiceQuestion.Window.LAST_WEEK, VoiceQuestion.Window.LAST_MONTH, VoiceQuestion.Window.LAST_YEAR)) {
            assertEquals("over: whole, ${w.name}", Hudhud.span(w, now, utc), MonthWindow.done(w, now, utc))
        }
    }

    /**
     * BC-1410 (money; D15-25, 16 Dec 2026): every RUNNING span of what was done ends at now. Invented: at noon on 10 March 2027 a sale of
     * 2,000.00 dated 20 March and one of 700.00 dated tonight are in no figure of this week, this year, the last six months or the whole
     * book until their time comes; what is DUE keeps Hudhud.span. The pages' running windows (the Khata Report's today, week, month and all)
     * end at the moment they are read ([MonthWindow.doneUpTo]); the owner's own days are whole.
     */
    @Test
    fun everyRunningSpanOfWhatWasDoneEndsAtNow() {
        val now = at(2027, 3, 10, 12)
        val at20 = at(2027, 3, 20, 10)
        val tonight = at(2027, 3, 10, 18)
        for (w in listOf(VoiceQuestion.Window.THIS_WEEK, VoiceQuestion.Window.LAST_6_MONTHS, VoiceQuestion.Window.THIS_YEAR, VoiceQuestion.Window.ALL_TIME)) {
            val (from, to) = MonthWindow.done(w, now, utc)
            assertEquals(w.name, now + 1, to)
            assertFalse("${w.name}: tonight's sale is not done yet", tonight >= from && tonight < to)
            assertFalse("${w.name}: the 20th's sale is not done yet", at20 >= from && at20 < to)
        }
        assertEquals("this year from 1 January", at(2027, 1, 1), MonthWindow.done(VoiceQuestion.Window.THIS_YEAR, now, utc).first)
        assertEquals("the whole book from the first moment", 0L, MonthWindow.done(VoiceQuestion.Window.ALL_TIME, now, utc).first)
        // A span named outright that is running (this year's March, said as "March") is so far too.
        assertEquals(at(2027, 3, 1) to now + 1, MonthWindow.soFar(at(2027, 3, 1) to at(2027, 4, 1), now, utc))
        // The pages: an open end or one past now is read up to now, inclusive (the Khata Report's both-ends-in window).
        assertEquals(now, MonthWindow.doneUpTo(null, now))
        assertEquals(now, MonthWindow.doneUpTo(at(2027, 3, 10, 23), now))
        assertEquals(at(2027, 3, 9, 23), MonthWindow.doneUpTo(at(2027, 3, 9, 23), now))
    }

    /**
     * BC-1361 (16 Dec 2026, batch G figures): "today" of what was done is the day so far, [midnight, now + 1), as Insights' 'Given today'
     * (F92). Invented: at 10:00 on 10 March 2027 a sale of 700.00 dated 18:00 today is in no "today" figure until 18:00. A day or a month
     * named outright that is today or this month reads the same ([MonthWindow.soFar]); any other is whole.
     */
    @Test
    fun todayIsTheDaySoFarAndANamedTodayOrThisMonthReadsSo() {
        val now = at(2027, 3, 10, 10)
        assertEquals(at(2027, 3, 10) to now + 1, MonthWindow.today(now, utc))
        val (from, to) = MonthWindow.today(now, utc)
        val at18 = at(2027, 3, 10, 18)
        assertFalse("a sale dated 18:00 is not in today at 10:00", at18 >= from && at18 < to)
        assertTrue("the moment of reading is", now >= from && now < to)
        assertEquals(at(2027, 3, 10, tz = karachi), MonthWindow.today(at(2027, 3, 10, 10, karachi), karachi).first)
        // Named outright: today's whole day and this whole month are read so far; yesterday and last month stay whole.
        assertEquals(MonthWindow.today(now, utc), MonthWindow.soFar(Hudhud.span(VoiceQuestion.Window.TODAY, now, utc), now, utc))
        assertEquals(MonthWindow.thisMonth(now, utc), MonthWindow.soFar(Hudhud.span(VoiceQuestion.Window.THIS_MONTH, now, utc), now, utc))
        val yesterday = Hudhud.span(VoiceQuestion.Window.YESTERDAY, now, utc)
        assertEquals(yesterday, MonthWindow.soFar(yesterday, now, utc))
        val lastMonth = Hudhud.span(VoiceQuestion.Window.LAST_MONTH, now, utc)
        assertEquals(lastMonth, MonthWindow.soFar(lastMonth, now, utc))
    }

    /**
     * BC-1360 and BC-1361: every assistant card of what was DONE today or this month asks the rule, never Hudhud.span(TODAY / THIS_MONTH)
     * whole; the readers of what is DUE keep the whole day (the bell's rule). Read from the source, as the readers below.
     */
    @Test
    fun everyReaderOfWhatWasDoneAsksTheRuleAndTheDueReadersKeepTheWholeDay() {
        val facts = text(data + "AnswerFacts.kt")
        val counter = text(data + "AnswerCounterFacts.kt")
        val book = text(data + "AnswerBook.kt")
        val profit = text(data + "Profit.kt")
        fun count(hay: String, needle: String) = Regex(Regex.escape(needle)).findAll(hay).count()
        assertTrue("the month's profit (Insights, both platforms)", profit.contains("MonthWindow.thisMonth(now, tz).let { (from, to) -> between(dao, from, to) }"))
        assertTrue("the assistant's month profit", book.contains("MonthWindow.done(window, context.now()).let { (from, to) -> Profit.between(dao, from, to) }"))
        assertTrue("today's sale card", book.contains("val (dayStart, dayEnd) = MonthWindow.today(context.now())"))
        assertTrue("a day or a month named", book.contains("private fun soFar(span: Pair<Long, Long>, context: AnswerEnv): Pair<Long, Long> = MonthWindow.soFar(span, context.now())"))
        assertEquals("no whole calendar month in a book card", 0, count(facts + counter, "Hudhud.span(VoiceQuestion.Window.THIS_MONTH"))
        assertEquals("money in and the activity card", 2, count(facts, "over?.span?.let { MonthWindow.soFar(it, c.now()) } ?: MonthWindow.done(w, c.now())"))
        assertTrue("the cashbook and expenses", facts.contains("if (!reports()) return ownerOnly(c, label)\n        val (from, to) = MonthWindow.done(w, c.now())\n        val open = ScreenId.CASHBOOK"))
        assertTrue("entries counted", facts.contains("= MonthWindow.done(window ?: VoiceQuestion.Window.TODAY, c.now())"))
        assertEquals("the counter cards", 0, count(counter, "Hudhud.span(w, c.now())"))
        // What is due today keeps the whole day: a cheque, an invoice, a plan or a bill due at 18:00 is due today at 10:00.
        assertEquals(4, count(facts, "val endOfToday = Hudhud.span(VoiceQuestion.Window.TODAY, c.now()).second"))
    }

    // ------------------------------------------------------------------------------------------------ every reader asks the rule

    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "shared/src/jvmSharedMain").isDirectory && File(it, "desktop/src/main/kotlin").isDirectory }

    private fun text(rel: String) = File(root, rel).readText().replace("\r\n", "\n")
    private val data = "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/"

    @Test
    fun everyReaderOfThisMonthsSalesAndInvoicesAsksTheRule() {
        val insights = text(data + "Insights.kt")
        assertTrue(insights.contains("val (thisStart, thisEnd) = MonthWindow.thisMonth(now, tz)"))
        assertTrue(insights.contains("MonthWindow.lastMonthSoFar(now, tz)"))
        assertTrue("the bar of the month in progress", insights.contains("if (monthsAgo == 0) MonthWindow.thisMonth(now, tz).second"))
        assertFalse("no calendar month of its own", insights.contains("nextMonthStart"))
        assertTrue(text(data + "HudhudWhyAsk.kt").contains("MonthWindow.thisMonth(now, tz), MonthWindow.lastMonthSoFar(now, tz)"))
        val book = text(data + "AnswerBook.kt")
        assertTrue("this month's sale figure", book.contains("val (monthStart, monthEnd) = MonthWindow.thisMonth(context.now())"))
        assertTrue("this month's sale and profit card", book.contains("val (from, to) = MonthWindow.done(window, context.now())\n        return when (measure)"))
        assertTrue("a comparison's sales", book.contains("Hudhud.Measure.SALES -> MonthWindow.done(a.window, context.now())"))
        val facts = text(data + "AnswerFacts.kt")
        assertTrue("the invoices card", facts.contains("if (window == null) from to to else MonthWindow.done(window, c.now())"))
        assertEquals("the best goods, a product's sold quantity, the cashbook and returns (BC-1360/1361)", 4, Regex("""val \(from, to\) = MonthWindow\.done\(w, c\.now\(\)\)""").findAll(facts).count())
        assertTrue("the Documents page's money", text(data + "Invoice.kt").contains("it.isInvoiceMade() && MonthWindow.inThisMonth(it.invoiceDate, now, tz)"))
        val desk = text("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/RecordsPanes.kt")
        assertTrue(desk.contains("InvoiceSummary.monthMoney(thisMonth)"))
        assertFalse("no sum of its own with no upper bound", desk.contains("thisMonth.filter { it.isInvoiceMade() }.sumOf"))
        assertTrue("the sales report's Month", text("shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/screens/SalesReportScreen.kt")
            .contains("ReportPeriod.MONTH -> com.innovation313.roshankhata.data.MonthWindow.thisMonth(now).first"))
        // The page on both platforms reads Insights.thisMonth.
        assertTrue(text("app/src/main/java/com/innovation313/roshankhata/InsightsActivity.kt").contains("Insights.thisMonth(dao)"))
        assertTrue(text("desktop/src/main/kotlin/com/innovation313/roshankhata/desktop/InsightsPane.kt").contains("Insights.thisMonth(dao)"))
    }
}
