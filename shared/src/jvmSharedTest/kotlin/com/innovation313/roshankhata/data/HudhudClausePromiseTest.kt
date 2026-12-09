package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-898 (10 Dec 2026, an independent review of BC-891/BC-892): the promise, condition and debt guards read the WHOLE sentence, so a
 * payment done beside a promise ("कामरान ने 500 दिए, बाकी कल देगा।"), a time clause ("…jaise hi maal aaya") or a hedge ("…if I
 * remember correctly") drafted nothing. Now only the clauses that carry a figure decide ([VoiceQuestion.promiseOnly]): a done payment
 * there drafts, a promise, a condition, a debt or a guess there does not. The review's L3: a guess ("must have paid", "shayad", "शायद")
 * is never an entry. The review's L2: a done payment beside a condition is his entry, never the shop-wide to-give figure. Invented names.
 */
class HudhudClausePromiseTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.any { drafts(it) }
        else -> false
    }

    @Test fun `a done payment beside a promise or a time clause is drafted`() {
        for (s in listOf("कामरान ने 500 दिए, बाकी कल देगा।", "Kamran ne 500 diye jaise hi maal aaya", "Kamran paid 500 if I remember correctly",
            "Kamran ne 500 diye baqi kal dega", "Kamran ne 500 diye, baqi 1000 agle hafte dega", "কামরান 500 টাকা দিয়েছে, বাকি কাল দেবে",
            "کامران نے 500 دیے، باقی کل دے گا", "Kamran ne 500 diye jab maal aaya", "Kamran ne 500 diye, agar aur maal chahiye to bata dena")) {
            val a = read(s).let { (it as? Ask.Guessed)?.ask ?: it }
            assertTrue("[$s] $a", a is Ask.Entry && a.amount == 500.0 && !a.isGiven && a.ids == listOf(1L))
        }
    }

    @Test fun `a promise, a condition, a debt or a guess with the figure drafts nothing`() {
        for (s in listOf("agar Kamran 400 de to likh dena", "if Kamran pays 400 write it", "कामरान 500 देगा।", "Kamran must have paid 500 yesterday",
            "Kamran ne shayad 500 diye", "शायद कामरान ने 500 दिए", "شاید کامران نے 500 دیے", "Kamran ne 500 nahi diye, kal dega",
            "জদি কামরান 400 দেয় তাহলে লিখে রাখো", "Kamran probably paid 500")) {
            val a = read(s)
            assertFalse("[$s] $a", drafts(a))
        }
    }

    @Test fun `the clauses are cut where a figure's own clause ends`() {
        assertTrue(VoiceQuestion.promiseOnly("Kamran 500 dega"))
        assertFalse(VoiceQuestion.promiseOnly("Kamran ne 500 diye, baqi kal dega"))
        assertTrue(VoiceQuestion.promiseOnly("Kamran ne 500 nahi diye, kal dega"))
        assertEquals(listOf("Kamran ne 500 diye", "jaise hi maal aaya"), VoiceQuestion.moneyClauses("Kamran ne 500 diye jaise hi maal aaya"))
        // No digits: the whole sentence, as before.
        assertTrue(VoiceQuestion.promiseOnly("Kamran paanch sau dega"))
    }

    @Test fun `a condition beside a payment never brings the shop's figure`() {
        val a = read("Kamran ne 500 diye, agar aur maal chahiye to bata dena")
        assertFalse("$a", a is Ask.Both || a is Ask.Figure)
    }
}
