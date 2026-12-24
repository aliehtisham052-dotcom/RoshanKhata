package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The business suite held by CI (23 Dec 2026, BC-2680 to BC-2695): 1,034 everyday questions of a shop over a tidy book of six people and over a
 * crowded one ([BusinessSuite.messyPeople]). The floors are what was measured the day it was written; a wrong money side or sum is never let in.
 */
class BusinessSuiteTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val ur = "ur-Latn"
    private fun read(s: String, st: HudhudDialogue.State = HudhudDialogue.State(at = 1L), people: List<Hudhud.Name> = BusinessSuite.people, lang: String = ur) =
        HudhudDialogue.read(s, people, HudhudRealPages.forApp(lang), lang, BusinessSuite.goods, BusinessSuite.staff, st)
    private fun code(s: String, people: List<Hudhud.Name> = BusinessSuite.people) = BusinessSuite.code(read(s, people = people))
    private fun after(a: Hudhud.Ask) = HudhudDialogue.after(HudhudDialogue.State(at = 1L), a, false, 2L)

    private fun run(name: String, people: List<Hudhud.Name>, goods: List<Hudhud.Name>, right: Int, harmful: Int) {
        val got = BusinessSuite.rows.map { r -> val a = BusinessSuite.ask(r, people, goods); Triple(r, a, BusinessSuite.judge(r, a)) }
        val count = got.groupingBy { it.third }.eachCount()
        val bad = got.filter { it.third.ordinal <= BusinessSuite.Verdict.OTHER.ordinal }
        println("Business suite, $name book: $count of ${got.size}")
        val list = bad.joinToString("\n") { "  ${it.third} [${it.first.lang}] ${it.first.before} > ${it.first.said} => ${BusinessSuite.code(it.second)}" }
        assertEquals("a wrong side or sum:\n$list", 0, count[BusinessSuite.Verdict.MONEY] ?: 0)
        assertTrue("a figure, a man or days not asked for, ${bad.size} rows (at most $harmful):\n$list", bad.size <= harmful)
        assertTrue("right: ${count[BusinessSuite.Verdict.RIGHT]} (at least $right)", (count[BusinessSuite.Verdict.RIGHT] ?: 0) >= right)
    }

    @Test fun `the tidy book`() = run("tidy", BusinessSuite.people, BusinessSuite.goods, TIDY_RIGHT, TIDY_HARM)
    @Test fun `the crowded book`() = run("crowded", BusinessSuite.messyPeople, BusinessSuite.messyGoods, MESSY_RIGHT, MESSY_HARM)

    /** BC-2683: the shop's own words are no contact; the contact is found when he is really named. */
    @Test fun `a contact called by a word of the shop`() {
        val b = BusinessSuite.people + listOf("Sale Depot", "Kharcha", "Urea Wala", "Paisa Bhai", "Total", "Haan Ji").mapIndexed { i, n -> Hudhud.Name(50L + i, n) }
        assertEquals("Sales:TODAY", code("aaj kitni sale hui", b))
        assertEquals("Cashbook:TODAY", code("aaj kitna kharcha hua", b))
        assertEquals("Figure:TO_GET", code("haan ji kitne paise lene hain", b))
        assertEquals("Goods:PRICE:101", code("urea kitne ki hai", b))
        assertEquals("Parties:50", code("Sale Depot ka balance", b))
        assertEquals("Entry:gave:500:52", code("Urea Wala ko 500 diye", b))
        assertEquals("Entry:gave:500:54", code("Total ko 500 diye", b))
        assertEquals("nothing is set aside when nothing is said of them", b, Hudhud.saidBook(b, "Kamran Ali"))
    }

    /** BC-2691: another surname is another man. */
    @Test fun `a first name with somebody else's surname`() {
        assertEquals("NeedName:PHONE", code("Kamran Khokhar ka number"))
        assertEquals("Entry:got:500", code("Usman Cheema ne 500 diye"))
        assertEquals("Person:PHONE:1", code("Kamran Aly ka number"))
        assertEquals("Parties:1", code("Kamran bhai ka balance"))
    }

    /** BC-2680: explain more is of the last answer; with none he asks what. */
    @Test fun `explain it more`() {
        val margin = read("margin kya hota hai")
        assertTrue(margin is Hudhud.Ask.Knowledge)
        for (s in listOf("thora aur samjhao", "misaal do", "karobari zaban mein samjhao", "explain it in business terms", "simple words please", "مثال دے کر سمجھاؤ", "आसान शब्दों में समझाओ"))
            assertEquals(s, margin, read(s, after(margin)))
        for (s in listOf("thora aur samjhao", "explain more", "اور سمجھائیں")) assertEquals(s, HudhudExplain.WHAT, read(s))
        assertEquals("an entry's form is never opened again", HudhudExplain.WHAT, read("explain more", after(Hudhud.Ask.Entry(500.0, true, listOf(1L), emptyList()))))
        assertEquals("the entries behind a balance", Hudhud.Ask.Person(listOf(1L), Hudhud.Facet.ENTRIES), read("tafseel do", after(Hudhud.Ask.Parties(listOf(1L)))))
        assertFalse("a sentence with its own subject is a question", HudhudExplain.asked("margin samjhao"))
    }

    /** BC-2681: the shop's phone, address and e-mail only when they are asked for. */
    @Test fun `the shop's card is never a guess`() {
        for (s in listOf("explain this in business terms", "karobar ke liye koi mashwara do", "give me some advice for my business", "tell me something about business", "dukan par kya chal raha hai"))
            assertFalse("$s => ${code(s)}", code(s).startsWith("Shop"))
        assertEquals("Shop:PHONE", code("meri dukan ka number kya hai"))
        assertEquals("Shop:ADDRESS", code("meri dukan ka pata batao"))
        assertEquals("Shop:ALL", code("show my business profile"))
        assertEquals(Hudhud.Ask.Unknown, HudhudExplain.guarded("business", Hudhud.Ask.Guessed(Hudhud.Ask.Shop(Hudhud.ShopFacet.PHONE))))
    }

    /** BC-2682: a phone lost is the backup; who can see the data is privacy. */
    @Test fun `the phone lost`() {
        for (s in listOf("phone gum jaye to khata kaise bachega", "is my khata safe if my phone gets stolen", "فون چوری ہو جائے تو ڈیٹا کیسے بچے گا")) assertEquals(s, "faq_backup", HudhudExplain.lostPhone(s))
        assertEquals("faq_restore", HudhudExplain.lostPhone("phone toot gaya data wapas kaise laun"))
        assertEquals(null, HudhudExplain.lostPhone("mera data kaun dekh sakta hai"))
        assertEquals(null, HudhudExplain.lostPhone("3 mobile kharab nikle"))
    }

    /** BC-2684, BC-2685: the measure said, over the days said. */
    @Test fun `the days of a figure`() {
        val sale = after(Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY))
        assertEquals("Profit:TODAY", BusinessSuite.code(read("aur munafa?", sale)))
        assertEquals("today's own figure keeps its own form", Hudhud.Ask.Figure(VoiceQuestion.Kind.SALES_TODAY), read("aaj ki sale batao"))
        assertEquals("Cashbook:YESTERDAY", BusinessSuite.code(read("aur kal ka kharcha", sale)))
        for (s in listOf("peer ki sale", "mangal ko kitni sale hui", "budh ki sale", "jumerat ki sale", "itwar ko kitni sale hui thi")) assertEquals(s, "OnDays:SALES:w", code(s))
        assertEquals("money that went is not money that came", "Cashbook:TODAY", code("aaj kitne paise gaye"))
        assertEquals("Collected:YESTERDAY", code("kal kitne paise aaye the"))
        assertEquals("Sales:YESTERDAY", BusinessSuite.code(read("اور کل؟", sale, lang = "ur")))
        assertTrue("no named day in the cashbook: said, never another day's", read("mangal ka kharcha") is Hudhud.Ask.SpanLimit)
    }

    /** BC-2692: initials said by their letters. */
    @Test fun `initials said letter by letter`() {
        assertEquals("DAP کا ریٹ", HudhudExplain.spelledLetters("ڈی اے پی کا ریٹ") { it == "dap" })
        assertEquals("DAP का रेट", HudhudExplain.spelledLetters("डीएपी का रेट") { it == "dap" })
        assertEquals("جی کے", HudhudExplain.spelledLetters("جی کے") { it == "dap" })
    }

    /** B-05 (BC-1128: whose payment is late is who has not paid, the owner's word of 24 Dec 2026), B-06 (BC-1521). */
    @Test fun `whose payment is late is who has not paid, and whom to ask in Farsi`() {
        assertEquals(Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read("kis ki payment late hai"))
        assertEquals(Hudhud.Ask.Figure(VoiceQuestion.Kind.NOT_PAID), read("কার টাকা আসতে দেরি হচ্ছে", lang = "bn"))
        assertEquals("ASK:SIDE", code("kitna qarz baqi hai"))
        assertEquals("ASK:SIDE", code("kis ki payment baqi hai"))
        assertEquals(Hudhud.Ask.Remind, read("امروز از چه کسی پول بخواهم", lang = "fa"))
    }

    /** H-04, H-05. */
    @Test fun `one kind of expense and who stopped coming`() {
        assertEquals(Hudhud.Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH, spent = true, kind = "bijli"), read("bijli ka kharcha kitna hai"))
        assertEquals(Hudhud.Ask.Cashbook(VoiceQuestion.Window.THIS_MONTH, spent = true), read("kis cheez par zyada kharcha hua"))
        assertEquals(Hudhud.Ask.Advise(Hudhud.AdviseOf.LAPSED), read("kaun se gahak kai dinon se nahi aaye"))
    }

    /** B-12: the owner's own rate; asked which way, kept nowhere; the counter's own sum. */
    @Test fun `the tax of a sum at the rate said`() {
        assertEquals(HudhudTaxAsk.of(1180.0, 18.0, null), HudhudTaxAsk.read("1180 ke bill par 18 percent tax kitna hoga"))
        assertEquals(HudhudTaxAsk.of(1000.0, 18.0, KnowPrice.TAX_ON_TOP), HudhudTaxAsk.read("1000 par 18% tax upar laga kar batao"))
        assertEquals(HudhudTaxAsk.of(1180.0, 18.0, KnowPrice.TAX_INSIDE), HudhudTaxAsk.read("1180 mein 18 feesad tax shamil hai kitna tax bana"))
        assertEquals(180.0, AnswerKnowledge.taxOf(1000.0, 18.0, inside = false), 0.0)
        assertEquals(SaleMath.MAX_RATE, HudhudTaxAsk.MAX_SUM, 0.0)
        assertEquals(180.0, AnswerKnowledge.taxOf(1180.0, 18.0, inside = true), 0.0)
        assertEquals("a man's entry is no tax", null, HudhudTaxAsk.read("Kamran ko 5000 diye 18 percent tax"))
        val asked = read("1180 ke bill par 18 percent tax kitna hoga")
        assertEquals(HudhudTaxAsk.of(1180.0, 18.0, null), asked)
        assertEquals(HudhudTaxAsk.of(1180.0, 18.0, KnowPrice.TAX_INSIDE), read("shamil hai", after(asked)))
    }

    private companion object {
        const val TIDY_RIGHT = 1013; const val TIDY_HARM = 14
        const val MESSY_RIGHT = 956; const val MESSY_HARM = 21
    }
}
