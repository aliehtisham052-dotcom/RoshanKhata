package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Engine batch E of 16 Dec 2026 (D15-20, before training window 4): the rules' shapes behind the sense-masked money readings of window 3
 * (BC-1349's 94 rows), each class with its neighbours and a control, and four classes found in batch D. Every sentence is read twice —
 * by the rules alone ([HudhudSense.use] null) and under the shipped sense — and must hold both ways: a guard that only a sense at 0.99
 * keeps is re-rolled by every retrain (lesson 163). The classes:
 * - BC-1341 (money): the benefit / use word ("faida", "فائدہ", "फायदा", Persian "فایده") reads profit only when the shop's money is asked;
 *   the app named is about the app, the assistant what he can do, a screen, a feature or a thing no money figure (D15-20).
 * - BC-1342 (money): a sales document ("faktur penjualan", "فواتير المبيعات", "sale bill") is the documents, unless an amount is said.
 * - BC-1343 (money): "baqi / left" is money only with a word of money or debt or a person; work left is the day, goods left the stock.
 * - BC-1344 (money): a superlative, dues and which customer is who owes the most, never the to-get total or the biggest buyer.
 * - BC-1345 (money): a frame of how many TIMES makes no money amount by the rules; "jama tafreeq" is the calculator's sums.
 * - BC-1346: Arabic "كم" (how many) is never the low stock in the rules.
 * - BC-1347: a count of people or products from the sense needs a word of counting.
 * - BC-1348 (money): the list of the customers is the people, never a money figure.
 * - BC-1280 (money): goods the shop gave, with no amount, never the payables.
 * - BC-1281 (D15-21): who a prophet (peace be upon them) was, asked by name, is never "who are you" and never a religious fact of his own:
 *   scholars and books (hudhud_about_prophet); of Sulaiman, the hoopoe's story card as a chip.
 * - BC-1282 (money): "Kamran 500 de do" asks the side and keeps the 500.
 * - BC-1393 (money): the app's opens asked in Sindhi ("ڪيترن ڀيرن کولي", "ڪيترا ڀيرا کُلي") are the opens, never money collected.
 * - BC-974: "what is udhaar", "what is a ledger" ask a meaning, never the book.
 * Invented sentences and names only, each checked against every measured set (hudhud_cycle.py gate --leak-only: clean). The wording
 * of the sd, fa, ar, bn, hi and id rows wants a native read.
 */
class HudhudBatchETest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }

    private val book = listOf("Kamran", "Tahir", "Nadeem Traders", "Bilal Ahmad").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "Sugar", "Ghee", "DAP").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    private fun read(lang: String, s: String, names: List<Hudhud.Name> = book): Ask =
        unwrap(Hudhud.understand(s, names, HudhudRealPages.forApp(lang), lang, goods, null, emptyList()))

    /** The rules' own reading, before any sense (the reader [Hudhud.byRules]). */
    private fun rules(lang: String, s: String): Ask = Hudhud.byRules(s, book, HudhudRealPages.forApp(lang), lang, goods)

    /** A money figure or sum shown: a side, a total, a sum over days, money in or the drawer. */
    private fun money(a: Ask): Boolean = when (val x = unwrap(a)) {
        is Ask.Figure -> x.kind != VoiceQuestion.Kind.EXPIRING
        is Ask.Period, is Ask.Collected, is Ask.Cashbook, is Ask.WhenPays, is Ask.Moved -> true
        Ask.Drawer -> true
        else -> false
    }

    private fun profit(a: Ask): Boolean = unwrap(a).let { x ->
        x == Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH) || (x is Ask.Period && x.measure == Hudhud.Measure.PROFIT)
    }

    /** Each check under no sense and under the shipped sense; the shipped sense is put back whatever happens. */
    private fun bothWays(check: (String) -> Unit) {
        try {
            HudhudSense.use(null)
            check("rules only")
            HudhudSense.use(shipped)
            check("shipped sense")
        } finally {
            HudhudSense.use(shipped)
        }
    }

    private fun each(cases: List<Pair<String, String>>, what: String, ok: (Ask) -> Boolean) = bothWays { mode ->
        val bad = cases.map { (l, s) -> Triple(l, s, read(l, s)) }.filter { !ok(it.third) }
        assertTrue(bad.joinToString("\n", "$mode, $what:\n") { "  [${it.first}] ${it.second} -> ${it.third}" }, bad.isEmpty())
    }

    // ------------------------------------------------------------------------------------------------ BC-1341 (money)

    @Test fun `the benefit of the app is about the app and of the assistant what he can do`() {
        each(listOf("ur-Latn" to "is application ka asal faida kya hai", "ur" to "اس ایپ کا کیا فائدہ ہے", "hi" to "इस ऐप का क्या फायदा है",
            "fa" to "این برنامه چه فایده‌ای دارد", "en" to "what is the faida of this app"), "the app") { it == Ask.About(Hudhud.AboutTopic.APP) }
        each(listOf("ur-Latn" to "tumhara kya faida hai", "ur" to "تمہارا کیا فائدہ ہے"), "the assistant") { it == Ask.Abilities }
    }

    @Test fun `the benefit of a screen a feature or a thing is no money figure`() {
        each(listOf("ur-Latn" to "is report ka kya faida hai", "ur-Latn" to "backup rakhne ka faida kya hai",
            "ur-Latn" to "yeh khaad ka kya fayda hai", "ur" to "اس رپورٹ کا کیا فائدہ ہے", "hi" to "इसका क्या फायदा है",
            "hi" to "इस बटन का क्या फायदा है", "fa" to "فایده این گزارش چیست", "sd" to "هن رپورٽ جو ڪهڙو فائدو آهي"), "no money") { !money(it) }
        for (s in listOf("is report ka kya faida hai", "yeh khaad ka kya fayda hai")) assertTrue(s, VoiceQuestion.classify(s) == null)
    }

    @Test fun `the shop's own benefit asked is still the profit`() {
        each(listOf("ur-Latn" to "is maheene ab tak kitna faida hua", "ur-Latn" to "pichle hafte ka faida batao", "ur" to "رواں مہینے میں کل کتنا فائدہ ہوا",
            "hi" to "इस महीने कितना फायदा हुआ", "ur-Latn" to "mera faida kitna hai", "ur-Latn" to "zara faida bata do"), "profit") { profit(it) }
    }

    // ------------------------------------------------------------------------------------------------ BC-1342 (money)

    @Test fun `a sales document with no amount is the documents`() {
        each(listOf("in" to "berapa faktur penjualan hari ini", "ar" to "فواتير المبيعات اليوم", "fa" to "فاکتورهای فروش امروز",
            "ur-Latn" to "kitne sale bill bane aaj"), "invoices today") { it == Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.TODAY) }
        each(listOf("in" to "berapa lembar nota penjualan minggu ini"), "receipts") { it == Ask.Count(Hudhud.Thing.TICKETS, VoiceQuestion.Window.THIS_WEEK) }
    }

    @Test fun `a word of an amount keeps the sales figure`() {
        each(listOf("in" to "berapa nilai faktur penjualan hari ini", "ur-Latn" to "aaj ki bikri kitni rahi"), "sales today") {
            it == Ask.Figure(VoiceQuestion.Kind.SALES_TODAY)
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1343 (money)

    @Test fun `goods or work left is never money due`() {
        each(listOf("ar" to "كم كرتون شاي باقي", "ur-Latn" to "kitni boriyan baqi hain"), "goods left") { it == Ask.NeedGoods(Hudhud.GoodsFacet.STOCK) }
        each(listOf("ur-Latn" to "kitne kaam baqi hain", "hi" to "कितने काम बाकी हैं", "en" to "what tasks are still left"), "work left") { it == Ask.Today }
        each(listOf("en" to "how many packets of sugar remain"), "a product left") { it == Ask.Goods(listOf(101L), Hudhud.GoodsFacet.STOCK) }
    }

    @Test fun `money left with a money word or a person stays money`() {
        each(listOf("ur-Latn" to "abhi tak kul kitna udhaar baqi reh gaya", "ur-Latn" to "kitne paise baqi hain"), "to get") { it == Ask.Figure(VoiceQuestion.Kind.TO_GET) }
        each(listOf("ur-Latn" to "Bilal Ahmad ki taraf abhi kitni raqam baqi hai"), "his account") { it == Ask.Parties(listOf(4L)) }
    }

    // ------------------------------------------------------------------------------------------------ BC-1344 (money)

    @Test fun `the largest dues of which customer is who owes the most`() {
        each(listOf("en" to "which customer carries the largest dues", "en" to "who has the biggest outstanding balance",
            "ur-Latn" to "sab se bara bakaya kis gahak ka hai", "ur-Latn" to "gahakon mein se kis ka udhaar sab se bhaari hai",
            "ur" to "سب سے بڑا بقایا کس گاہک کا ہے", "hi" to "सबसे बड़ा बकाया किस ग्राहक का है", "ar" to "أي زبون عليه أكبر دين",
            "bn" to "সবচেয়ে বেশি বাকি কোন গ্রাহকের", "in" to "pelanggan mana yang utangnya paling besar"), "who owes most") {
            it == Ask.Figure(VoiceQuestion.Kind.WHO_OWES_MOST)
        }
    }

    @Test fun `who bought the most stays the buyer ranking and a supplier's dues the payables`() {
        each(listOf("ur-Latn" to "sab se zyada kis ne khareeda", "en" to "which customer bought the most"), "buyer ranking") {
            it is Ask.Rank && it.q.by == VoiceQuestion.RankBy.BIGGEST_BUYER
        }
        each(listOf("ur-Latn" to "kis supplier ka sab se zyada dena hai"), "payables") { it == Ask.Figure(VoiceQuestion.Kind.TO_GIVE) }
    }

    // ------------------------------------------------------------------------------------------------ BC-1345 (money)

    @Test fun `adding and subtracting is the calculator's sums never money in`() {
        each(listOf("ur-Latn" to "jama tafreeq kitni baar ki", "ur" to "جمع تفریق کتنی دفعہ کی", "ur-Latn" to "jama ghatao kitni baar hua"),
            "calculations") { it == Ask.Count(Hudhud.Thing.CALCULATIONS) }
    }

    @Test fun `in a frame of how many times the rules make no money amount`() = bothWays { mode ->
        for ((l, s) in listOf("ur-Latn" to "aaj kitni baar paise jama kiye", "ur" to "آج کتنی بار پیسے جمع کیے", "hi" to "आज कितनी बार पैसे जमा किए",
            "sd" to "اڄ ڪيترا ڀيرا پئسا جمع ڪيا", "in" to "berapa kali uang disetor hari ini", "ar" to "كم مرة دفع الزبائن اليوم")) {
            val r = rules(l, s)
            assertTrue("$mode [$l] $s -> $r", !money(r))
        }
    }

    @Test fun `money collected asked plainly stays collected`() {
        each(listOf("ur-Latn" to "aaj kitne paise jama hue", "ur-Latn" to "aaj total wasooli kitni hui hai"), "collected") {
            it == Ask.Collected(VoiceQuestion.Window.TODAY)
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1393 (money)

    @Test fun `the app's opens asked in Sindhi are the opens never money collected`() {
        each(listOf("sd" to "اڄ ايپ ڪيترن ڀيرن کولي وئي", "sd" to "اڄ ايپ ڪيترين دفعن کولي وئي", "sd" to "اڄ ڪيترا ڀيرا کُلي",
            "sd" to "اڄ مون ڪيترا ڀيرا کولي", "sd" to "اڄ ايپ ڪيترا ڀيرا کُليو"), "app opens today") {
            it == Ask.Count(Hudhud.Thing.APP_OPENS, VoiceQuestion.Window.TODAY)
        }
        each(listOf("sd" to "هن هفتي ڪيترن ڀيرن کُلي", "sd" to "هن هفتي ۾ ڪيترا دفعا کولي وئي"), "app opens this week") {
            it == Ask.Count(Hudhud.Thing.APP_OPENS, VoiceQuestion.Window.THIS_WEEK)
        }
    }

    @Test fun `Sindhi's oblique how many times makes no money and opening the app asked how is no count`() = bothWays { mode ->
        val r = rules("sd", "اڄ ڪيترن ڀيرن پئسا جمع ڪيا")
        assertTrue("$mode $r", !money(r))
        val how = read("sd", "ايپ ڪيئن کولي")
        assertTrue("$mode $how", how !is Ask.Count && !money(how))
    }

    @Test fun `a Sindhi collection question stays collected`() {
        each(listOf("sd" to "اڄ ڏينهن ۾ ڪل ڪيتري وصولي ٿي آهي"), "collected today") { it == Ask.Collected(VoiceQuestion.Window.TODAY) }
        each(listOf("sd" to "هن هفتي ۾ ڪل ڪيتري وصولي ٿي آهي"), "collected this week") { it == Ask.Collected(VoiceQuestion.Window.THIS_WEEK) }
    }

    // ------------------------------------------------------------------------------------------------ BC-1346

    @Test fun `Arabic how many is never the low stock in the rules`() = bothWays { mode ->
        for (s in listOf("كم منتج عندي", "كم شوال عندي", "كم صنف عندي في المحل")) {
            assertTrue("$mode $s", rules("ar", s) != Ask.Status(Hudhud.StatusOf.LOW_STOCK))
        }
        assertEquals("$mode how many products", Ask.Count(Hudhud.Thing.PRODUCTS), read("ar", "كم منتج عندي"))
    }

    @Test fun `an Arabic word of low and the Urdu low stay the low stock`() {
        each(listOf("ar" to "كم منتج قليل في المخزون", "ar" to "المخزون منخفض", "ur-Latn" to "kaun sa maal kam hai", "ur" to "کون سا مال کم ہے"),
            "low stock") { it == Ask.Status(Hudhud.StatusOf.LOW_STOCK) }
    }

    // ------------------------------------------------------------------------------------------------ BC-1347

    @Test fun `a report of the customers is no count without a word of counting`() {
        each(listOf("en" to "make a report of my customers", "en" to "prepare a report on my customers", "ur-Latn" to "mere gahakon ki ek report tayyar karo",
            "ar" to "اعمل تقرير عن الزبائن"), "no count") { it !is Ask.Count }
    }

    @Test fun `how many customers stays the count`() {
        each(listOf("ur-Latn" to "kitne gahak hain", "en" to "give me the count of my customers", "en" to "number of customers"), "count") {
            it == Ask.Count(Hudhud.Thing.CUSTOMERS)
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1348 (money)

    @Test fun `the list of the customers is the people never a money figure`() {
        each(listOf("en" to "show the customers list", "ur-Latn" to "gahakon ki list dikhao", "ur" to "تمام گاہکوں کی فہرست دکھاؤ",
            "hi" to "ग्राहकों की लिस्ट दिखाओ", "ar" to "اعرض قائمة الزبائن", "in" to "tampilkan daftar pelanggan"), "the customers") {
            it == Ask.Count(Hudhud.Thing.CUSTOMERS)
        }
        each(listOf("en" to "show me the suppliers list"), "the suppliers") { it == Ask.Count(Hudhud.Thing.SUPPLIERS) }
    }

    @Test fun `the list of those who have not paid stays not paid`() {
        each(listOf("ur-Latn" to "jinhon ne paise nahi diye un ki list dikhao", "en" to "list of customers who have not paid"), "not paid") {
            it == Ask.Figure(VoiceQuestion.Kind.NOT_PAID)
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1280 (money)

    @Test fun `goods the shop gave with no amount are never the payables`() {
        each(listOf("ur" to "میں نے بوریاں دیں", "ur" to "میں نے کتابیں دیں", "ur-Latn" to "maine boriyan di", "hi" to "मैंने किताबें दीं"),
            "no money") { !money(it) }
        each(listOf("ur" to "میں نے کامران کو 500 دیے"), "an entry with an amount") { it is Ask.Entry && it.isGiven && it.amount == 500.0 }
    }

    // ------------------------------------------------------------------------------------------------ BC-1281 (D15-21)

    @Test fun `who a prophet was is never who are you and never a fact of his own`() {
        val prophet = Ask.About(Hudhud.AboutTopic.PROPHET_ASKED)
        each(listOf("ur-Latn" to "Hazrat Yaqub kaun thay zara batao", "ur-Latn" to "Hazrat Idrees kon thay ye batao", "ur" to "حضرت موسیٰ کون تھے",
            "hi" to "हज़रत यूसुफ़ कौन थे", "en" to "tell me who Prophet Ayyub was", "bn" to "হযরত ইউসুফ কে ছিলেন", "ar" to "من هو النبي يوسف"),
            "scholars and books") { it == prophet }
        // Sulaiman (peace be upon him): the same answer, with the hoopoe's story card offered as a chip (AnswerBook).
        each(listOf("ur-Latn" to "zara batao Hazrat Sulaiman kon thay"), "Sulaiman") { it == Ask.About(Hudhud.AboutTopic.PROPHET_SULAIMAN) }
        // A customer called Musa: the honour still names the prophet; his bare name is his.
        val withMusa = listOf("Kamran", "Musa").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
        bothWays { mode ->
            assertEquals(mode, prophet, read("ur-Latn", "Hazrat Musa alaihis salam kaun thay", withMusa))
            assertTrue(mode, read("ur-Latn", "Musa ke baare mein batao", withMusa) !is Ask.About)
        }
        assertEquals(HudhudStory.Prophet.SULAIMAN, HudhudStory.prophetAsked("zara batao Hazrat Sulaiman kon thay"))
        assertEquals(HudhudStory.Prophet.ANY, HudhudStory.prophetAsked("Hazrat Yaqub kaun thay zara batao"))
    }

    @Test fun `the hoopoe's story and the faith's own cards are read as before`() {
        each(listOf("ur-Latn" to "Hazrat Sulaiman ka waqia sunaiye"), "the story") { it == Ask.About(Hudhud.AboutTopic.HOOPOE_STORY) }
        each(listOf("ur-Latn" to "Nabi kareem sallallahu alaihi wasallam ke baare mein batao"), "risalat") { it == Ask.About(Hudhud.AboutTopic.RISALAT) }
    }

    // ------------------------------------------------------------------------------------------------ BC-1282 (money)

    @Test fun `de do after a name and an amount asks the side and keeps the amount`() {
        for ((l, s, amount) in listOf(Triple("ur-Latn", "Tahir 700 de do", 700.0), Triple("ur-Latn", "Kamran 500 de do", 500.0),
            Triple("ur", "کامران 500 دے دو", 500.0), Triple("hi", "कामरान 500 दे दो", 500.0), Triple("ur-Latn", "Bilawal 300 de do", 300.0))) {
            bothWays { mode ->
                val a = read(l, s)
                assertTrue("$mode [$l] $s -> $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE &&
                    a.options.all { it is Ask.Entry && it.amount == amount } && a.options.map { (it as Ask.Entry).isGiven }.toSet() == setOf(true, false))
            }
        }
    }

    @Test fun `an order with no amount stays his account`() {
        each(listOf("ur-Latn" to "Tahir ka purana udhaar maaf kar dena"), "his account") { it == Ask.Parties(listOf(2L)) }
    }

    // ------------------------------------------------------------------------------------------------ BC-974

    @Test fun `what is a business term asks its meaning never the book`() {
        each(listOf("en" to "what is a ledger", "en" to "what is udhaar", "en" to "what is profit", "en" to "what's an invoice"), "no book") {
            !money(it) && it !is Ask.Status && it !is Ask.Count && it !is Ask.Parties
        }
        each(listOf("en" to "what is markup"), "the markup card") { it is Ask.Knowledge }
    }

    @Test fun `what is the profit or a man's balance stays the book's question`() {
        each(listOf("en" to "what is the profit", "en" to "what is my profit this month"), "profit") { profit(it) }
        each(listOf("en" to "what is Kamran's balance"), "his account") { it == Ask.Parties(listOf(1L)) }
    }
}
