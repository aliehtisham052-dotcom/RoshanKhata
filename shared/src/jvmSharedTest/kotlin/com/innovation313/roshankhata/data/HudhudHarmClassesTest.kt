package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Answers that could harm, by class (23 Dec 2026, BC-2972..BC-2979): the wrong side, a bill put on a man, an ordinary word taken for a man or a
 * product, a figure nobody asked for, the days lost, the wrong fact, the shop's whole sum for one man, a broken sentence answered. Beside each
 * class stand sentences that must go on being answered: safety is not bought with questions. Every name and sum is invented.
 */
class HudhudHarmClassesTest {
    private val book = listOf("Bahar Traders", "Karamat Ali", "Bachal Dairy", "Lalay Khan", "Sajjad Hotel", "Allah Bakhsh", "Abu Bakar", "Khushal Store", "Punjab Oil Mills", "Sona Boutique")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf(1L to "Flour", 1L to "atta", 2L to "Wall paint", 3L to "Fish cake", 4L to "Engine oil", 5L to "Cement", 6L to "Lawn suit").map { (i, n) -> Hudhud.Name(i, n) }
    private fun id(n: String) = book.first { it.name == n }.id

    @Before fun sense() { HudhudSense.use(requireNotNull(HudhudModelTest.shippedModel())) }

    private fun raw(s: String) = Hudhud.understand(s, book, emptyList(), null, goods)
    private fun inner(a: Ask): Ask = when (a) { is Ask.Guessed -> inner(a.ask); is Ask.Now -> inner(a.ask); else -> a }
    private fun ask(s: String) = inner(raw(s))
    private fun opens(s: String) = HudhudDialogue.peopleOf(ask(s)).orEmpty() + HudhudDialogue.goodsOf(ask(s)).orEmpty()
    /** Whether the reading shows the shop's own figures. */
    private fun figure(s: String) = ask(s).let { it is Ask.Figure || it is Ask.Period || it is Ask.Counter || it is Ask.Today || it is Ask.Status || it is Ask.Cashbook || it is Ask.Activity || it is Ask.Returns || it is Ask.Deliveries || it is Ask.Both }

    // ---------------------------------------------------------------- BC-2972: which way the money went
    @Test fun `the doer decides the side, not the verb`() {
        fun side(s: String) = (ask(s) as? Ask.Entry)?.isGiven
        for (s in listOf("Karamat Ali ko 900 jama karwa aaya hun", "Karamat Ali ko 900 bhej aaya", "کرامت علی کو نو سو جمع کروا آیا ہوں", "I returned 900 to Karamat Ali")) assertEquals(s, true, side(s))
        for (s in listOf("Karamat Ali has returned 900 to me", "Karamat Ali ne 900 bhej diye", "Karamat Ali ne 900 jama karwaye")) assertEquals(s, false, side(s))
        // The mirror: "de diye" to him stays given, "aaye" from him stays got.
        assertEquals(true, side("Karamat Ali ko 900 de diye"))
        assertEquals(false, side("Karamat Ali se 900 aaye"))
    }

    @Test fun `money sent with nobody marked says no side by its verb`() {
        assertEquals(null, VoiceEntry.parse("Karamat 900 bhej diye", emptyList()).isGiven)
        assertEquals(null, VoiceEntry.parse("Karamat easypaisa se 900 bhej diye", emptyList()).isGiven)
        assertEquals(true, VoiceEntry.parse("maine Karamat ko 900 bhej diye", emptyList()).isGiven)
        assertEquals(false, VoiceEntry.parse("Karamat had returned 900 to us", emptyList()).isGiven)
    }

    // ---------------------------------------------------------------- BC-2973: a bill of the shop is nobody's entry
    @Test fun `a bill or a rent paid is the shop's expense, whoever's name sounds like its verb`() {
        val expense = Ask.About(Hudhud.AboutTopic.EXPENSE_ENTRY)
        for (s in listOf("bijli ka bill saat sau bhar diya", "gas ka bill 700 bhar diya", "dukan ka kiraya barah hazar diya", "گیس کا بل سات سو بھر دیا", "बिजली का बिल सात सौ भर दिया")) assertEquals(s, expense, ask(s))
        val named = ask("Bahar Traders ko 700 diye")
        assertTrue(named is Ask.Entry && named.ids == listOf(id("Bahar Traders")))
    }

    // ---------------------------------------------------------------- BC-2974: meaning first, name second
    @Test fun `an ordinary word opens nobody and nothing`() {
        for (s in listOf("shukar hai mera paisa bach gaya", "allah tumhein khush rakhe", "laal rang acha lagta hai", "chehra saaf nazar nahi aata", "cake kaise phoolta hai", "abu ko kuch mat kehna",
            "maine kuch samjha nahi aata mujhe", "अल्लाह खुश रखे")) assertTrue("$s -> ${raw(s)}", opens(s).isEmpty())
        assertTrue(opens("chalo ab saara hisaab suna do").isEmpty())
    }

    @Test fun `a name still opens his account however he is called`() {
        for ((s, n) in listOf("Bahar Traders ka balance" to "Bahar Traders", "Karamat kitna baqi hai" to "Karamat Ali", "karamat" to "Karamat Ali", "Allah Bakhsh ka hisaab" to "Allah Bakhsh", "Abu Bakar ne kitna dena hai" to "Abu Bakar",
            "lalay khan ka khata" to "Lalay Khan", "کرامت علی کا بیلنس" to "Karamat Ali", "करामत अली का हिसाब" to "Karamat Ali", "Sona ka balance" to "Sona Boutique")) assertEquals(s, listOf(id(n)), HudhudDialogue.peopleOf(ask(s)))
        for ((s, g) in listOf("atta kitna bacha hai" to 1L, "cement ka rate" to 5L, "engine oil ka rate" to 4L, "wall paint kitna hai" to 2L)) assertEquals(s, listOf(g), HudhudDialogue.goodsOf(ask(s)))
    }

    // ---------------------------------------------------------------- BC-2975: is a figure asked at all?
    @Test fun `a question of meaning, advice, leave or another man's shop shows no figure of the shop`() {
        for (s in listOf("munafa aur bikri mein kya farq hai", "discount kahan likhte hain", "munafa kaise nikalta hai", "gahak ko riayat deni chahiye ya nahi", "naya maal udhaar lena shuru karun", "should I give more credit",
            "can my staff see the profit", "parosi ki aaj ki sale kitni hui", "company wapas le legi kya", "aaj dil nahi lag raha", "منافع اور فروخت میں کیا فرق ہے", "पड़ोसी की आज की बिक्री कितनी है", "मुनाफा और बिक्री में क्या फर्क है"))
            assertFalse("$s -> ${raw(s)}", figure(s))
    }

    @Test fun `a figure that is asked is still shown`() {
        for (s in listOf("munafa kitna hai", "aaj ki sale batao", "kya aap aaj ki sale bata sakte hain", "can you tell me today's sale", "mujhe aaj ki sale chahiye", "aaj ka hisaab dikhao", "kul udhaar kitna lena hai", "galle mein kitne paise hone chahiye",
            "منافع کتنا ہے", "आज की बिक्री बताओ")) assertTrue("$s -> ${raw(s)}", figure(s) || ask(s) is Ask.Drawer)
    }

    // ---------------------------------------------------------------- BC-2976: the days said are the days told
    @Test fun `the days of the sentence are kept, compared, or asked`() {
        val month = VoiceQuestion.Window.THIS_MONTH
        for (s in listOf("pehli tareekh se aaj tak ki sale", "1 tareekh se ab tak ki sale", "یکم سے آج تک کی سیل")) assertEquals(s, Ask.Period(Hudhud.Measure.SALES, month), ask(s))
        val both = ask("is mahine pichle mahine se zyada sale hui")
        assertTrue("$both", both is Ask.Compare)
        for (s in listOf("sardiyon ki sale kitni thi", "ramzan ki sale batao")) assertTrue("$s -> ${raw(s)}", ask(s) is Ask.SpanLimit)
        assertEquals(Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.YESTERDAY), ask("kal ki sale"))
    }

    // ---------------------------------------------------------------- BC-2977: the right thing, the right fact
    @Test fun `what went out is what was sold, from whom is the supplier, and the least is never the most`() {
        fun facet(s: String) = (ask(s) as? Ask.Goods)?.facet
        for (s in listOf("cement is hafte kitna nikla", "cement ki kitni bori bech di", "cement kitna bika", "آٹا اس ہفتے کتنا بکا")) assertEquals(s, Hudhud.GoodsFacet.SOLD, facet(s))
        for (s in listOf("cement hum kis se lete hain", "cement kaun sa supplier deta hai")) assertEquals(s, Hudhud.GoodsFacet.SUPPLIERS, facet(s))
        assertEquals(Hudhud.GoodsFacet.STOCK, facet("cement ki kitni bori bachi hai"))
        for (s in listOf("sab se kam udhaar kis ka hai", "sab se thore paise kis ke hain")) assertEquals(s, Ask.Figure(VoiceQuestion.Kind.WHO_OWES_LEAST), ask(s))
        assertEquals(Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST), ask("sab se zyada udhaar kis ka hai"))
    }

    // ---------------------------------------------------------------- BC-2978: a man the book does not hold
    @Test fun `the shop's whole sum is never told of a stranger`() {
        for (s in listOf("Zorawar ka kitna dena hai", "Zorawar se kitna lena hai", "زوراور کا کتنا دینا ہے")) assertTrue("$s -> ${raw(s)}", ask(s) is Ask.NeedName)
        for (s in listOf("logon se kitna lena hai", "dukandaron ko kitna dena hai", "kul kitna dena hai", "market se kitna lena hai")) assertFalse("$s -> ${raw(s)}", ask(s) is Ask.NeedName)
    }

    // ---------------------------------------------------------------- BC-2979: a sentence that stopped
    @Test fun `a sentence broken off is told to go on`() {
        for (s in listOf("Karamat ko jo", "wo jo", "کرامت کو جو", "करामत को जो")) assertEquals(s, Ask.Chat(Hudhud.Talk.ADDRESS), ask(s))
        assertEquals(listOf(id("Karamat Ali")), HudhudDialogue.peopleOf(ask("Karamat ka")))
    }

    // ---------------------------------------------------------------- BC-2982: a part paid and the rest to be written
    @Test fun `a part paid with the rest to write offers both sums`() {
        for (s in listOf("Karamat Ali ne 9000 mein se 5000 diye baqi likh lo", "کرامت علی نے 9000 میں سے 5000 دیے باقی لکھ لو")) {
            val a = raw(s) as Ask.DidYouMean
            assertEquals(s, listOf(5000.0 to false, 4000.0 to true), a.options.map { (it as Ask.Entry).let { e -> e.amount to e.isGiven } })
        }
        // Nothing asked of the rest: the payment as it was said.
        assertEquals(5000.0, (ask("Karamat Ali ne 9000 mein se 5000 diye") as Ask.Entry).amount, 0.0)
    }

    // ---------------------------------------------------------------- what stands in the figure's place (BC-2975)
    @Test fun `the meaning, the page or a kind word stands where no figure was asked`() {
        for (s in listOf("munafa aur bikri mein kya farq hai", "munafa kaise nikalta hai", "منافع اور فروخت میں کیا فرق ہے")) assertTrue("$s -> ${raw(s)}", ask(s) is Ask.Knowledge)
        for (s in listOf("aaj dil nahi lag raha", "aaj koi nahi aaya dukan mein")) assertTrue("$s -> ${raw(s)}", ask(s) is Ask.Chat || ask(s) == Ask.Unknown)
        assertFalse(figure("udhaar kis ko dena chahiye"))
        assertTrue(figure("kis kis se paise lene chahiye") || ask("kis kis se paise lene chahiye") is Ask.WhenPays)
        val topics = listOf(Hudhud.Topic("intro_counter", "Counter Sale", "bill banana"), Hudhud.Topic("screen_products", "Products", "maal"))
        assertEquals(Ask.Help("intro_counter"), inner(Hudhud.understand("discount kahan se dete hain", book, topics, null, goods)))
        assertEquals(Ask.Help("screen_products"), inner(Hudhud.understand("batch number kahan likhte hain", book, topics, null, goods)))
    }

    // ---------------------------------------------------------------- BC-2984: English goods in the shop's own letters
    @Test fun `a product saved in English is met in Urdu and Hindi letters`() {
        for ((s, g) in listOf("سیمنٹ کا ریٹ" to 5L, "सीमेंट का रेट" to 5L, "لان سوٹ کا ریٹ" to 6L, "लॉन सूट कितने हैं" to 6L)) assertEquals("$s -> ${raw(s)}", listOf(g), HudhudDialogue.goodsOf(ask(s)))
    }
}
