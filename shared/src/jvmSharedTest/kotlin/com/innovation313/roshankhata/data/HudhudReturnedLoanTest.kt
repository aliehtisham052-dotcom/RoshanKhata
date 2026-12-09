package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-900 (10 Dec 2026, an independent review of BC-893): a take verb anywhere in the sentence made "back" a taking back, so a loan
 * returned ("Kamran ne 500 liye the wo wapas kar diye", "…udhaar liye the, aaj wapas kar diye") was drafted as money GIVEN. Now taking
 * back is read only when the take verb belongs to the "back" clause itself ("wapas liye", "wapas le liye", "वापस लिए", "ফেরত নিল");
 * "wapas kar diye" is a giving back. Invented names and amounts.
 */
class HudhudReturnedLoanTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun side(s: String, amount: Double, id: Long): Boolean {
        val a = read(s).let { (it as? Ask.Guessed)?.ask ?: it }
        assertTrue("[$s] $a", a is Ask.Entry && a.amount == amount && a.ids == listOf(id))
        return (a as Ask.Entry).isGiven
    }

    @Test fun `a borrowed sum given back is got`() {
        for (s in listOf("Kamran ne 500 liye the wo wapas kar diye", "Kamran ne 500 udhaar liye the, aaj wapas kar diye",
            "कामरान ने 500 उधार लिए थे, आज वापस कर दिए", "کامران نے 500 ادھار لیے تھے، آج واپس کر دیے", "Kamran returned the 500 he borrowed")) {
            assertEquals(s, false, side(s, 500.0, 1L))
        }
        assertEquals(false, side("Bilal ne 400 udhaar liye the jo usne aaj lauta diye", 400.0, 2L))
    }

    @Test fun `money taken back is given`() {
        for (s in listOf("Kamran ne 700 wapas liye", "कामरान ने 700 वापस लिए", "Kamran ne 700 wapas le liye")) {
            assertEquals(s, true, side(s, 700.0, 1L))
        }
        assertEquals(true, VoiceEntry.parse("কামরান 700 টাকা ফেরত নিল", listOf("Kamran")).isGiven)
    }
}
