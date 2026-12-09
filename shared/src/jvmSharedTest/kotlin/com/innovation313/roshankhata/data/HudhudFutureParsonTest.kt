package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-905 (10 Dec 2026, the P10 Hindi probe's K7): "parson" is the day after tomorrow as well as the day before yesterday, so a payment
 * still to come ("Tariq ka paisa parson tak aa jayega", "तारिक का पैसा परसों तक आ जाएगा", "طارق کا پیسہ پرسوں تک آ جائے گا") was answered
 * with what he paid two days AGO or his account as of a span — the opposite direction. With a future verb it is when he will pay. "Parson" with a past verb is still
 * two days ago. The days ahead said as "in 10 dinon", "इन 10 दिनों", "aainda" are the days ahead (the cash-flow page). Invented names.
 */
class HudhudFutureParsonTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Tariq").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, pages: List<Hudhud.Topic> = emptyList()): Ask =
        Hudhud.understand(s, book, pages, null, emptyList(), null, emptyList())

    @Test fun `parson with a future verb is when he will pay`() {
        for (s in listOf("Tariq ka paisa parson tak aa jayega", "तारिक का पैसा परसों तक आ जाएगा", "طارق کا پیسہ پرسوں تک آ جائے گا",
            "Tariq parson paise de dega")) {
            assertEquals(s, Ask.WhenPays(listOf(2L)), read(s))
        }
    }

    @Test fun `parson with a past verb is still two days ago`() {
        for (s in listOf("Tariq ne parson paise diye", "Tariq ne parson kitne diye")) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.OnDays && a.days.daysBack == 2)
        }
    }

    @Test fun `the days ahead said in more words are the cash flow page`() {
        val pages = HudhudRealPages.forApp("hi")
        for (s in listOf("इन 10 दिनों में कितना पैसा आना है", "आइंदा कितना पैसा आना है")) {
            assertEquals(s, Ask.Help("screen_cashflow"), read(s, pages))
        }
        val roman = HudhudRealPages.forApp("ur-Latn")
        assertEquals(Ask.Help("screen_cashflow"), read("in 10 dinon mein kitne paise aane hain", roman))
    }
}
