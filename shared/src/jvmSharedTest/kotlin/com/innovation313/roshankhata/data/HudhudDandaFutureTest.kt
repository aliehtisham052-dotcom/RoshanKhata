package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-891 (9 Dec 2026, an independent probe of Hindi shop sentences): Hindi's and Bengali's full stop "।" (and "॥") was not a mark to
 * [VoiceQuestion.normalise], so it stayed on the last word: "कामरान 21 तारीख तक 3,400 देगा।" (he will give) lost its future "-गा"
 * and drafted an entry of money GIVEN; a denial ending "नहीं।" lost its "not" the same way. Now "।", "॥" and Arabic's ";" are marks
 * like "." and "؟", and every reader that looks at the last word sees it whole. Invented names and amounts.
 */
class HudhudDandaFutureTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Tariq Butt").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.any { drafts(it) }
        else -> false
    }

    @Test fun `the full stops are marks`() {
        assertEquals("कल देगा", VoiceQuestion.normalise("कल देगा।"))
        assertEquals("कल देगा", VoiceQuestion.normalise("कल देगा॥"))
        assertEquals("কাল দেবে", VoiceQuestion.normalise("কাল দেবে।"))
        assertTrue(VoiceQuestion.saysFuture("कामरान कल 7000 देगा।"))
        assertTrue(VoiceQuestion.moneyNotMoved("बिलाल ने 400 नहीं दिए।"))
    }

    @Test fun `a promise or a denial ending in a full stop drafts nothing`() {
        for (s in listOf("कामरान 21 तारीख तक 3,400 देगा।", "कामरान कल 6000 देगा।", "कामरान कल 6000 देगी॥", "बिलाल 400 देंगे।",
            "बिलाल ने 400 नहीं दिए।", "বিলাল কাল 400 টাকা দেবে।", "کامران کل 6000 دے گا۔")) {
            val a = read(s)
            assertFalse("[$s] $a", drafts(a))
        }
    }

    @Test fun `money that moved with a full stop is still the entry it was`() {
        val got = read("बिलाल ने 400 दिए।") as Ask.Entry
        assertEquals(400.0, got.amount, 0.0); assertFalse(got.isGiven); assertEquals(listOf(2L), got.ids)
        val gave = read("बिलाल को 400 दिए।") as Ask.Entry
        assertTrue(gave.isGiven); assertEquals(listOf(2L), gave.ids)
    }
}
