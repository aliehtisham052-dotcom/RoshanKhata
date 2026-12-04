package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.VoiceQuestion.Kind
import com.innovation313.roshankhata.data.VoiceQuestion.RankBy
import com.innovation313.roshankhata.data.VoiceQuestion.TallyOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Round 4 (4 Dec 2026; docs/answers-round4-04dec2026.md, BC-661..BC-669): the owner's own late payment is never the late payers'
 * list (BC-661), who pays quickest is a habit and not today's first payer (BC-662, card 33), the D57/D59 rankings (BC-663..BC-665)
 * and the D61 counts (BC-666..BC-668), each a class said in Roman Urdu, Urdu and Devanagari. The readers only: the hook that routes
 * them in Hudhud is HudhudRanksRouteTest's. Invented names only (lesson 80).
 */
class VoiceQuestionRoundFourTest {

    // ------------------------------------------------------------------------------------------------ BC-661 the owner's own late payment

    private val ownLate = listOf(
        "maine der se paise diye", "mainey der se diye", "main ne der se paise diye", "humne der se paise diye", "hum ne late payment ki",
        "maine late payment ki", "maine supplier ko der se paise diye", "maine Nasir ko der se payment ki", "main der se paise deta hoon",
        "hum der se paise dete hain", "kya maine der se paise diye",
        "I paid late", "we paid the supplier late",
        "میں نے دیر سے پیسے دیے", "ہم نے دیر سے پیسے دیے", "میں نے لیٹ ادائیگی کی", "میں دیر سے پیسے دیتا ہوں",
        "मैंने देर से पैसे दिए", "हमने देर से पैसे दिए", "मैं देर से पैसे देता हूँ", "मैंने लेट पैसे दिए"
    )

    @Test fun `the owner's own late payment is a statement about himself, never the late payers and never a side`() {
        for (s in ownLate) {
            assertTrue(s, VoiceQuestion.ownPaymentSaid(s))
            assertNull("no figure, no list: $s", VoiceQuestion.classify(s))
            assertNull("no ranking: $s", VoiceQuestion.rankOf(s))
        }
    }

    /** Somebody else late: the not-paid list (D49), as BC-624 read it; pinned so the guard never takes it. */
    private val othersLate = listOf(
        "der se paise dene wale", "der se dene wale customer", "late dene wale kaun hain", "jo late dete hain", "customers late to pay",
        "دیر سے پیسے دینے والے", "دیر سے دینے والے گاہک", "देर से पैसे देने वाले", "देर से देने वाले ग्राहक"
    )

    @Test fun `those who pay the shop late stay the not-paid list`() {
        for (s in othersLate) {
            assertFalse(s, VoiceQuestion.ownPaymentSaid(s))
            assertEquals(s, Kind.NOT_PAID, VoiceQuestion.classify(s))
        }
        // A question of who: about others, never the owner's own payment.
        for (s in listOf("kis ne der se paise diye", "kaun der se paise deta hai", "किसने देर से पैसे दिए", "کس نے دیر سے پیسے دیے"))
            assertFalse(s, VoiceQuestion.ownPaymentSaid(s))
        // A plain payment, not late: no guard (it is an entry or a question as before).
        for (s in listOf("maine Ali ko 500 diye", "maine paise diye", "मैंने पैसे दिए")) assertFalse(s, VoiceQuestion.ownPaymentSaid(s))
    }

    // ------------------------------------------------------------------------------------------------ BC-662 the quickest payer (card 33)

    private val quickest = listOf(
        "kaun sab se pehle paise deta hai", "sab se pehle kaun paise deta hai", "sab se jaldi wasooli kaun deta hai",
        "sab se time pe kaun deta hai", "sab se waqt par paise kaun deta hai", "kaun hamesha waqt par paise deta hai",
        "kaun time pe paise dete hain", "who pays fastest", "who pays on time",
        "سب سے پہلے پیسے کون دیتا ہے", "سب سے جلدی کون دیتا ہے", "وقت پر کون پیسے دیتا ہے",
        "सबसे पहले पैसे कौन देता है", "सब से जल्दी वसूली कौन देता है", "समय पर कौन पैसे देता है"
    )

    @Test fun `who pays first is the quickest payer, a habit`() {
        for (s in quickest) assertEquals(s, VoiceQuestion.Rank(RankBy.QUICKEST_PAYER), VoiceQuestion.rankOf(s))
    }

    @Test fun `who paid first today is the money in today, never the quickest payer`() {
        for (s in listOf("aaj sab se pehle kis ne paise diye", "aaj sab se pehle paise kis ne diye", "kal sab se pehle kis ne diye",
            "آج سب سے پہلے کس نے پیسے دیے", "आज सबसे पहले किसने पैसे दिए", "aaj sab se pehle kaun paise deta hai",
            // "First" with no habit of paying: a past payment or an order of telling, never the quickest payer.
            "sab se pehle kis ne paise diye", "sab se pehle aaj ki sale batao", "सबसे पहले किसने पैसे दिए"))
            assertNotEquals(s, RankBy.QUICKEST_PAYER, VoiceQuestion.rankOf(s)?.by)
    }

    // ------------------------------------------------------------------------------------------------ BC-663..665 D57/D59 rankings

    private fun by(s: String, item: Boolean = false) = VoiceQuestion.rankOf(s, item)?.by

    @Test fun `the best customer weighs buying and paying, the biggest is sale value, the most active is entries`() {
        for (s in listOf("sab se acha customer kaun hai", "sab se achha gahak kaun hai", "mera best customer kaun hai", "sab se behtar grahak",
            "سب سے اچھا گاہک کون ہے", "सबसे अच्छा ग्राहक कौन है")) assertEquals(s, RankBy.BEST, by(s))
        for (s in listOf("sab se bara customer kaun hai", "sab se bada gahak", "mere sab se bade customers kaun hain", "sab se zyada maal kisne liya",
            "sab se zyada maal kis ne liya", "sab se zyada saman kis ne kharida", "سب سے بڑا گاہک کون ہے", "सबसे बड़ा ग्राहक कौन है",
            "सबसे ज़्यादा माल किसने लिया", "سب سے زیادہ مال کس نے لیا")) assertEquals(s, RankBy.BIGGEST_BUYER, by(s))
        for (s in listOf("sab se active customer kaun hai", "most active customer", "سب سے ایکٹو گاہک", "सबसे एक्टिव ग्राहक कौन है"))
            assertEquals(s, RankBy.MOST_ACTIVE, by(s))
    }

    @Test fun `most items ranks by money with the count beside, one item by its own unit`() {
        for (s in listOf("kis customer ne sab se zyada cheezein li", "sab se zyada items kis ne liye", "سب سے زیادہ چیزیں کس نے لیں",
            "सबसे ज़्यादा चीज़ें किसने लीं")) assertEquals(s, RankBy.MOST_ITEMS, by(s))
        for (s in listOf("sulphur sab se zyada kisne liya", "urea sab se zyada kis ne kharida", "urea kaun leta hai", "यूरिया कौन लेता है",
            "یوریا کون لیتا ہے")) assertEquals(s, RankBy.ONE_ITEM, by(s, item = true))
        // With no item the shop's products name, a habit of taking is no ranking ("kaun leta hai" alone).
        assertNull(VoiceQuestion.rankOf("kaun leta hai"))
    }

    @Test fun `udhaar in the sentence counts credit only, the most credit taken is the period's not the balance`() {
        assertEquals(VoiceQuestion.Rank(RankBy.MOST_CREDIT, credit = true), VoiceQuestion.rankOf("kis bande ne sab se zyada udhaar liya"))
        assertEquals(VoiceQuestion.Rank(RankBy.MOST_CREDIT, credit = true), VoiceQuestion.rankOf("सबसे ज़्यादा उधार किसने लिया"))
        assertEquals(VoiceQuestion.Rank(RankBy.MOST_CREDIT, credit = true), VoiceQuestion.rankOf("سب سے زیادہ ادھار کس نے لیا"))
        assertEquals(true, VoiceQuestion.rankOf("sab se zyada udhaar par maal kisne liya")?.credit)
        assertEquals(true, VoiceQuestion.rankOf("urea sab se zyada udhaar par kis ne liya", true)?.credit)
        // Who owes most now (his balance) is no ranking: no verb of taking, or a state held now.
        for (s in listOf("sab se zyada udhaar kis ka hai", "kis par sab se zyada udhaar hai", "kis ne sab se zyada dena hai",
            "kis ne sab se zyada udhaar lia hua hai", "kis ne sab se zyada udhaar liya hua hai", "sabse zyada udhaar kisne liya hai",
            "سب سے زیادہ ادھار کس نے لیا ہے", "सबसे ज़्यादा उधार किसने लिया है", "aaj kis ne sab se zyada udhaar liya hua hai"))
            assertNull(s, VoiceQuestion.rankOf(s))
        // "Liya hai" with its days said is the credit taken in those days; goods taken are bought, never a balance.
        assertEquals(VoiceQuestion.Rank(RankBy.MOST_CREDIT, credit = true), VoiceQuestion.rankOf("is season mein sab se zyada udhaar kis ne liya hai"))
        assertEquals(VoiceQuestion.Window.TODAY, VoiceQuestion.rankOf("aaj sab se zyada udhaar kis ne liya hai")?.window)
        assertEquals(RankBy.BIGGEST_BUYER, VoiceQuestion.rankOf("sab se zyada maal kisne liya hai")?.by)
    }

    @Test fun `every window word keeps its own days, never the season in its place`() {
        val said = listOf("aaj" to VoiceQuestion.Window.TODAY, "kal" to VoiceQuestion.Window.YESTERDAY, "is hafte" to VoiceQuestion.Window.THIS_WEEK, "is mahine" to VoiceQuestion.Window.THIS_MONTH,
            "pichle mahine" to VoiceQuestion.Window.LAST_MONTH, "is season mein" to null, "" to null)
        for ((words, w) in said) {
            for (s in listOf("$words sab se zyada udhaar kis ne liya", "$words sab se zyada maal kis ne liya", "$words sab se bara customer kaun hai",
                "$words sab se active customer kaun hai")) {
                val r = VoiceQuestion.rankOf(s.trim())
                assertTrue(s, r != null)
                assertEquals(s, w, r!!.window)
            }
            assertEquals("$words urea", w, VoiceQuestion.rankOf("$words urea sab se zyada kis ne liya".trim(), itemNamed = true)?.window)
        }
        assertEquals(VoiceQuestion.Window.TODAY, VoiceQuestion.rankOf("आज सबसे ज़्यादा उधार किसने लिया")?.window)
        assertEquals(VoiceQuestion.Window.TODAY, VoiceQuestion.rankOf("آج سب سے زیادہ ادھار کس نے لیا")?.window)
    }

    @Test fun `no period is this season, a period said is that period`() {
        assertNull(VoiceQuestion.rankOf("sab se acha customer kaun hai")?.window)
        assertNull(VoiceQuestion.rankOf("is season mein sab se zyada udhaar kis ne liya")?.window)
        assertEquals(VoiceQuestion.Window.THIS_MONTH, VoiceQuestion.rankOf("is mahine sab se bara customer kaun hai")?.window)
        assertEquals(VoiceQuestion.Window.TODAY, VoiceQuestion.rankOf("aaj sab se zyada udhaar kis ne liya")?.window)
        // "Is cheez ka": an item pointed at, not named: which item is asked (the goods readers), never everyone's ranking.
        assertNull(VoiceQuestion.rankOf("is cheez ka sab se bara customer kaun hai"))
    }

    // ------------------------------------------------------------------------------------------------ BC-666..668 D61 counts

    @Test fun `counts of people and products are counts, never rupees`() {
        for (s in listOf("kitne udhaar wale customer hain", "kitne udhar wale gahak hain", "kitne customer udhaar wale hain",
            "کتنے ادھار والے گاہک ہیں", "कितने उधार वाले ग्राहक हैं")) {
            assertEquals(s, VoiceQuestion.Tally(TallyOf.CUSTOMERS_TO_GET), VoiceQuestion.tallyOf(s))
            assertNull("never a sum: $s", VoiceQuestion.classify(s))
        }
        for (s in listOf("kitne zero balance wale customer hain", "kitne customers ka khata saaf wala", "کتنے زیرو بیلنس والے گاہک",
            "कितने ज़ीरो बैलेंस वाले ग्राहक हैं")) assertEquals(s, VoiceQuestion.Tally(TallyOf.CUSTOMERS_ZERO), VoiceQuestion.tallyOf(s))
        for (s in listOf("sulphur kitni companiyon ka hai", "kitni companies ka maal hai", "سلفر کتنی کمپنیوں کا ہے", "सल्फर कितनी कंपनियों का है"))
            assertEquals(s, VoiceQuestion.Tally(TallyOf.COMPANIES), VoiceQuestion.tallyOf(s))
        for (s in listOf("kitni dawaiyan hain", "mere paas kitni dawaiyan hain", "کتنی دوائیاں ہیں", "कितनी दवाइयां हैं"))
            assertEquals(s, VoiceQuestion.Tally(TallyOf.PESTICIDES), VoiceQuestion.tallyOf(s))
    }

    @Test fun `a sum, a dose or a payment is never a count`() {
        for (s in listOf("customers ke zimme kitne paise hain", "kitne customers ke zimme kitne paise hain", "company ko kitni payment ki",
            "spray mein kitni dawai dalni hai", "ek acre mein kitni dawaiyan dalni hain", "supplier se kitne lene hain", "kitna udhaar hai"))
            assertNull(s, VoiceQuestion.tallyOf(s))
        // Wave 2 (D61, BC-695): people who owe, counted with no "wale" mark, are a count of people — never rupees.
        assertEquals(VoiceQuestion.Tally(TallyOf.CUSTOMERS_TO_GET), VoiceQuestion.tallyOf("kitne log udhaar par hain"))
        // The decided readings stay (BC-622): a count asked of people with "zimme" is a count, money asked is money.
        assertNull(VoiceQuestion.classify("kitne customers ke zimme paise hain"))
        assertEquals(Kind.TO_GET, VoiceQuestion.classify("customers ke zimme kitne paise hain"))
    }

    // ------------------------------------------------------------------------------------------------ the arithmetic (HudhudRanks)

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private fun at(y: Int, m: Int, d: Int): Long = Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, 12, 0) }.timeInMillis
    private fun day(y: Int, m: Int, d: Int): Long = Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d, 0, 0) }.timeInMillis

    @Test fun `the season is Rabi from 1 October and Kharif from 1 April, to the end of today`() {
        val dec = HudhudRanks.season(at(2026, 12, 4), utc)
        assertTrue(dec.rabi); assertEquals(day(2026, 10, 1), dec.from); assertEquals(day(2026, 12, 5), dec.to)
        val feb = HudhudRanks.season(at(2027, 2, 10), utc)
        assertTrue(feb.rabi); assertEquals(day(2026, 10, 1), feb.from)
        val apr = HudhudRanks.season(at(2027, 4, 1), utc)
        assertFalse(apr.rabi); assertEquals(day(2027, 4, 1), apr.from)
        val sep = HudhudRanks.season(at(2027, 9, 30), utc)
        assertFalse(sep.rabi); assertEquals(day(2027, 4, 1), sep.from)
        assertTrue(HudhudRanks.season(at(2027, 3, 31), utc).rabi)
    }

    @Test fun `the quickest payer is the smallest average over his last credits paid back, with too few left out`() {
        val q = HudhudRanks.quickest(mapOf(1L to listOf(10, 12, 14), 2L to listOf(3, 4, 5, 8), 3L to listOf(1, 1), 4L to listOf(30, 2, 2, 2)))
        assertEquals(listOf(2L, 4L, 1L), q.map { it.id })
        assertEquals(5.0, q[0].avgDays, 1e-9); assertEquals(4, q[0].counted)
        // Only the newest RECENT count: an old slow habit is not his pace now.
        val r = HudhudRanks.quickest(mapOf(7L to List(5) { 90 } + List(12) { 2 }))
        assertEquals(2.0, r.single().avgDays, 1e-9); assertEquals(12, r.single().counted)
        assertEquals("4.5", HudhudRanks.days(4.5)); assertEquals("4", HudhudRanks.days(4.0)); assertEquals("3.3", HudhudRanks.days(10.0 / 3))
    }

    private fun sale(entry: Long, party: Long, amount: Double, paid: Double = 0.0, product: Long? = null, qty: Double? = null,
                     unit: String? = null, rate: Double? = null, name: String? = null) =
        HudhudRanks.SaleLine(entry, party, 0L, amount, paid, product, name, qty, unit, rate, false)

    @Test fun `buyers rank by value with each entry once, credit counts only what was not paid at once`() {
        val lines = listOf(
            sale(1, 10, 1000.0, product = 100, qty = 2.0, unit = "bag", rate = 300.0), sale(1, 10, 1000.0, product = 101, qty = 1.0, rate = 400.0),
            sale(2, 11, 1500.0, paid = 1500.0), sale(3, 11, 200.0), sale(4, 12, 900.0, paid = 300.0, name = "Atta")
        )
        val all = HudhudRanks.buyers(lines)
        assertEquals(listOf(11L, 10L, 12L), all.map { it.id })
        assertEquals(1700.0, all[0].value, 1e-9); assertEquals(2, all[0].entries)
        assertEquals(2, all.first { it.id == 10L }.items)
        val credit = HudhudRanks.buyers(lines, credit = true)
        assertEquals(listOf(10L, 12L, 11L), credit.map { it.id })
        assertEquals(600.0, credit.first { it.id == 12L }.value, 1e-9)
        assertEquals(200.0, credit.first { it.id == 11L }.value, 1e-9)
    }

    private fun move(id: Long, party: Long, t: Long, amount: Double, given: Boolean, paired: Long? = null, opening: Boolean = false) =
        HudhudRanks.Move(id, party, t, amount, given, paired, opening)

    @Test fun `D49 not paid is owed over 30 days with no payment in 30, and the best leaves them out`() {
        val now = at(2026, 12, 4)
        val d = 24L * 60 * 60 * 1000
        val moves = listOf(
            move(1, 1, now - 60 * d, 1000.0, true), move(2, 1, now - 45 * d, 200.0, false),          // owes, last paid 45 days ago
            move(3, 2, now - 60 * d, 1000.0, true), move(4, 2, now - 10 * d, 200.0, false),          // paid 10 days ago
            move(5, 3, now - 5 * d, 1000.0, true),                                                    // owes 5 days only
            move(6, 4, now - 90 * d, 1000.0, true), move(7, 4, now - 80 * d, 1000.0, false),         // settled
            move(8, 5, now - 90 * d, 500.0, true, opening = true)                                     // an opening balance, never paid
        )
        assertEquals(setOf(1L, 5L), HudhudRanks.unpaidLong(moves, now))
        val buyers = listOf(HudhudRanks.Buyer(1, 9000.0, 3, 4), HudhudRanks.Buyer(2, 5000.0, 2, 2), HudhudRanks.Buyer(3, 4000.0, 1, 1))
        val best = HudhudRanks.best(buyers, HudhudRanks.unpaidLong(moves, now))
        assertEquals(listOf(2L, 3L), best.rows.map { it.id }); assertEquals(1, best.leftOut)
    }

    @Test fun `one item ranks in its own unit, other units are never added`() {
        val lines = listOf(
            sale(1, 10, 3000.0, product = 102, qty = 3.0, unit = "bag", rate = 1000.0),
            sale(2, 11, 5000.0, product = 102, qty = 5.0, unit = "bag", rate = 1000.0),
            sale(3, 10, 4000.0, product = 102, qty = 4.0, unit = "bag", rate = 1000.0),
            sale(4, 12, 900.0, product = 102, qty = 50.0, unit = "kg", rate = 18.0),
            sale(5, 13, 700.0, product = 100, qty = 99.0, unit = "bag", rate = 7.0)
        )
        val r = HudhudRanks.byItem(lines, setOf(102L), "bag")
        assertEquals("bag", r.unit)
        assertEquals(listOf(10L, 11L), r.rows.map { it.id })
        assertEquals(7.0, r.rows[0].qty, 1e-9); assertEquals(7000.0, r.rows[0].value!!, 1e-9)
        assertEquals(listOf("kg"), r.otherUnits)
        assertTrue(HudhudRanks.byItem(lines, setOf(999L), "bag").rows.isEmpty())
    }

    @Test fun `the most active counts dealings, a cash sale's two lines once, an opening balance never`() {
        val moves = listOf(
            move(1, 1, 10, 100.0, true), move(2, 1, 11, 100.0, false, paired = 1), move(3, 1, 12, 50.0, true),
            move(4, 2, 10, 10.0, true), move(5, 2, 11, 10.0, true), move(6, 2, 12, 10.0, true),
            move(7, 3, 10, 999.0, true, opening = true), move(8, 3, 99, 1.0, true)
        )
        assertEquals(listOf(2L to 3, 1L to 2), HudhudRanks.active(moves, 0, 50))
    }

    @Test fun `counts of customers, stock and companies, the rest said apart`() {
        val k = HudhudRanks.customerCounts(listOf(500.0, 0.0, 0.001, -200.0, 10.0))
        assertEquals(HudhudRanks.CustomerCounts(5, 2, 2, 1), k)
        val s = HudhudRanks.stockCounts(setOf(1, 2, 3, 4, 5), listOf(HudhudRanks.Shelf(1, 10.0), HudhudRanks.Shelf(1, 0.0),
            HudhudRanks.Shelf(2, 0.0), HudhudRanks.Shelf(3, null), HudhudRanks.Shelf(9, 50.0)))
        assertEquals(HudhudRanks.StockCounts(inStock = 1, listed = 5, out = 3, unknown = 1), s)
        val c = HudhudRanks.companies(listOf(1L to "Engro", 2L to "engro ", 3L to "FMC", 4L to null, 5L to " "))
        assertEquals(listOf("Engro", "FMC"), c.names); assertEquals(2, c.noCompany)
        val p = HudhudRanks.pesticides(listOf("Pesticide" to null, null to "Insecticide", "Fertilizer" to null, null to null, "دوائی" to null))
        assertEquals(HudhudRanks.Pesticides(3, 1), p)
    }
}
