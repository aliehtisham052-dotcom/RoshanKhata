package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.Window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The second round of the review of 24 Dec 2026 (BC-3730..BC-3738). Beside each class stand sentences that go on being answered. Every name and sum is invented. */
class HudhudCountedNotPaidTest {
    private val book = listOf("Kamran Butt", "Bilal Ahmad", "Omega Traders", "شام لال").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "DAP").mapIndexed { i, n -> Hudhud.Name(101L + i, n) }
    private val kamran = listOf(1L)

    @Before fun sense() { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel())) }

    private fun raw(s: String, language: String? = null) = Hudhud.understand(s, book, emptyList(), language, goods, null)
    private fun inner(a: Ask): Ask = when (a) { is Ask.Guessed -> inner(a.ask); is Ask.Now -> inner(a.ask); else -> a }
    private fun ask(s: String, language: String? = null) = inner(raw(s, language))
    private fun entry(s: String, language: String? = null) = ask(s, language).let { it as? Ask.Entry ?: error("$s -> $it") }

    // ---------------------------------------------------------------- BC-3730: how many is not how much
    @Test fun `goods counted without a unit are no money`() {
        for ((s, said) in listOf("Kamran ko 3 urea diye" to "3 urea", "Kamran ko do urea diye" to "do urea", "urea 3 Kamran ko di" to "urea 3", "Kamran ko 2 mobile diye" to "2 mobile", "Kamran ko 2 dawai di" to "2 dawai",
            "کامران کو 3 یوریا دیے" to "3 یوریا")) {
            val e = entry(s)
            assertEquals(s, 0.0, e.amount, 0.0)
            assertEquals(s, said, e.goods)
        }
        // A price beside the count, a price of the product, and plain money.
        for ((s, v) in listOf("Kamran ko 3 urea 4500 diye" to 4500.0, "Kamran ko 500 urea ke diye" to 500.0, "Kamran ko 5000 urea diye" to 5000.0, "urea 4500 Kamran ko di" to 4500.0,
            "Kamran ko 50 diye" to 50.0, "Kamran ko 500 cash diye" to 500.0)) assertEquals(s, v, entry(s).amount, 0.0)
    }

    @Test fun `the Khata microphone asks for the sum too`() {
        val product: (String) -> Boolean = { VoiceEntry.spokenKey(it) in setOf("urea", "surf") }
        assertTrue(VoiceEntry.onlyCounts("Kamran ko 3 surf diye", null, product))
        assertFalse(VoiceEntry.onlyCounts("Kamran ko 3 surf 4500 diye", null, product))
        assertFalse(VoiceEntry.onlyCounts("Kamran ko 500 diye", null, product))
        assertNull(VoiceEntry.parse("Kamran ko 2 mobile diye", emptyList()).amount)
    }

    // ---------------------------------------------------------------- BC-3731, BC-3732: a sum read whole
    @Test fun `a part as large as the sum before it is asked`() {
        for (s in listOf("Kamran ko 5 hazaar bara sau diye", "Kamran ko paanch hazaar bara sau diye")) assertFalse("$s -> ${raw(s)}", ask(s) is Ask.Entry)
        assertEquals(10_200.0, entry("Kamran ko 10 hazaar do sau diye").amount, 0.0)
        assertEquals(160.0, entry("Kamran ko ek sau saath rupay diye").amount, 0.0)
        for (s in listOf("Kamran ko 4-5 hazaar diye", "Kamran ko 1/2 lakh diye")) assertFalse("$s -> ${raw(s)}", ask(s) is Ask.Entry)
    }

    @Test fun `an Indonesian sum with its dots opens the form`() {
        assertEquals(5000.0, entry("Kamran bayar 5.000", "id").amount, 0.0)
        assertEquals(1_500_000.0, entry("Kamran bayar 1.500.000", "in").amount, 0.0)
        assertFalse(ask("Kamran bayar 5.000", "id").let { it is Ask.Entry && it.isGiven })
    }

    @Test fun `the best guess of the microphone is weighed in its own language`() {
        assertEquals(1, VoiceEntry.bestCandidate(listOf("Kamran bayar", "Kamran bayar lima ribu"), listOf("Kamran Butt"), "id") { 0.0 })
    }

    // ---------------------------------------------------------------- BC-3733: nobody is passed over
    @Test fun `a second name the book does not hold is said`() {
        for (s in listOf("Kamran ka balance aur Tahir ka balance", "Kamran aur Tahir ka balance", "Tahir aur Kamran ka balance"))
            assertEquals(s, Ask.Both(Ask.Parties(kamran), Ask.Exists(emptyList(), "Tahir")), ask(s))
        assertEquals(setOf(1L, 2L), (ask("Kamran aur Bilal ka balance") as Ask.Parties).ids.toSet())
        assertEquals(Ask.Parties(kamran), ask("Kamran ka balance"))
    }

    // ---------------------------------------------------------------- BC-3734: the days and the fact asked
    @Test fun `the days said are the days told`() {
        assertEquals(Ask.Person(kamran, Hudhud.Facet.ENTRIES, Window.LAST_MONTH), raw("Kamran ki pichle mahine kitni entries"))
        assertEquals(Ask.Person(kamran, Hudhud.Facet.ENTRIES), ask("Kamran ki kitni entries hain"))
        assertEquals(Hudhud.DatedOf.ACTIVITY, (raw("parson kitna udhaar diya") as Ask.OnDays).of)
        assertEquals(Ask.Figure(VoiceQuestion.Kind.TO_GET), ask("kitna udhaar diya hai abhi tak"))
        assertTrue("${raw("har hafte kitni sale hoti hai")}", raw("har hafte kitni sale hoti hai") is Ask.SpanLimit)
        assertEquals(Ask.Unknown, ask("kal kitni sale hogi"))
        assertEquals(Ask.Activity(Window.THIS_MONTH), ask("is mahine udhaar sale kitni hui"))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.SALES_MONTH), ask("is mahine sale kitni hui"))
        assertEquals(Ask.Parties(listOf(4L)), ask("شام لال نے کتنا دیا"))
    }

    @Test fun `the thing asked is the thing told`() {
        assertTrue((ask("is mahine kiraya kitna diya") as Ask.Cashbook).spent)
        assertEquals(Ask.Goods(listOf(102L), Hudhud.GoodsFacet.STOCK), (ask("Urea ki jagah DAP kitni hai") as Ask.Goods).copy(window = null))
        assertFalse(HudhudExplain.asked("dukan ka hisab tafseel se batao"))
        assertTrue(HudhudExplain.asked("tafseel se batao"))
        assertFalse(ask("Kamran ki limit nahi barhani") is Ask.Limit)
        assertFalse(ask("sab se sasta gahak kis se liya") is Ask.Cheapest)
    }

    // ---------------------------------------------------------------- BC-3735: given, and what he will do with it
    @Test fun `a giving that is done stays an entry beside a promise`() {
        for (s in listOf("Kamran ko 500 udhaar diya kal wapas karega", "کامران کو 500 ادھار دیا کل واپس کرے گا")) {
            val e = entry(s)
            assertEquals(s, 500.0, e.amount, 0.0)
            assertTrue(s, e.isGiven)
            assertNull("$s: tomorrow is his promise's day, not the entry's", e.day)
        }
        for (s in listOf("Kamran ko 500 diye jayenge", "Kamran ko 500 diye wapas nahi karega", "Kamran kal 500 dega")) assertFalse("$s -> ${raw(s)}", ask(s) is Ask.Entry)
    }

    // ---------------------------------------------------------------- BC-3736: "same answer" only when it is
    @Test fun `asked again with another figure is no same answer`() {
        val env = object : HudhudTurn.Env {
            override fun text(key: String) = key
            override fun callMe(): String? = null
            override val reports = true
            override fun offer(ask: Ask, card: AnswerCard): Ask? = null
            override fun extras(ask: Ask, frame: HudhudReply.Frame): HudhudReply.Extras? = null
        }
        val q = Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        fun plan(figure: String, s: HudhudDialogue.State) =
            HudhudTurn.plan(env, "aaj ki sale", true, q, AnswerCard(AnswerCard.Mood.CALM, figure = figure), s, emptyList(), emptyList(), emptyList(), "ur-Latn") { k, _ -> k }
        val start = HudhudDialogue.State(book = 1L, who = "o", at = 1_000L)
        val first = plan("Rs 5,000", start)
        val then = HudhudReply.after(start, q, false, 2_000L, first.sig, first.frame, "Rs 5,000")
        assertEquals(HudhudReply.Plan.SAME_AGAIN, plan("Rs 5,000", then).frame.plan)
        assertFalse(plan("Rs 7,000", then).frame.plan == HudhudReply.Plan.SAME_AGAIN)
    }

    // ---------------------------------------------------------------- BC-1128: whose payment is late (the owner, 24 Dec 2026)
    @Test fun `whose payment is late is those he is to get from`() {
        for ((s, l) in listOf("kis ki payment late hai" to "ur-Latn", "kis kis ki payment late ho gayi" to "ur-Latn", "payment kis ki late hai" to "ur-Latn", "kis ki raqam late hai" to "ur-Latn",
            "kis ki paymant let hai" to "ur-Latn", "kis ki adaigi mein der hai" to "ur-Latn", "kis ki payment abhi tak nahi aayi" to "ur-Latn", "kin logon ki payment delay hai" to "ur-Latn",
            "کس کی پیمنٹ لیٹ ہے" to "ur", "کس کس کی ادائیگی میں دیر ہے" to "ur", "کس کی رقم نہیں آئی" to "ur", "किसकी पेमेंट लेट है" to "hi", "किस का पैसा लेट है" to "hi",
            "whose payment is late" to "en", "whose payments are delayed" to "en", "let me know whose payment is late" to "en", "دفعة من متأخرة" to "ar", "من تأخر في الدفع" to "ar",
            "پرداخت چه کسی دیر شده" to "fa", "ڪنهن جي پيمينٽ ليٽ آهي" to "sd", "কার টাকা দেরি হচ্ছে" to "bn", "কার পেমেন্ট লেট" to "bn", "pembayaran siapa yang terlambat" to "id"))
            assertEquals("[$l] $s", Ask.Figure(VoiceQuestion.Kind.NOT_PAID), ask(s, l))
    }

    @Test fun `the shop's own delay, a man and the other questions stay as they were`() {
        // Not turned by this rule: the shop's side, a supplier, whom he pays, a paper, a pending sum with no side, a count, "let me know".
        for (s in listOf("supplier ko dena late hai", "kis supplier ki payment late hai", "kis ko payment karni hai", "kaun sa bill late hai",
            "kis ki qist late hai", "kis ki payment baqi hai", "kitne logon ki payment late hai", "which supplier payment is late", "let me know whose payment is pending", "Kamran ki payment late hai"))
            assertFalse(s, VoiceQuestion.whosePaymentLate(s))
        assertEquals(Hudhud.Unsure.SIDE, (raw("kis ki payment baqi hai") as Ask.DidYouMean).unsure)
        for (s in listOf("supplier ko dena late hai", "kis supplier ki payment late hai")) assertEquals(s, Ask.Figure(VoiceQuestion.Kind.TO_GIVE), ask(s))
        assertEquals(Ask.Parties(kamran), ask("Kamran ki payment late hai"))
    }

    @Test fun `the shop's own late payments are what he owes, never those who owe him (BC-3801)`() {
        val owes = Ask.Figure(VoiceQuestion.Kind.TO_GIVE)
        for ((s, l) in listOf("meri payment kis ko late hai" to "ur-Latn", "main ne kis kis ko dena hai jo late hai" to "ur-Latn", "hamari taraf se kis ki payment late hai" to "ur-Latn",
            "meri taraf se kis kis ki payment late ho gayi" to "ur-Latn", "mujhe kis ko payment karni hai jo late hai" to "ur-Latn", "hum ne kis ko dene hain jo late ho gaye" to "ur-Latn",
            "hum ne kis ki payment late ki" to "ur-Latn", "kis ko hamari payment late hai" to "ur-Latn", "kis supplier ki payment late hai" to "ur-Latn", "supplier ko kis ki payment late hai" to "ur-Latn",
            "میری پیمنٹ کس کو لیٹ ہے" to "ur", "میں نے کس کس کو دینا ہے جو لیٹ ہے" to "ur", "ہماری طرف سے کس کی پیمنٹ لیٹ ہے" to "ur",
            "मेरी पेमेंट किसको लेट है" to "hi", "हमारी तरफ से किसकी पेमेंट लेट है" to "hi", "मुझे किस को पैसे देने हैं जो लेट हैं" to "hi",
            "whom do I owe that is late" to "en", "which payments from our side are late" to "en", "who am I late paying, to whom do I owe" to "en", "whose payment have I delayed" to "en"))
            assertEquals("[$l] $s", owes, ask(s, l))
    }

    @Test fun `money coming to him stays those who owe him, and an unsaid side is asked (BC-3801)`() {
        val owed = Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
        for (s in listOf("meri payment kis ne late ki hai", "meri payment kis ki taraf late hai", "mujhe kis kis ne dena hai jo late hai", "mujhe kis se lena hai jo late hai", "kis ki payment late hai"))
            assertEquals(s, owed, ask(s))
        val unsure = ask("meri payment kis ki late hai") as Ask.DidYouMean
        assertEquals(Hudhud.Unsure.SIDE, unsure.unsure)
        assertEquals(listOf(owed, Ask.Figure(VoiceQuestion.Kind.TO_GIVE)), unsure.options)
        // Not this question at all: an action, a count, a paper.
        for (s in listOf("kis ko late payment ka reminder bhejun", "kitne logon ko meri payment late hai", "meri kis ko qist late hai", "Kamran ki payment late hai"))
            assertEquals(s, null, VoiceQuestion.lateSide(s))
    }
}
