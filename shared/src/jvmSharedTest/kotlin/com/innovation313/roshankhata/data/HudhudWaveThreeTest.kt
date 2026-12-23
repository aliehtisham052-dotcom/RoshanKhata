package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.TallyOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 3 (4 Dec 2026, BC-707..BC-721): the independent review's findings on wave 2, each read end to end through Hudhud.understand
 * (pattern N6) with the wrong sentence, its Urdu and Devanagari forms, and the neighbours that must NOT change (N1-N6). Invented
 * names only (lesson 80, D46.3): a customer "Waseem Akhtar" beside the staff member "Waseem" on purpose.
 */
class HudhudWaveThreeTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val names = listOf(Hudhud.Name(1, "Ali Raza"), Hudhud.Name(2, "Bashir Ahmad"), Hudhud.Name(3, "Nasir Traders"),
        Hudhud.Name(4, "Javed Gondal"), Hudhud.Name(5, "Waseem Akhtar"), Hudhud.Name(6, "Rafique Ahmed"))
    private val goods = listOf(Hudhud.Name(100, "Urea"), Hudhud.Name(101, "DAP"), Hudhud.Name(102, "Sulphur"))
    private val staff = listOf(Hudhud.Name(500, "Waseem"), Hudhud.Name(501, "Javed"))

    private fun read(s: String, before: Ask? = null): Ask = Hudhud.understand(s, names, emptyList(), null, goods, before, staff)
    private fun owing(amount: Double? = null, above: Boolean = true, inclusive: Boolean = false) =
        Ask.Tally(VoiceQuestion.Tally(TallyOf.CUSTOMERS_TO_GET, amount, above, inclusive))
    private val toGive = Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
    private fun inner(a: Ask): Ask = (a as? Ask.Guessed)?.ask ?: (a as? Ask.Now)?.ask ?: a

    // ------------------------------------------------------------------------------------------------ C1 (BC-707)

    @Test fun `the shop as the debtor is what the shop owes, never the customers who owe it`() {
        for (s in listOf("kitne logon ka main qarzdar hoon", "kitne logon ka mein qarzdaar hun", "how many people am I in debt to",
            "kitne logon ka udhaar dena hai", "kitne logon ka qarz utaarna hai", "kitne logon ka qarz wapas karna hai",
            "kitne logon ka qarz chukana hai", "how many people are we in debt to", "کتنے لوگوں کا میں قرضدار ہوں",
            "کتنے لوگوں کا قرض اتارنا ہے", "कितने लोगों का मैं कर्जदार हूं", "कितने लोगों का कर्ज उतारना है"))
            assertEquals(s, toGive, read(s))
    }

    @Test fun `people who owe the shop stay counted beside the debtor's sentences`() {
        for (s in listOf("kitne log mere qarzdar hain", "kitne logon ne qarz wapas karna hai", "how many customers are in debt",
            "kitne log udhaar par hain", "how many customers owe me", "कितने लोग मेरे कर्जदार हैं", "کتنے لوگ ادھار پر ہیں"))
            assertEquals(s, owing(), read(s))
        // The earlier pins of the shop's own debt are kept.
        assertEquals(toGive, read("kitne logon ko paise dene hain"))
        assertFalse(read("kitne logon ko udhaar wapas dena hai") is Ask.Tally)
    }

    // ------------------------------------------------------------------------------------------------ C2, C3 (BC-708, BC-709)

    @Test fun `a time after the figure is never a rupee threshold`() {
        for (s in listOf("how many customers owe over 30 days", "how many customers owe for more than 30 days",
            "how many customers owe more than 2 months", "how many customers owe for over 1 year", "kitne log 30 din se zyada udhaar par hain",
            "کتنے گاہکوں کا بقایا 30 دن سے زیادہ ہے", "कितने ग्राहकों का बकाया 30 दिन से ज़्यादा है")) {
            val a = inner(read(s))
            assertFalse(s, a is Ask.Tally && a.q.amount != null)
            // ... and never the count of every customer: the total to get with its people (BC-695's class kept closed).
            assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GET), a)
        }
        assertEquals(owing(30_000.0), read("how many customers owe over 30000"))
        assertEquals(owing(2_000.0), read("how many customers owe more than 2000 rupees"))
    }

    @Test fun `a figure in words or a second bound refuses the count instead of dropping the threshold`() {
        for (s in listOf("kitne logon ka baqaya das hazaar se zyada hai", "kitne logon ka baqaya pachas hazar se upar hai",
            "kitne customers ka baqaya 10000 se upar aur 50000 se kam hai", "how many customers owe more than ten thousand",
            "کتنے لوگوں کا بقایا دس ہزار سے زیادہ ہے", "कितने लोगों का बकाया दस हज़ार से ज़्यादा है", "how many customers owe between 5000 and 10000"))
            assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GET), inner(read(s)))
        // The thresholdOf KDoc no longer claims words: a figure in words has no threshold.
        assertNull(VoiceQuestion.thresholdOf("kitne logon ka baqaya das hazar se oopar hai"))
        // Neighbours: digits, a bare count, "upar" as "on" (no bound).
        assertEquals(owing(10_000.0), read("kitne logon ka baqaya 10 hazaar se zyada hai"))
        assertEquals(owing(), read("kitne logon ka baqaya hai"))
        assertEquals(owing(), read("kitne customers ke zimme paise hain"))
    }

    // ------------------------------------------------------------------------------------------------ M4 (BC-710)

    @Test fun `or more and up to count the figure itself, more than and less than do not`() {
        for (s in listOf("how many customers owe 10000 or more", "kitne customers ka baqaya 10000 ya zyada hai",
            "how many customers owe 10000 and above", "how many customers owe at least 10000", "کتنے گاہکوں کا بقایا 10000 یا زیادہ ہے"))
            assertEquals(s, owing(10_000.0, above = true, inclusive = true), read(s))
        for (s in listOf("kitne customers ka baqaya 5000 tak hai", "how many customers owe up to 5000", "how many customers owe 5000 or less",
            "कितने ग्राहकों का बकाया 5000 तक है"))
            assertEquals(s, owing(5_000.0, above = false, inclusive = true), read(s))
        assertEquals(owing(10_000.0), read("kitne customers ka baqaya 10,000 se zyada hai"))
        assertEquals(owing(5_000.0, above = false), read("kitne customers ka baqaya 5000 se kam hai"))
        val balances = listOf(25_000.0, 10_000.0, 9_999.0, 500.0, 0.0, -3_000.0)
        assertEquals(2, HudhudRanks.overThreshold(balances, 10_000.0, above = true, inclusive = true))
        assertEquals(1, HudhudRanks.overThreshold(balances, 10_000.0, above = true))
        assertEquals(3, HudhudRanks.overThreshold(balances, 10_000.0, above = false, inclusive = true))
        assertEquals(1, HudhudRanks.overThreshold(balances, 500.0, above = false, inclusive = true))
        assertEquals(0, HudhudRanks.overThreshold(balances, 500.0, above = false))
    }

    // ------------------------------------------------------------------------------------------------ C4 (BC-712)

    @Test fun `the leave card with nobody named says days, each person's split, and the people left off`() {
        val waseem = HudhudRanks.Leaves(absent = 1, leave = 1, half = 1)
        val javed = HudhudRanks.Leaves(absent = 2, leave = 2, half = 0)
        val two = HudhudRanks.leaveCard(listOf("Waseem" to waseem, "Javed" to javed, "Tariq" to HudhudRanks.Leaves(0, 0, 0)), 4)
        assertEquals(7, two.days)
        assertEquals(HudhudRanks.Leaves(3, 3, 1), two.sum)
        assertEquals(listOf("Javed", "Waseem"), two.shown.map { it.first })
        assertEquals(0, two.more)
        val six = HudhudRanks.leaveCard((1..6).map { "P$it" to HudhudRanks.Leaves(it, 0, 0) }, 4)
        assertEquals(21, six.days)
        assertEquals(4, six.shown.size)
        assertEquals(2, six.more)
    }

    // ------------------------------------------------------------------------------------------------ C5 (BC-713)

    @Test fun `what he can pay the shop is never the room the shop can give him`() {
        for (s in listOf("Ali Raza mujhe kitna de sakta hai", "Ali Raza mujhe kitne paise de sakta hai", "Ali Raza kitna de sakta hai",
            "Ali Raza kitni payment de sakta hai", "Rafique Ahmed mujhe kitna de sakta hai", "Ali Raza ne kitna dena hai",
            "علی رضا مجھے کتنا دے سکتا ہے", "अली रज़ा मुझे कितना दे सकता है"))
            assertFalse(s, inner(read(s)) is Ask.Limit)
        for (s in listOf("Ali Raza ko kitna udhaar de sakta hoon", "Ali Raza ko main kitna udhaar de sakta hoon",
            "Ali Raza ki kitni gunjaish hai", "Ali Raza ko aur kitna de sakun", "علی رضا کو کتنا ادھار دے سکتا ہوں",
            "अली रज़ा को कितना उधार दे सकता हूं"))
            assertEquals(s, Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L)), read(s))
    }

    // ------------------------------------------------------------------------------------------------ C6 (BC-721)

    @Test fun `the two-question splitter counts people who owe as the whole sentence does`() {
        for (s in listOf("kitne log udhaar par hain aur kitna udhaar hai", "کتنے لوگ ادھار پر ہیں اور کتنا ادھار ہے",
            "कितने लोग उधार पर हैं और कितना उधार है"))
            assertEquals(s, Ask.Both(owing(), Ask.Figure(VoiceQuestion.Kind.TO_GET)), read(s))
        // A plain count of customers in a half stays the plain count.
        val plain = read("kitne customers hain aur kitna udhaar hai")
        assertFalse((plain as? Ask.Both)?.first is Ask.Tally)
    }

    // ------------------------------------------------------------------------------------------------ M1, L1 (BC-718, BC-719)

    @Test fun `staff pay beside another customer's entry never drafts the staff pay on a khata`() {
        for (s in listOf("Waseem ko 5000 tankhwah di aur Ali Raza ko 3000 diye", "Ali Raza ko 3000 diye aur Waseem ko 5000 tankhwah di",
            "وسیم کو 5000 تنخواہ دی اور علی رضا کو 3000 دیے")) {
            val a = inner(read(s))
            assertTrue("$s -> $a", a is Ask.Entry && a.amount == 3000.0 && a.ids == listOf(1L))
        }
        // The business suite (23 Dec 2026): where pay is entered, never a draft on a khata.
        assertEquals(Ask.About(Hudhud.AboutTopic.STAFF_PAY_ENTRY), read("Waseem ko 5000 tankhwah di"))
        // The staff word's own name in full is his khata, as before.
        assertFalse(read("Waseem Akhtar ko 5000 tankhwah ke diye") is Ask.Record)
        // A salary said or a span is not a payment made (L1).
        for (s in listOf("Waseem ki tankhwah 15000 hai", "Waseem ki pichle 2 mahine ki tankhwah"))
            assertFalse(s, read(s) == Ask.Record(Hudhud.RecordFacet.STAFF_PAID, listOf(500L)))
    }

    // ------------------------------------------------------------------------------------------------ M2 (BC-714)

    @Test fun `an amount with diye or liye keeps its entry over the habit reader`() {
        for (s in listOf("Ali Raza ki aadat kharab hai, 5000 diye", "Ali Raza ki aadat kharab hai 5000 liye", "علی رضا کی عادت خراب ہے، 5000 دیے",
            "अली रज़ा की आदत खराब है, 5000 दिए"))
            assertFalse(s, inner(read(s)) is Ask.Limit)
        assertEquals(Ask.Limit(Hudhud.LimitAsk.HABIT, listOf(1L)), read("Ali Raza ki aadat kaisi hai"))
        assertEquals(Ask.Limit(Hudhud.LimitAsk.HABIT, listOf(1L)), read("علی رضا کی عادت کیسی ہے"))
    }

    // ------------------------------------------------------------------------------------------------ M3, L2 (BC-715, BC-716)

    @Test fun `when a cheque comes or clears and an old cheque named are not its validity`() {
        for (s in listOf("Ali Raza ka cheque kab tak aayega", "cheque kab tak clear hoga", "Ali Raza ka cheque kab tak clear hoga",
            "purana cheque kitne ka tha", "Ali Raza ka purana cheque", "علی رضا کا چیک کب تک آئے گا", "अली रज़ा का चेक कब तक आएगा"))
            assertFalse(s, inner(read(s)) is Ask.Cheque)
        for (s in listOf("Ali Raza ka cheque kab tak chalega", "Ali Raza ka cheque purana to nahi", "Ali Raza ka cheque valid hai",
            "علی رضا کا چیک کب تک چلے گا", "अली रज़ा का चेक कब तक चलेगा"))
            assertEquals(s, Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(1L)), read(s))
    }

    @Test fun `English is as a verb points at nobody, this cheque points back`() {
        val bashir = Ask.Parties(listOf(2L))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID), read("is the cheque valid", bashir))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(2L)), read("is this cheque valid", bashir))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(2L)), read("yeh cheque valid hai", bashir))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(2L)), read("is ka cheque valid hai", bashir))
        assertEquals(Ask.Cheque(Hudhud.ChequeAsk.VALID, listOf(2L)), read("uska cheque valid hai", bashir))
    }

    // ------------------------------------------------------------------------------------------------ M5 (BC-720)

    @Test fun `how many are on leave is today, how many leave days is the month`() {
        val today = VoiceQuestion.Window.TODAY
        for (s in listOf("kitne log chhutti par hain", "کتنے لوگ چھٹی پر ہیں", "कितने लोग छुट्टी पर हैं"))
            assertEquals(s, Ask.Record(Hudhud.RecordFacet.ATTENDANCE, emptyList(), today), read(s))
        val month = VoiceQuestion.Window.THIS_MONTH
        assertEquals(Ask.Record(Hudhud.RecordFacet.ATTENDANCE, emptyList(), month), read("kitni chhuttiyan hui"))
        for (s in listOf("Waseem ne kitni chhutti li", "Waseem ne kitne din chhutti ki", "Waseem ne kitni chhuttiyan ki"))
            assertEquals(s, Ask.Record(Hudhud.RecordFacet.ATTENDANCE, listOf(500L), month), read(s))
    }

    // ------------------------------------------------------------------------------------------------ M7 (BC-711)

    @Test fun `a known pace between the shop's and twice it is a little slower, never too little history`() {
        assertEquals(HudhudRanks.Light.SLOWER, HudhudRanks.light(30, 20, 0, 0, lateNow = false))
        assertEquals(HudhudRanks.Light.SLOWER, HudhudRanks.light(40, 20, 0, 0, lateNow = false))
        assertEquals(HudhudRanks.Light.CARE, HudhudRanks.light(41, 20, 0, 0, lateNow = false))
        assertEquals(HudhudRanks.Light.GOOD, HudhudRanks.light(20, 20, 0, 0, lateNow = false))
        assertEquals(HudhudRanks.Light.NEW, HudhudRanks.light(null, 20, 0, 0, lateNow = false))
    }

    // ------------------------------------------------------------------------------------------------ L3 (BC-717)

    @Test fun `a rate given to a customer is not the cheapest supplier`() {
        assertFalse(inner(read("Ali Raza ko sasta rate kis se diya")) is Ask.Cheapest)
        assertFalse(inner(read("Bashir Ahmad ne sasta maal kis se liya")) is Ask.Cheapest)
        assertEquals(Ask.Cheapest(listOf(100L)), read("urea sab se sasta kis se milta hai"))
        assertEquals(Ask.Cheapest(emptyList()), read("sab se sasta supplier kaun hai"))
    }

    // ------------------------------------------------------------------------------------------------ L4, L5 (BC-722, BC-723)

    private val day = 86_400_000L
    private val now = 400L * day
    private fun rate(item: String, unit: String?, sup: Long, r: Double, daysAgo: Int) =
        HudhudRanks.RateLine(item, "Urea", unit, sup, "S$sup", r, now - daysAgo * day)

    @Test fun `one item's id-keyed and name-only lines are one item, and two units name no cheapest`() {
        // Supplier 1 by the product's id, supplier 2 written by name only, both per bag: one comparison, supplier 2 cheaper.
        val byUnit = HudhudRanks.quotesByUnit(listOf(rate("100|bag", "bag", 1, 3000.0, 5), rate("n:urea|bag", "Bag", 2, 2900.0, 3)), now, 180)
        assertEquals(1, byUnit.size)
        assertEquals(2L, HudhudRanks.cheapestOf(byUnit)?.supplierId)
        // A bag and a kilo: two lists, no single cheapest.
        val two = HudhudRanks.quotesByUnit(listOf(rate("100|bag", "bag", 1, 3000.0, 5), rate("100|kg", "kg", 2, 60.0, 3)), now, 180)
        assertEquals(2, two.size)
        assertNull(HudhudRanks.cheapestOf(two))
    }

    @Test fun `a stale line in another unit no longer hides the fresh cheapest`() {
        val lines = listOf(rate("", "bag", 1, 3000.0, 5), rate("", "bag", 2, 2900.0, 3), rate("", "kg", 3, 50.0, 400))
        assertEquals(listOf(2L, 1L), HudhudRanks.freshOneUnit(lines, now, 180).map { it.supplierId })
        // Fresh lines in two units: nothing is named.
        assertTrue(HudhudRanks.freshOneUnit(lines + rate("", "kg", 3, 50.0, 1), now, 180).isEmpty())
    }

    // ------------------------------------------------------------------------------------------------ L9 (BC-724)

    @Test fun `credit standing lent to people is a count of who owes, given back is the shop's`() {
        for (s in listOf("kitne logon ko udhaar diya hua hai", "kitne logon ko udhaar de rakha hai", "कितने लोगों को उधार दिया हुआ है"))
            assertEquals(s, owing(), read(s))
        assertFalse(read("kitne logon ko udhaar wapas dena hai") is Ask.Tally)
        assertEquals(Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(2L)), read("how much more credit can I give Bashir Ahmad"))
        assertFalse(read("can I give Bashir Ahmad more credit") is Ask.Limit)
    }
}
