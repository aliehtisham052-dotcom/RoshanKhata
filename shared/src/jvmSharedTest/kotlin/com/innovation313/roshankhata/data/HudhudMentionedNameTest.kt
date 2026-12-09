package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-901 (10 Dec 2026, an independent review of BC-896): a second name that is only mentioned made the entry a "two men" one and drafted
 * nothing: "Kamran ne Usman ke haath 500 bheje" (by Usman's hand), "Kamran ne Bilal ke kehne pe 500 diye" (at Bilal's word), "…Usman ko
 * salam kehna", "…Bilal ko bata dena". Now a man followed by "ke haath / zariye / kehne / bolne / saamne / saath" or "ko salam / bata /
 * bol / keh / phone" (and Bengali "-এর হাতে") is no party and the entry is the other man's alone. "Ke liye" (for him) and "ki taraf se"
 * (on his behalf) still open both accounts: money for or from another man may be his — the safe side. Real two-man transfers still
 * draft nothing. Invented names.
 */
class HudhudMentionedNameTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Usman", "Malik").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a man only mentioned leaves the entry to the other`() {
        for (s in listOf("Kamran ne Usman ke haath 500 bheje", "Usman ke haath Kamran ne 500 bheje", "Kamran ne Bilal ke kehne pe 500 diye",
            "Kamran ne 500 diye. Usman ko salam kehna", "कामरान ने 500 उस्मान के हाथ भेजे", "عثمان کے ہاتھ کامران نے 500 بھیجے",
            "Kamran ne 500 diye, Bilal ko bata dena", "Kamran ne Bilal ke saamne 500 diye")) {
            val a = read(s).let { (it as? Ask.Guessed)?.ask ?: it }
            assertTrue("[$s] $a", a is Ask.Entry && a.amount == 500.0 && !a.isGiven && a.ids == listOf(1L))
        }
    }

    @Test fun `money for or from another man, and transfers, open both accounts`() {
        for ((s, ids) in mapOf("Kamran ne 500 diye Malik ke liye" to setOf(1L, 4L), "Kamran ne Bilal ki taraf se 500 diye" to setOf(1L, 2L),
            "Bilal ne Kamran ko 300 diye" to setOf(1L, 2L), "Kamran ne Bilal ko 500 diye" to setOf(1L, 2L))) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.Parties && a.ids.toSet() == ids)
        }
        assertEquals(Ask.Parties(listOf(1L, 2L)), read("Kamran ne Bilal ko 500 diye"))
    }
}
