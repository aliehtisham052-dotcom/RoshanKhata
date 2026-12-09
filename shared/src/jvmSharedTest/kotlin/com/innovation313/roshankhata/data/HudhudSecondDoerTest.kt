package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-899 (10 Dec 2026, an independent review of BC-895): when a sentence has two figures, the doer of the second clause was put on the
 * first ("Kamran ko 800 ka saman diya usne 300 diye" drafted got 800 + gave 300, both turned round), and a second half with its own doer
 * took the first half's ("कामरान ने 1000 दिए, मैंने उसे 200 वापस किए" drafted got + got). Now a new doer ("maine", "usne", "میں نے", "اس نے",
 * "मैंने", "he", "সে") starts the next figure's clause once the first has its verb, a half with its own doer carries no other, and a
 * half that names nobody but "him" is the man the other half names. Bengali "মাল" (goods) is no longer the customer Malik. When the
 * sides cannot be read, his account opens and nothing is drafted. Invented names and amounts.
 */
class HudhudSecondDoerTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Malik").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun shape(a: Ask): String = when (a) {
        is Ask.Guessed -> shape(a.ask)
        is Ask.Entry -> (if (a.isGiven) "V" else "G") + a.amount.toLong() + "@" + a.ids.joinToString(",")
        is Ask.Entries -> a.entries.joinToString("+") { shape(it) }
        is Ask.Parties -> "P" + a.ids.joinToString(",")
        else -> a.javaClass.simpleName
    }

    @Test fun `the doer of the second clause is the second figure's`() {
        for ((s, want) in mapOf(
            "Kamran ko 800 ka saman diya usne 300 diye" to "V800@1+G300@1", "کامران کو 800 کا سامان دیا اس نے 300 دیے" to "V800@1+G300@1",
            "कामरान ने 1000 दिए, मैंने उसे 200 वापस किए" to "G1000@1+V200@1", "Kamran ne 1000 diye, maine use 200 wapas kiye" to "G1000@1+V200@1",
            "کامران نے 1000 دیے، میں نے اسے 200 واپس کیے" to "G1000@1+V200@1", "Kamran ko 800 ka saman diya, phir usne 300 diye" to "V800@1+G300@1",
            "I gave Kamran 800 and he paid 300" to "V800@1+G300@1", "Bilal ne 700 diye aur maine usko 100 lauta diye" to "G700@2+V100@2",
            "কামরানকে 800 টাকার মাল দিলাম, সে 300 টাকা দিল" to "V800@1+G300@1", "Kamran ko 800 diye aur Kamran ne 300 wapas kiye" to "V800@1+G300@1",
            "কামরান 3000 টাকা দিল, তারপর 300 টাকা ফেরত নিল" to "G3000@1+V300@1", "کامران نے 500 دیے، 500 واپس لیے" to "G500@1+V500@1"
        )) assertEquals(s, want, shape(read(s)))
    }

    @Test fun `a recipient is never lent to the second half's verb`() {
        // "Kamran ko" says whom the first money went to; the second half's "liye" is the shop taking (BC-899): only "X ne" is carried.
        for ((s, want) in mapOf("Kamran ko 1200 diye aur 1200 wapas liye" to "V1200@1+G1200@1", "कामरान को 900 दिए और 400 वापस लिए" to "V900@1+G400@1",
            "Kamran ko 500 diye aur 300 liye" to "V500@1+G300@1", "Kamran se 500 liye aur 300 diye" to "G500@1+V300@1"
        )) assertEquals(s, want, shape(read(s)))
    }

    @Test fun `when the sides cannot be proven nothing is drafted`() {
        // Never got + got, never the first figure's side lent to the second: an entry of the right sides, or his account.
        for (s in listOf("Kamran ne 300 diye maine 100 wapas kiye", "कामरान ने 300 दिए मैंने 100 वापस किए")) {
            val r = shape(read(s))
            assertTrue("[$s] $r", r == "G300@1+V100@1" || r == "P1")
        }
    }

    @Test fun `an unknown name in a half never takes the other half's man`() {
        val r = read("Kamran ko 500 diye aur Zubair ne 300 diye")
        if (r is Ask.Entries) assertTrue("$r", r.entries.none { it.amount == 300.0 && it.ids == listOf(1L) })
    }
}
