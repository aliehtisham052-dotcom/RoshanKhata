package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The open held-out classes HC-01, HC-02 and HC-04 of the class bank, closed by class (19 Dec 2026). Every sentence is read with the
 * app's own help pages of its language, by the RULES alone and under the shipped sense, and must hold both ways (lesson 163).
 * - BC-1113: the held-out set is measured with the app's real pages ([HudhudRealPages.heldOut]), not three stubs; a how-to then opens
 *   its page in every language.
 * - BC-1540 (found by BC-1113): what the real pages opened for a sentence of the book: a span's invoices ("aaj ki invoices dikhao"),
 *   a bill that WAS added, a day word in a page's title ("Aaj kuch kharab ho gaya" took "aaj bill kaise add karun").
 * - BC-1114: the credit room left ([Hudhud.LimitAsk.ROOM]) carries the bank's label party_limit.
 * - BC-1543 (found by BC-1113): a courtesy and nothing else gets no help page by its words, read by the rules alone too.
 * - BC-1115: the total of a span's supplier bills is those days' bills with their sum ([Hudhud.Thing.BILLS]), never one paper's fields.
 * Invented sentences and names only.
 */
class HudhudPagesLimitBillsTest {

    private val shipped = requireNotNull(HudhudModelTest.shippedModel()) { "the shipped model is needed" }

    private val book = listOf("Javed", "Sultan", "Kashif").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun unwrap(a: Ask): Ask = when (a) {
        is Ask.Guessed -> unwrap(a.ask)
        is Ask.Now -> unwrap(a.ask)
        else -> a
    }

    private fun read(lang: String, s: String): Ask =
        unwrap(Hudhud.understand(s, book, HudhudRealPages.forApp(lang), lang, emptyList(), null, emptyList()))

    private fun bothWays(check: (String) -> Unit) {
        try {
            HudhudSense.use(null); check("rules only")
            HudhudSense.use(shipped); check("shipped sense")
        } finally {
            HudhudSense.use(shipped)
        }
    }

    private fun each(cases: List<Triple<String, String, Ask>>) = bothWays { how ->
        for ((lang, s, want) in cases) assertEquals("$how: [$lang] $s", want, read(lang, s))
    }

    // ------------------------------------------------------------------------------------------------ BC-1113: the contract

    @Test fun `the held-out set is read with the app's own pages of the row's language`() {
        val id = HudhudRealPages.heldOut("id")
        assertEquals(HudhudRealPages.forApp("in"), id)
        for (lang in listOf("en", "ur-Latn", "ur", "sd", "ar", "fa", "hi", "bn", "id")) {
            val pages = HudhudRealPages.heldOut(lang)
            assertTrue("$lang has the app's pages", pages.size > 3 && pages.any { it.key == "faq_backup" } && pages.any { it.key == "screen_bills" })
        }
    }

    @Test fun `a how-to opens its page in every language`() {
        each(listOf(
            Triple("ur-Latn", "app ka lock kaise lagate hain", Ask.Help("faq_lock")),
            Triple("ur-Latn", "zaban kaise badalte hain", Ask.Help("faq_language")),
            Triple("fa", "چطور زبان را عوض کنم", Ask.Help("faq_language")),
            Triple("in", "cara ganti bahasa", Ask.Help("faq_language")),
            Triple("sd", "ٻولي ڪيئن مٽائجي", Ask.Help("faq_language")),
            Triple("bn", "কিভাবে ব্যাকআপ নেব", Ask.Help("faq_backup")),
        ))
    }

    // ------------------------------------------------------------------------------------------------ BC-1540: no page for the book's own question

    @Test fun `the papers of a span are those days' papers, not the page that says how to make one`() {
        each(listOf(
            Triple("ur-Latn", "aaj ki invoices dikhao", Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.TODAY)),
            Triple("hi", "आज की इनवॉइस दिखाओ", Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.TODAY)),
            Triple("en", "invoices of this week", Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.THIS_WEEK)),
            Triple("bn", "এই সপ্তাহের ইনভয়েস", Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.THIS_WEEK)),
            Triple("bn", "আজ কোনো সাপ্লায়ার বিল যোগ হয়েছে", Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.TODAY)),
            Triple("ur-Latn", "aaj koi supplier bill add hua", Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.TODAY)),
        ))
    }

    @Test fun `making a paper or asking the way still opens its page, a day word in a title picks none`() {
        each(listOf(
            Triple("ur-Latn", "aaj invoice banana hai", Ask.Help("intro_documents")),
            Triple("ur-Latn", "aaj invoice kaise banaun", Ask.Help("intro_documents")),
            // "Aaj kuch kharab ho gaya" is the snapshot page's title: its "aaj" took this sentence before.
            Triple("ur-Latn", "aaj bill kaise add karun", Ask.Help("screen_bills")),
        ))
    }

    @Test fun `what changed over a span is the activity, never the snapshot page`() {
        bothWays { how ->
            for ((lang, s) in listOf("bn" to "এই সপ্তাহে কি কি বদলানো হয়েছে", "ur-Latn" to "is hafte kya kya badla gaya",
                    "fa" to "امروز در برنامه چه کارها شد")) {
                assertFalse("$how: [$lang] $s", read(lang, s) == Ask.Help("faq_snapshot"))
            }
        }
        for ((lang, s) in listOf("bn" to "এই সপ্তাহে কি কি বদলানো হয়েছে", "ur-Latn" to "is hafte kya kya badla gaya")) {
            assertTrue("[$lang] $s", read(lang, s) is Ask.Activity)
        }
    }

    @Test fun `a courtesy and nothing else is talk, never a help page`() {
        val thanks = Ask.Chat(Hudhud.Talk.THANKS)
        each(listOf(
            Triple("en", "thank you so much for your help", thanks),
            Triple("en", "thanks a lot for the help, bye", thanks),
            Triple("in", "terima kasih banyak atas bantuannya", thanks),
            Triple("sd", "سلام ادا", Ask.Salaam),
            Triple("ar", "السلام عليكم يا أخي", Ask.Salaam),
            Triple("bn", "আসসালামু আলাইকুম ভাই", Ask.Salaam),
        ))
    }

    // ------------------------------------------------------------------------------------------------ BC-1114: the credit room's label

    @Test fun `the credit room left carries party_limit, the advice and the habit no label`() {
        assertEquals("party_limit", Hudhud.labelOf(Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L))))
        assertNull(Hudhud.labelOf(Ask.Limit(Hudhud.LimitAsk.ADVICE, listOf(1L))))
        assertNull(Hudhud.labelOf(Ask.Limit(Hudhud.LimitAsk.HABIT, listOf(1L))))
    }

    @Test fun `how much more credit he can take is his room, in every script`() {
        each(listOf(
            Triple("ur-Latn", "Javed ko aur kitna maal udhaar de sakte hain", Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L))),
            Triple("ur-Latn", "Sultan ko kitna udhaar de sakta hun", Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(2L))),
            Triple("ur", "جاوید کو کتنا ادھار دے سکتا ہوں", Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L))),
            Triple("hi", "जावेद को कितना उधार दे सकता हूं", Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(1L))),
            Triple("en", "how much more credit can I give Kashif", Ask.Limit(Hudhud.LimitAsk.ROOM, listOf(3L))),
        ))
    }

    // ------------------------------------------------------------------------------------------------ BC-1115: the bills' total

    @Test fun `the total of a span's supplier bills is those days' bills with their sum`() {
        val today = Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.TODAY)
        val week = Ask.Count(Hudhud.Thing.BILLS, VoiceQuestion.Window.THIS_WEEK)
        each(listOf(
            Triple("ur-Latn", "aaj ke supplier bills ka jor kitna bana", today),
            Triple("ur-Latn", "bhai aaj ke supplier bills ki total raqam kya hai", today),
            Triple("ur", "بھائی آج کے سپلائر بلوں کی ٹوٹل رقم کیا ہے", today),
            Triple("hi", "भाई आज के सप्लायर बिलों की टोटल रकम क्या है", today),
            Triple("ur-Latn", "is hafte ke supplier bills ka total", week),
            Triple("en", "total of supplier bills this week", week),
            Triple("en", "what is the total of today's supplier bills", today),
            Triple("ar", "إجمالي فواتير المشتريات اليوم", today),
            Triple("fa", "مجموع فاکتورهای خرید امروز", today),
            Triple("bn", "আজকের সাপ্লায়ার বিলের মোট টাকা", today),
            Triple("in", "total nota pemasok hari ini", today),
            Triple("sd", "اڄ جي سپلائر بلن جو ڪل", today),
            // The shop's own invoices of a span with their total: the invoices made those days.
            Triple("ur-Latn", "aaj ki invoices ka total", Ask.Count(Hudhud.Thing.INVOICES, VoiceQuestion.Window.TODAY)),
        ))
    }
}
