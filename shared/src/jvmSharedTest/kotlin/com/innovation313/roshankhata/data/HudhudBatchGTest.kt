package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Engine batch G of 16 Dec 2026 (the last engine batch before the release APK): six classes found in batch E and training window 4b, each
 * with its neighbours and a control. Every sentence is read twice — by the rules alone ([HudhudSense.use] null) and under the shipped
 * sense — and must hold both ways (lesson 163). The classes:
 * - BC-1350 (money): an order to give with the receiver marked ("Kamran ko 500 de do") keeps the amount and asks the side, the shop giving
 *   first; to take from him ("Kamran se 500 le lo") the shop getting first. An order is never drafted by itself (BatchB); the amount is
 *   never lost; "de dena" stays a promise; anything else in the sentence leaves it as before.
 * - BC-1351: Sindhi's and Indonesian's everyday words of paying ("ڏين", "ڏنا", "bayar", "telat bayar") are words of money for the guards.
 * - BC-1352: English "how many sales invoices this week" counts the invoices; "total of sales invoices this week" is the sales figure.
 * - BC-1353: a help page only for a word of the page's own feature, or a how / where; never for a day, "I" or a word every page holds.
 * - BC-1354 (D15-20): the benefit of a screen or a feature is that screen's help page; of a thing that is not the app, no figure; Sindhi
 *   "فائدو" is "faida".
 * - BC-1395 (money): more Sindhi forms of "how many times did the app open" (other verbs, word orders, "وار", "اوپن", "لاگ ان", the app by
 *   its name) are the app's opens, never money collected.
 * Invented sentences and names only, written without reading any measured set. The sd and id rows want a native read.
 */
class HudhudBatchGTest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model (app/src/main/assets/hudhud/sense.bin) is needed" }

    private val book = listOf("Kamran", "Tahir", "Nadeem Traders", "Bilal Ahmad").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }
    private val goods = listOf("Urea", "Sugar", "Ghee", "DAP").mapIndexed { i, n -> Hudhud.Name(100L + i, n) }

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    private fun read(lang: String, s: String): Ask =
        unwrap(Hudhud.understand(s, book, HudhudRealPages.forApp(lang), lang, goods, null, emptyList()))

    private fun money(a: Ask): Boolean = when (val x = unwrap(a)) {
        is Ask.Figure -> x.kind != VoiceQuestion.Kind.EXPIRING
        is Ask.Period, is Ask.Collected, is Ask.Cashbook, is Ask.WhenPays, is Ask.Moved -> true
        Ask.Drawer -> true
        else -> false
    }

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

    // ------------------------------------------------------------------------------------------------ BC-1350 (money)

    private fun askedFirst(a: Ask, given: Boolean, id: Long, amount: Double): Boolean =
        a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE && a.options.size == 2 &&
            a.options.all { it is Ask.Entry && it.amount == amount && it.ids == listOf(id) } &&
            (a.options[0] as Ask.Entry).isGiven == given && (a.options[1] as Ask.Entry).isGiven == !given

    @Test fun `an order to give with ko keeps the amount and asks, the shop giving first`() {
        val cases = listOf(
            Triple("ur-Latn", "Tahir ko 800 de do", 2L), Triple("ur-Latn", "Kamran ko 650 rupay de dein", 1L),
            Triple("ur-Latn", "Bilal Ahmad ko 450 de dijiye", 4L),
            Triple("ur", "طاہر کو 875 روپے دے دو", 2L),
            Triple("hi", "ताहिर को 800 दे दो", 2L), Triple("hi", "कामरान को 650 रुपये दे दीजिए", 1L))
        for ((l, s, id) in cases) bothWays { mode ->
            val a = read(l, s)
            assertTrue("$mode [$l] $s -> $a", askedFirst(a, true, id, s.filter { it.isDigit() }.toDouble()))
        }
    }

    @Test fun `an order to take with se keeps the amount and asks, the shop getting first`() {
        for ((l, s) in listOf("ur-Latn" to "Tahir se 900 le lo", "ur" to "طاہر سے 900 لے لو", "hi" to "ताहिर से 900 ले लो")) bothWays { mode ->
            val a = read(l, s)
            assertTrue("$mode [$l] $s -> $a", askedFirst(a, false, 2L, 900.0))
        }
    }

    @Test fun `the order reader keeps to a man, the mark, one figure and the tail`() {
        val n = book
        assertEquals(true, Hudhud.orderSide("Tahir ko 800 de do", n))
        assertEquals(false, Hudhud.orderSide("Tahir se 800 le lo", n))
        // Controls: no mark (BC-1282 asks), the doer said, two figures, goods, a mark that does not fit the order, a long sentence.
        for (s in listOf("Tahir 800 de do", "Tahir ne 800 de diye", "Tahir ko 800 de do aur 300 le lo", "Tahir ko 5 bori Urea de do",
            "Tahir se 800 de do", "Tahir ko 800 le lo", "maine Tahir ko 800 de do", "Tahir ko kal subah 800 de do", "Tahir ko 800 de dena")) {
            assertEquals(s, null, Hudhud.orderSide(s, n))
        }
    }

    @Test fun `de do after a bare name still asks the side (BC-1282 unchanged)`() {
        bothWays { mode ->
            val a = read("ur-Latn", "Tahir 800 de do")
            assertTrue("$mode $a", a is Ask.DidYouMean && a.unsure == Hudhud.Unsure.SIDE)
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1351

    @Test fun `Sindhi and Indonesian words of paying are words of money`() {
        for (s in listOf("ڪهڙا گراهڪ دير سان پئسا ڏين ٿا", "ڪنهن ڪالهه رقم ڏني", "ڪنهن اڃا ڏيڻا آهن", "ڪهڙن گراهڪن اوڌر ڏني",
            "pelanggan mana yang suka telat bayar", "siapa yang belum membayar minggu ini", "berapa tagihan yang dibayar")) {
            assertTrue(s, VoiceQuestion.moneyWordSaid(s))
        }
        // Controls: a day ("ڏينهن"), the helper "ٻڌائي ڏيو" (tell me), plain lists.
        for (s in listOf("اڄ جو ڏينهن ڪيئن رهيو", "مون کي ٻڌائي ڏيو", "گراهڪن جي لسٽ ڏيکاريو", "daftar pelanggan saya")) {
            assertFalse(s, VoiceQuestion.moneyWordSaid(s))
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1352

    @Test fun `sales invoices counted are the invoices, their total the sales figure`() {
        each(listOf("en" to "how many sales invoices did we make this week", "en" to "how many sales invoices were made today"), "the invoices") {
            it is Ask.Count && it.thing == Hudhud.Thing.INVOICES
        }
        each(listOf("en" to "what is the total of sales invoices this week", "en" to "sales invoices total this month"), "the sales figure") {
            it == Ask.Period(Hudhud.Measure.SALES, VoiceQuestion.Window.THIS_WEEK) || it == Ask.Figure(VoiceQuestion.Kind.SALES_MONTH)
        }
        // Controls: receipts and plain sales stay the counter's tickets; plain total sales stays the sales.
        each(listOf("en" to "how many sales receipts today", "en" to "how many sales this week"), "the tickets") {
            it is Ask.Count && it.thing == Hudhud.Thing.TICKETS
        }
    }

    // ------------------------------------------------------------------------------------------------ BC-1353

    @Test fun `a weak word in a sentence that asks nothing of the app finds no page`() {
        each(listOf("ur-Latn" to "aaj kitni dafa paise jama hue", "ur" to "میں نے کاپیاں دیں", "hi" to "मैंने कॉपियाँ दीं",
            "ur-Latn" to "maine parson kitaabein di thin", "ur-Latn" to "gahakon ka total batao zara"), "no help page") { it !is Ask.Help }
    }

    @Test fun `a how or a feature word still finds its page`() {
        each(listOf("ur-Latn" to "backup kaise banate hain", "en" to "how can I make a fresh backup"), "a help page") { it is Ask.Help }
        // What a feature is, by the rules (the shipped sense reads "cashbook kya hai" as the cashbook itself, its own learnt reading).
        val pages = HudhudRealPages.forApp("ur-Latn")
        assertEquals(Ask.Help("intro_cashbook"), Hudhud.byRules("cashbook kya hai", book, pages, "ur-Latn", goods))
    }

    // ------------------------------------------------------------------------------------------------ BC-1354 (D15-20)

    @Test fun `the benefit of a screen or feature is that screen's help page`() {
        val cases = listOf(
            Triple("ur-Latn", "cashbook ka kya faida hai", "intro_cashbook"), Triple("ur", "کیش بک کا کیا فائدہ ہے", "intro_cashbook"),
            Triple("hi", "कैशबुक का क्या फायदा है", "intro_cashbook"), Triple("sd", "ڪيش بڪ جو ڪهڙو فائدو آهي", "intro_cashbook"),
            Triple("ur-Latn", "is report ka asal faida kya hai", "screen_sales_report"), Triple("ur-Latn", "backup lene ka kya faida", "intro_backup"),
            Triple("sd", "بيڪ اپ جو ڪهڙو فائدو آهي", "intro_backup"), Triple("ur-Latn", "calculator ka kya faida hai", "screen_calc"))
        for ((l, s, key) in cases) bothWays { mode -> assertEquals("$mode [$l] $s", Ask.Help(key), read(l, s)) }
    }

    @Test fun `the benefit of a thing that is not the app shows no figure`() {
        each(listOf("ur-Latn" to "yeh beej ka kya fayda hai", "ur-Latn" to "is spray ka kya faida hai", "sd" to "هن ٻج جو ڪهڙو فائدو آهي"),
            "no figure") { !money(it) && it !is Ask.Help }
    }

    @Test fun `Sindhi faido of a span is the profit, as faida is`() {
        each(listOf("sd" to "هن مهيني ۾ فائدو ڪيترو ٿيو آهي", "sd" to "هن مهيني ڪيترو فائدو ٿيو"),
            "the month's profit") { it == Ask.Figure(VoiceQuestion.Kind.PROFIT_MONTH) }
    }

    // ------------------------------------------------------------------------------------------------ BC-1395 (money)

    @Test fun `more Sindhi forms of the app's opens are the opens`() {
        each(listOf(
            "sd" to "اڄ ڪيترا ڀيرا ايپ کولي", "sd" to "اڄ ايپ ڪيترو ڀيرو کلي", "sd" to "ايپ کي اڄ ڪيترا ڀيرا کوليم",
            "sd" to "ڪالهه ايپ ڪيترا ڀيرا کلي", "sd" to "اڄ ڪيترا وار کليو", "sd" to "اڄ ايپ کي ڪيترا وار کوليو",
            "sd" to "اڄ ڪيترا ڀيرا روشن کاتو کليو", "sd" to "روشن کاتو اڄ ڪيترا ڀيرا کليو", "sd" to "اڄ ڪيترا ڀيرا لاگ ان ٿيو",
            "sd" to "اڄ ڪيترا ڀيرا ڪاتو اوپن ٿيو", "sd" to "اڄ ايپ ڪيترا دفعه کولي", "sd" to "هن هفتي ايپ ڪيترا ڀيرا کولي وئي",
            "sd" to "اڄ ڪيترا ڀيرا کوليو اٿم ايپ"), "the app's opens") { it is Ask.Count && it.thing == Hudhud.Thing.APP_OPENS }
    }

    @Test fun `Sindhi money questions and how to open stay what they were`() {
        each(listOf("sd" to "هن هفتي دڪان تي ڪيتري وصولي ٿي"), "money collected") { it is Ask.Collected }
        each(listOf("sd" to "ايپ ڪيئن کولجي", "sd" to "اڄ ڪيترا ڀيرا پئسا مليا"), "not the opens") {
            !(it is Ask.Count && it.thing == Hudhud.Thing.APP_OPENS)
        }
    }
}
