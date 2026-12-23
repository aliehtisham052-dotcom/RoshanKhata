package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.TallyOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Wave 2 through the front door (4 Dec 2026, BC-695..BC-705; docs/answers-wave2-04dec2026.md): the owner's D61 people-who-owe and
 * threshold counts, D62 staff, D63 cheques, D58 limits and D60 the cheapest supplier, each read by Hudhud.understand end to end (C0's
 * pattern N6), and the pure arithmetic behind their cards ([HudhudRanks]). Invented names only (lesson 80, D46.3).
 */
class HudhudWaveTwoTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Nasir Traders"),
        Hudhud.Name(4, "Javed Gondal"))
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"), Hudhud.Name(102, "Sulphur"))
    private val staff = listOf(Hudhud.Name(500, "Waseem"), Hudhud.Name(501, "Javed"))

    private fun read(s: String, before: Ask? = null): Ask = Hudhud.understand(s, names, emptyList(), null, goods, before, staff)
    private fun owing(amount: Double? = null, above: Boolean = true) = Ask.Tally(VoiceQuestion.Tally(TallyOf.CUSTOMERS_TO_GET, amount, above))

    // ------------------------------------------------------------------------------------------------ D61 (BC-695, BC-696)

    @Test fun `people who owe are counted, never rupees and never every customer`() {
        for (s in listOf("kitne log udhaar par hain", "kitne customers udhaar par hain", "kitne bande udhaar par hain",
            "kitne log ke zimme paise hain", "kitne customers ke zimme paise hain", "kitne customers ka baqaya hai", "kitne logon ka baqaya hai",
            "kitne logon ka udhaar hai", "kitne logon se paise lene hain", "how many customers owe me", "how many customers owe money",
            "کتنے لوگ ادھار پر ہیں", "کتنے گاہکوں کا بقایا ہے", "कितने लोग उधार पर हैं", "कितने ग्राहकों का बकाया है",
            "kitne udhaar wale customer hain"))
            assertEquals(s, owing(), read(s))
    }

    @Test fun `a sum, a supplier count and the shop's own debt are read as before`() {
        for (s in listOf("kitna udhaar hai", "kitne paise udhaar par hain", "customers ke zimme kitne paise hain"))
            assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GET), read(s))
        assertEquals(Ask.Count(Hudhud.Thing.SUPPLIERS), read("kitne suppliers ke zimme paise hain"))
        assertEquals(Ask.Count(Hudhud.Thing.CUSTOMERS), read("kitne customers hain"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GIVE), read("kitne logon ko paise dene hain"))
        // The shop owes them, "udhaar" said or not: never the customers who owe the shop (M05's pin).
        for (s in listOf("kitne logon ka udhaar mere zimme hai", "kitne logon ko udhaar wapas dena hai", "कितने लोगों को उधार वापस देना है"))
            assertFalse(s, read(s) is Ask.Tally)
        // Credit taken over days is who took, not who owes (left as before).
        assertFalse(read("aaj kitne log udhaar le gaye") is Ask.Tally)
    }

    @Test fun `a threshold count says its figure and side, a figure with no side is not guessed`() {
        assertEquals(owing(10_000.0), read("kitne customers ka baqaya 10,000 se zyada hai"))
        assertEquals(owing(5_000.0, above = false), read("kitne customers ka baqaya 5000 se kam hai"))
        assertEquals(owing(20_000.0), read("how many customers owe above 20000"))
        assertEquals(owing(5_000.0), read("how many customers owe more than 5000"))
        assertEquals(owing(50_000.0), read("Kitne logon ka baqaya 50 hazaar se upar hai"))
        assertEquals(owing(20_000.0), read("kitne customers 20 hazar se zyada ke qarzdar hain"))
        assertEquals(owing(10_000.0), read("کتنے گاہکوں کا بقایا 10000 سے زیادہ ہے"))
        assertEquals(owing(10_000.0), read("कितने ग्राहकों का बकाया 10000 से ज़्यादा है"))
        assertEquals(owing(10_000.0), read("10,000 se zyada udhaar wale customer kitne hain"))
        assertFalse(read("kitne customers ka baqaya 10000 hai") is Ask.Tally)
        assertNull(VoiceQuestion.thresholdOf("kitne customers ka baqaya 10000 hai"))
    }

    @Test fun `the threshold count is a count of people`() {
        val balances = listOf(25_000.0, 10_000.0, 9_999.0, 500.0, 0.0, -3_000.0)
        assertEquals(1, HudhudRanks.overThreshold(balances, 10_000.0, above = true))
        assertEquals(2, HudhudRanks.overThreshold(balances, 10_000.0, above = false))
        assertEquals(1, HudhudRanks.overThreshold(balances, 5_000.0, above = false))
    }

    // ------------------------------------------------------------------------------------------------ D62 (BC-698..BC-700, BC-704)

    @Test fun `leave counted is this month and the staff member, never today alone and never the customer of that name`() {
        val month = VoiceQuestion.Window.THIS_MONTH
        for (s in listOf("Waseem ne kitni chhuttiyan ki", "Waseem ki kitni chhuttiyan hain", "وسیم نے کتنی چھٹیاں کیں", "वसीम ने कितनी छुट्टियां की"))
            assertEquals(s, Ask.Record(Hudhud.RecordFacet.ATTENDANCE, listOf(500L), month), read(s))
        assertEquals(Ask.Record(Hudhud.RecordFacet.ATTENDANCE, listOf(501L), month), read("Javed ne kitni chhuttiyan ki"))
        assertEquals(Ask.Record(Hudhud.RecordFacet.ATTENDANCE, emptyList(), month), read("kitni chhuttiyan hui"))
        assertEquals(Ask.Record(Hudhud.RecordFacet.ATTENDANCE, listOf(500L), VoiceQuestion.Window.TODAY), read("Waseem aaj chhutti par hai"))
    }

    @Test fun `pay asked by month, settled or with an amount never writes and never opens a khata`() {
        assertEquals(Ask.Record(Hudhud.RecordFacet.STAFF_PAY, emptyList(), VoiceQuestion.Window.LAST_MONTH), read("pichle mahine ki tankhwah"))
        assertEquals(Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(500L), VoiceQuestion.Window.LAST_MONTH), read("Waseem ne tankhwah le li"))
        assertEquals(Ask.Record(Hudhud.RecordFacet.STAFF_PAY, listOf(501L)), read("Javed ki tankhwah kitni hai"))
        assertEquals(Ask.Record(Hudhud.RecordFacet.STAFF_PAID, listOf(500L)), read("Waseem ko tankhwah kis tareekh ko di"))
        assertEquals(Ask.Status(Hudhud.StatusOf.STAFF), read("tankhwah kitni deni hai"))
        assertEquals(Ask.Status(Hudhud.StatusOf.STAFF), read("tankhwah"))
        // Only last month is everyone's month (D62's own sentence); this month or week with no name stays the dues (M21's pin).
        for (s in listOf("is mahine ki tankhwah", "is hafte ki tankhwah")) assertFalse(s, read(s) is Ask.Record)
        for (s in listOf("Waseem ko 5000 tankhwah di", "Javed ko 8000 salary di"))
            // The business suite (23 Dec 2026): pay said as given is answered with where it is entered, not with the list of what was paid; nothing is written.
            assertEquals(s, Ask.About(Hudhud.AboutTopic.STAFF_PAY_ENTRY), read(s))
    }

    @Test fun `the leave split keeps absent, paid leave and half days apart`() {
        // Each count differs (3 absent, 2 leave, 1 half), so no two kinds can be swapped unseen (M24).
        val k = HudhudRanks.leaves(listOf(2, 2, 2, 4, 4, 3, 1, 1), absentCode = 2, leaveCode = 4, halfCode = 3)
        assertEquals(HudhudRanks.Leaves(absent = 3, leave = 2, half = 1), k)
        assertEquals(6, k.total)
    }

    // ------------------------------------------------------------------------------------------------ D63 (BC-701)

    @Test fun `a cheque's validity or kind is asked, never marked and never an entry`() {
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID), read("yeh cheque valid hai"))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(1L)), read("Ali Raza ka cheque valid hai"))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(1L)), read("Ali Raza ka cheque kab tak chalega"))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.KIND), read("kis tareeqe ka cheque hai"))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.KIND, listOf(1L)), read("Ali Raza ne kis tareeqe ka cheque diya"))
        // The turn before named him: "is ka cheque valid hai".
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(2L)), read("is ka cheque valid hai", Ask.Parties(listOf(2L))))
        // A bounce asked is his cheques (nothing marked); a cheque said is never a cash entry.
        assertEquals(Ask.Record(Hudhud.RecordFacet.CHEQUE, listOf(1L)), read("kya Ali Raza ka cheque bounce ho gaya"))
        assertFalse(read("Ali Raza ne 5000 ka cheque diya") is Ask.Entry)
    }

    @Test fun `six months on the calendar, the post-dated days, never 180 days`() {
        val tz = TimeZone.getTimeZone("Asia/Karachi")
        fun day(y: Int, m: Int, d: Int) = Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, 10, 0, 0) }.timeInMillis
        fun start(y: Int, m: Int, d: Int) = Calendar.getInstance(tz).apply { clear(); set(y, m - 1, d, 0, 0, 0) }.timeInMillis
        // 31 Aug: good to 27 Feb, stale from 28 Feb (the month's last day standing for the 31st); a leap year to 28, stale from 29 Feb.
        assertEquals(HudhudRanks.Validity.Good(start(2027, 2, 27)), HudhudRanks.validity(day(2026, 8, 31), day(2027, 2, 27), tz))
        assertEquals(HudhudRanks.Validity.Stale(start(2027, 2, 28)), HudhudRanks.validity(day(2026, 8, 31), day(2027, 2, 28), tz))
        assertEquals(HudhudRanks.Validity.Stale(start(2028, 2, 29)), HudhudRanks.validity(day(2027, 8, 31), day(2028, 3, 1), tz))
        // 10 Jan: good through 9 Jul, stale on 10 Jul (181 days later: a 180-day rule would already call it stale on 9 Jul).
        assertEquals(HudhudRanks.Validity.Good(start(2026, 7, 9)), HudhudRanks.validity(day(2026, 1, 10), day(2026, 7, 9), tz))
        assertEquals(HudhudRanks.Validity.Stale(start(2026, 7, 10)), HudhudRanks.validity(day(2026, 1, 10), day(2026, 7, 10), tz))
        // Post-dated: 4 Dec to 15 Dec is 11 days; dated today is good, not ahead.
        assertEquals(HudhudRanks.Validity.Ahead(start(2026, 12, 15), 11), HudhudRanks.validity(day(2026, 12, 15), day(2026, 12, 4), tz))
        assertTrue(HudhudRanks.validity(day(2026, 12, 4), day(2026, 12, 4), tz) is HudhudRanks.Validity.Good)
    }

    // ------------------------------------------------------------------------------------------------ D58 (BC-702)

    @Test fun `room, advice and habit of a named customer, the limit, the balance and what the shop gives stay as they were`() {
        assertEquals(Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L)), read("Ali Raza ko main kitna udhaar de sakta hoon"))
        assertEquals(Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(2L)), read("Bashir Ahmad ki limit mein kitni gunjaish hai"))
        // A yes or no about more credit stays Marhala 10's advice, never the room.
        assertFalse(read("can I give Bashir Ahmad more credit") is Ask.Limit)
        assertEquals(Ask.Limit(Hudhud.LimitAsk.ADVICE, listOf(1L)), read("Ali Raza ki limit barha doon"))
        assertEquals(Ask.Limit(Hudhud.LimitAsk.ADVICE, listOf(2L)), read("Bashir Ahmad ki limit badha doon ke na"))
        assertEquals(Ask.Limit(Hudhud.LimitAsk.HABIT, listOf(1L)), read("Ali Raza ki aadat kaisi hai"))
        assertEquals(Ask.Person(listOf(1L), Hudhud.Facet.LIMIT), read("Ali Raza ki limit kitni hai"))
        for (s in listOf("Ali Raza ka udhaar kitna hai", "Ali Raza ko kitna udhaar dena hai", "Ali Raza mujhe de sakta hai"))
            assertFalse(s, read(s) is Ask.Limit)
        assertEquals(Ask.NeedName(Hudhud.Facet.LIMIT), read("limit barha doon"))
    }

    @Test fun `the limit's figures and its one light line come from his figures only`() {
        assertEquals(7_000.0, HudhudRanks.room(50_000.0, 43_000.0)!!, 0.001)
        assertEquals(-2_000.0, HudhudRanks.room(10_000.0, 12_000.0)!!, 0.001)
        assertEquals(13_000.0, HudhudRanks.room(10_000.0, -3_000.0)!!, 0.001)
        assertNull(HudhudRanks.room(null, 5_000.0))
        assertNull(HudhudRanks.room(0.0, 5_000.0))
        fun mv(id: Long, t: Long, a: Double, given: Boolean, pair: Long? = null) = HudhudRanks.Move(id, 1, t, a, given, pair)
        // 10,000 given, 4,000 got, 6,000 given = 12,000 at the peak; a cash sale's halves (25,000 each way) never count.
        val moves = listOf(mv(1, 1, 10_000.0, true), mv(2, 2, 4_000.0, false), mv(3, 3, 25_000.0, true, 4), mv(4, 3, 25_000.0, false, 3),
            mv(5, 4, 6_000.0, true), mv(6, 5, 12_000.0, false))
        assertEquals(12_000.0, HudhudRanks.highestBalance(moves)!!, 0.001)
        assertNull(HudhudRanks.highestBalance(emptyList()))
        assertEquals(HudhudRanks.Light.GOOD, HudhudRanks.light(12, 20, 2, 0, lateNow = false))
        assertEquals(HudhudRanks.Light.CARE, HudhudRanks.light(12, 20, 1, 2, lateNow = false))
        assertEquals(HudhudRanks.Light.CARE, HudhudRanks.light(45, 20, 0, 0, lateNow = false))
        assertEquals(HudhudRanks.Light.CARE, HudhudRanks.light(12, 20, 0, 0, lateNow = true))
        assertEquals(HudhudRanks.Light.NEW, HudhudRanks.light(null, 20, 0, 0, lateNow = false))
        // Between 1x and 2x the shop's pace is "a little slower" (wave 3, M7, BC-711), never "too little history".
        assertEquals(HudhudRanks.Light.SLOWER, HudhudRanks.light(30, 20, 0, 0, lateNow = false))
    }

    // ------------------------------------------------------------------------------------------------ D60 (BC-703)

    @Test fun `the cheapest supplier with or without an item, and the item the turn before named`() {
        assertEquals(Ask.Cheapest(), read("sab se sasta supplier kaun hai"))
        assertEquals(Ask.Cheapest(), read("Sasta maal kahan se milega"))
        assertEquals(Ask.Cheapest(listOf(100L)), read("urea sab se sasta kis supplier se milta hai"))
        assertEquals(Ask.Cheapest(listOf(100L)), read("urea kis se sasta milta hai"))
        assertEquals(Ask.Cheapest(listOf(101L)), read("to sab se sasta supplier kaun", Ask.Goods(listOf(101L), Hudhud.GoodsFacet.PRICE)))
        // An item pointed at that no turn named asks which item, as before; the cheapest item is not a supplier.
        assertFalse(read("is cheez ka sab se sasta supplier kaun hai") is Ask.Cheapest)
        assertFalse(read("sab se sasti cheez kaunsi hai") is Ask.Cheapest)
    }

    @Test fun `cheapest within the fresh window, same unit only, ties for each, one supplier's item apart`() {
        val day = 24L * 60 * 60 * 1000
        val now = 1_000L * day
        fun l(item: String, sup: Long, rate: Double, ago: Int) = HudhudRanks.RateLine(item, item, "bag", sup, "Supplier $sup", rate, now - ago * day)
        val lines = listOf(
            l("urea|bag", 1, 4000.0, 10), l("urea|bag", 2, 3900.0, 5), l("urea|bag", 2, 3700.0, 200),  // 2's last fresh rate 3900 is lowest
            l("dap|bag", 1, 9000.0, 30), l("dap|bag", 2, 8800.0, 400),                                  // 2 is stale: 1 alone, not compared
            l("dap|kg", 1, 200.0, 3), l("dap|kg", 3, 200.0, 4),                                       // a tie: both counted
            l("lime|bag", 3, 500.0, 1))                                                                 // one supplier only
        val k = HudhudRanks.cheapestCounts(lines, now, 180)
        assertEquals(listOf("Supplier 1" to 1, "Supplier 2" to 1, "Supplier 3" to 1), k.counts)
        assertEquals(2, k.compared)
        assertEquals(2, k.single)
        val q = HudhudRanks.quotes(lines.filter { it.item == "urea|bag" }, now, 180)
        assertEquals(listOf(2L, 1L), q.map { it.supplierId })
        assertEquals(3900.0, q.first().rate, 0.001)
    }
}
