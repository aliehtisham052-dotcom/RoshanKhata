package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.Window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The classes of the review of 24 Dec 2026 (BC-3540..BC-3551): a "not" in any spelling, sums as people write them, who paid whom, the right man, the days
 * said, and the right fact. Beside each class stand sentences that must go on being answered. Every name, sum and sentence is invented.
 */
class HudhudMeantAsSaidTest {
    private val book = listOf("Kamran Butt", "Bilal Ahmad", "Ali Raza", "Omega Traders", "Waheed Khan", "Sana", "Badal", "Durga Das").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP", "Sugar", "Door", "Lawn suit").mapIndexed { i, n -> Hudhud.Name(101L + i, n) }
    private fun id(n: String) = (book + goods).first { it.name == n }.id
    private val kamran = listOf(id("Kamran Butt"))

    @Before fun sense() { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel())) }

    private fun raw(s: String, language: String? = null, before: Ask? = null) = Hudhud.understand(s, book, emptyList(), language, goods, before)
    private fun inner(a: Ask): Ask = when (a) { is Ask.Guessed -> inner(a.ask); is Ask.Now -> inner(a.ask); else -> a }
    private fun ask(s: String, language: String? = null, before: Ask? = null) = inner(raw(s, language, before))
    private fun drafts(a: Ask): Boolean = a is Ask.Entry || a is Ask.Entries || a is Ask.DidYouMean && a.options.any { drafts(inner(it)) }
    private fun sum(s: String) = (ask(s) as? Ask.Entry)?.amount

    // ---------------------------------------------------------------- BC-3542: one list of "not"
    @Test fun `money denied is never drafted, whatever the spelling`() {
        for ((s, l) in listOf("Kamran ne 500 nai diye" to "ur-Latn", "Kamran ne 500 nae diye" to "ur-Latn", "کامران نے 500 نہی دیے" to "ur", "कामरान ने 500 नहि दिए" to "hi",
            "Kamran 500 দেয় নাই" to "bn", "Kamran ما دفع لي 500" to "ar", "Kamran مدفعش 500" to "ar", "Kamran 500 پرداخت نکرد" to "fa", "Kamran blm bayar 500" to "id",
            "Kamran 500 diye bina chala gaya" to "ur-Latn", "کامران 500 دیے بغیر چلا گیا" to "ur", "Kamran dint pay 500" to "en", "Kamran 500 mat de do" to "ur-Latn"))
            assertFalse("$s -> ${raw(s, l)}", drafts(raw(s, l)))
        // Said without a "not", or a "without" of something else: drafted as before.
        assertEquals(500.0, sum("Kamran ne 500 diye"))
        assertEquals(500.0, sum("Kamran ne 500 bina bataye diye"))
        assertFalse(NotWords.said("nai motor li"))
        assertFalse(NotWords.said("aaj tak 500 diye"))
    }

    @Test fun `what was not done is never answered with those that did`() {
        assertEquals(Ask.Figure(VoiceQuestion.Kind.NOT_PAID), ask("kaun time pe paise nahi deta"))
        for (s in listOf("Urea kis ne nahi li", "kis supplier se maal nahi aaya", "is hafte kya nahi bika")) assertEquals(s, Ask.Unknown, ask(s))
        assertEquals(Ask.Status(Hudhud.StatusOf.CHEQUES), ask("kaun sa cheque bounce nahi hua"))
        assertEquals(Ask.Goods(listOf(id("Urea")), Hudhud.GoodsFacet.BUYERS), (ask("Urea kis ne li") as Ask.Goods).copy(window = null))
    }

    // ---------------------------------------------------------------- BC-3543: sums as people write them
    @Test fun `a sum is read whole or not at all`() {
        for ((s, v) in listOf("Kamran ko paanch so diye" to 500.0, "Kamran ko 5 hzar diye" to 5000.0, "Kamran ko 2 lacs diye" to 200_000.0, "Kamran ko sadhe 3 hazaar diye" to 3500.0,
            "کامران کو ساڑھے 3 ہزار دیے" to 3500.0, "कामरान को दो सौ साठ रुपये दिए" to 260.0, "Kamran ko ek sau saath rupay diye" to 160.0)) assertEquals(s, v, sum(s))
        for (s in listOf("Kamran ko 4-5 hazaar diye", "Kamran ko 10% diye")) assertNull("$s -> ${raw(s)}", sum(s))
        assertEquals("500 so diye", SumWords.spelt("500 so diye"))
    }

    @Test fun `an order keeps the whole sum`() {
        fun offered(s: String) = ((raw(s) as Ask.DidYouMean).options.first() as Ask.Entry).amount
        for ((s, v) in listOf("Kamran 12,500 de do" to 12_500.0, "کامران 12,500 دے دو" to 12_500.0, "Kamran ko 5 hazaar de do" to 5000.0, "Kamran ko teen sau rupay de do" to 300.0)) assertEquals(s, v, offered(s), 0.0)
        val two = (raw("Kamran ko 5k de do aur 200 le lo") as Ask.DidYouMean).options.first() as Ask.Entries
        assertEquals(listOf(5000.0 to true, 200.0 to false), two.entries.map { it.amount to it.isGiven })
    }

    @Test fun `English the is no Urdu were`() {
        for (s in listOf("I gave Kamran 500 the other day and 300 today", "Kamran paid me 500 on the phone and 300 in cash")) {
            val a = raw(s, "en")
            assertFalse("$s -> $a", (inner(a) as? Ask.Entry)?.amount == 300.0)
        }
        // Urdu's own "the" stays a balance.
        assertEquals(4000.0, sum("Kamran ne 9000 the 4000 diye"))
    }

    @Test fun `a rate is no total`() {
        for (s in listOf("Kamran ko 5 bori Urea di 4500 ke hisaab se", "Kamran ko 5 bori Urea di rate 4500", "gave Kamran 5 bags urea at 4500")) {
            val e = ask(s) as Ask.Entry
            assertEquals(s, 0.0, e.amount, 0.0); assertTrue(s, e.rate)
        }
    }

    // ---------------------------------------------------------------- BC-3544: who paid whom
    @Test fun `the payment is his who made it`() {
        assertEquals(Ask.Moved(listOf(id("Omega Traders")), Window.LAST_MONTH, got = false), ask("Omega Traders ko pichle mahine ki payment"))
        assertEquals(Ask.Moved(listOf(id("Omega Traders")), Window.LAST_MONTH, got = true), ask("Omega Traders ki pichle mahine ki payment"))
        assertEquals(Ask.Activity(Window.TODAY), ask("how much did I pay today", "en"))
        assertEquals(false, (ask("500 paid by Kamran", "en") as Ask.Entry).isGiven)
        assertEquals(true, (ask("500 received by Kamran", "en") as Ask.Entry).isGiven)
        assertEquals(listOf(false, true), (raw("Kamran ke bill mein se 3000 diye") as Ask.DidYouMean).options.map { (it as Ask.Entry).isGiven })
    }

    @Test fun `a second man the book does not hold stops the entry`() {
        for (s in listOf("Kamran gave Tahir 300", "Tahir gave Kamran 300", "Kamran aur Tahir ko 500 diye", "Kamran ne apne bhai ko 300 diye")) assertEquals(s, Ask.Parties(kamran), raw(s))
        assertEquals(kamran, (ask("Kamran ko 500 diye aur Urea wapas li") as? Ask.Entry)?.ids ?: kamran)
    }

    // ---------------------------------------------------------------- BC-3540, BC-3541: the man
    @Test fun `a stranger with a known first name is asked for`() {
        for (s in listOf("Kamran Khokhar balance", "Kamran Khokhar ne parson kitna diya", "Kamran Khokhar ne Sugar kab li", "Kamran Gul ka number")) assertTrue("$s -> ${raw(s)}", ask(s) is Ask.NeedName)
        assertEquals(emptyList<Long>(), (ask("paid 500 to Kamran Khokhar", "en") as Ask.Entry).ids)
        assertEquals(Ask.Person(kamran, Hudhud.Facet.PHONE), ask("Kamran Butt ka number"))
        assertEquals(Ask.Parties(kamran), ask("Kamran balance"))
    }

    @Test fun `a name that is a word too is the man`() {
        assertEquals(listOf(id("Sana")), HudhudDialogue.peopleOf(ask("Sana kaun hai")))
        assertEquals(id("Omega Traders"), (ask("Omega Traders ko 500 diye") as Ask.Entry).ids.single())
        assertEquals(id("Badal"), (ask("Badal ko 500 diye entry kar do") as Ask.Entry).ids.single())
        assertEquals(listOf(id("Door")), HudhudDialogue.goodsOf(ask("door kitne hain")))
        assertEquals(listOf(id("Lawn suit")), HudhudDialogue.goodsOf(ask("लॉन सूट कितने हैं", "hi")))
    }

    // ---------------------------------------------------------------- BC-3545: two questions in one sentence
    @Test fun `the second half is of the same man, goods and days`() {
        for (s in listOf("Kamran ka number kya hai aur kitna baqi hai", "what is Kamran's number and how much does he owe")) assertEquals(s, Ask.Both(Ask.Person(kamran, Hudhud.Facet.PHONE), Ask.Parties(kamran)), raw(s))
        assertEquals(Ask.Both(Ask.Period(Hudhud.Measure.PROFIT, Window.LAST_MONTH), Ask.Period(Hudhud.Measure.SALES, Window.LAST_MONTH)), raw("pichle mahine kitna munafa hua aur kitni sale hui"))
        assertEquals(Hudhud.GoodsFacet.STOCK, (((raw("Urea ka rate kya hai aur kitna baqi hai") as Ask.Both).second) as Ask.Goods).facet)
    }

    // ---------------------------------------------------------------- BC-3546: the days said
    @Test fun `the days said are the days told`() {
        assertEquals(Ask.Figure(VoiceQuestion.Kind.SALES_MONTH), ask("is mahine mei kitni sale hui"))
        assertNull(VoiceQuestion.datedOf("dukan mei kitni sale hui"))
        assertEquals(5, VoiceQuestion.datedOf("berapa penjualan bulan mei")?.month)
        for (s in listOf("Kamran ki last payment is mahine kitni thi", "how much did Kamran last pay this month")) assertEquals(s, Window.THIS_MONTH, VoiceQuestion.windowOf(s))
        assertEquals(Window.LAST_MONTH, VoiceQuestion.windowOf("pichle mahine ki sale"))
        assertEquals(Ask.Moved(kamran, Window.LAST_MONTH, got = true), ask("aur pichle mahine?", before = Ask.Parties(kamran)))
        assertEquals(Ask.Both(Ask.Cashbook(Window.THIS_MONTH, true), Ask.Cashbook(Window.LAST_MONTH, true)), ask("is mahine aur pichle mahine ke kharche ka farq"))
        assertTrue(raw("aaj, kal aur mele ki sale") is Ask.SpanLimit)
        assertEquals(Ask.Moved(kamran, Window.THIS_MONTH, got = false), ask("usko kitna diya", before = Ask.Moved(kamran, Window.THIS_MONTH, got = true)))
        assertEquals(Ask.Collected(Window.TODAY), ask("كم دخل اليوم", "ar"))
    }

    // ---------------------------------------------------------------- BC-3549, BC-3550: the right fact
    @Test fun `some of them are not all of them`() {
        assertTrue(raw("aaj kitne customers aaye") is Ask.Now)
        assertEquals(Ask.NeedGoods(Hudhud.GoodsFacet.STOCK), ask("Pepsi ka stock kitna hai"))
        assertEquals(Ask.Count(Hudhud.Thing.STAFF), ask("kitne mazdoor hain"))
        assertEquals(10_000.0, (ask("kitne customers ka baqaya 10000 rupay se zyada hai") as Ask.Tally).q.amount!!, 0.0)
        assertEquals(listOf(id("Urea")), (ask("DAP nahi Urea ka rate") as Ask.Goods).ids)
        assertFalse(ask("sab se zyada discount kis ne liya") is Ask.Rank)
        assertFalse(ask("aaj gaari nahi aayi") is Ask.Record)
        assertEquals(Ask.Unknown, ask("Urea ka kitna udhaar baqi hai"))
    }

    @Test fun `a secret is a secret whichever side its figures stand`() {
        for (s in listOf("4821 mera ATM PIN hai", "1234 is my password", "mera pin 4821")) assertTrue(s, HudhudNotebook.refuses(s))
        assertFalse(HudhudNotebook.refuses("Kamran ka number 03001234567"))
    }
}
