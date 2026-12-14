package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-938 and BC-939 (14 Dec 2026, found by HudhudSafetyPairsTest). Invented names and amounts.
 *  - BC-938: English "sent" and "transferred" were no verb of money to the entry reader, so "Kamran sent me 500" took its side from the
 *    learnt sense and drafted the shop GIVING (a flipped side). Now "X sent / transferred me N" and "X sent N to me / to us" are the
 *    shop getting; "I sent / transferred X N", "sent X N" stay the shop giving.
 *  - BC-939: "Tahir ne 500 manga" (he asked for 500) drafted "the shop got 500"; a request word with no verb of money moving is no entry,
 *    while "500 mang ke liye" (asked and took) still drafts.
 */
class HudhudSentToMeTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Tahir").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun side(a: Ask): Boolean? = when (a) {
        is Ask.Entry -> if (a.priced) a.isGiven else null
        is Ask.Guessed -> side(a.ask)
        else -> null
    }

    @Test fun `money sent or transferred to the shop is the shop getting`() {
        for (s in listOf("Kamran sent me 500", "Kamran has sent me 500", "Kamran sent us 500", "Kamran transferred me 500",
                "Kamran transferred 500 to me", "Kamran sent 500 to me", "Kamran sent 500 to us", "Kamran has transferred 500 to us")) {
            assertEquals("[$s] ${read(s)}", false, side(read(s)))
        }
    }

    @Test fun `money the shop sent or transferred is the shop giving`() {
        for (s in listOf("I sent Kamran 500", "sent Kamran 500", "I transferred 500 to Kamran", "We sent 500 to Kamran", "I paid Kamran 500")) {
            assertEquals("[$s] ${read(s)}", true, side(read(s)))
        }
    }

    @Test fun `money only asked for is no entry`() {
        for (s in listOf("Tahir ne 500 manga", "Tahir ne 500 maange", "Tahir ne 500 mange", "Tahir 500 mang raha hai",
                "Tahir asked for 500", "Tahir has asked for 500")) {
            val a = read(s)
            assertTrue("[$s] drafted $a", side(a) == null)
        }
    }

    @Test fun `asked and taken still drafts the shop giving`() {
        assertEquals(true, side(read("Tahir 500 mang ke le gaya")))
    }
}
