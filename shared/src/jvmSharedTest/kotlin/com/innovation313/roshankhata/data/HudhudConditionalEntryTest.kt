package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-892 (9 Dec 2026, an independent probe of Hindi shop sentences; the label schema's CONDITIONAL): only money plainly DONE may draft an
 * entry. "अगर बिलाल 400 दे तो लिख देना।", "agar Bilal ne 400 diye to likh do", "if Bilal pays 400 then write it" drafted entries, and
 * "Bilal must pay 400" one of money GIVEN. Now an "if" in any script ([VoiceQuestion.saysCondition]: agar, اگر, अगर, यदि, যদি, if,
 * jika, kalau, إذا) and "must/should pay", "dena chahiye", "देना पड़ेगा" ([VoiceQuestion.moneyNotMoved]) draft nothing, whichever reader
 * read the entry; "agar ho sake" (if possible) is politeness, not a condition. Invented names and amounts.
 */
class HudhudConditionalEntryTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Tariq Butt").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun drafts(a: Ask): Boolean = when (a) {
        is Ask.Entry, is Ask.Entries -> true
        is Ask.Guessed -> drafts(a.ask)
        is Ask.DidYouMean -> a.options.any { drafts(it) }
        else -> false
    }

    @Test fun `a payment said as a condition drafts nothing in any script`() {
        for (s in listOf("agar Bilal 400 de to likh dena", "agar Bilal ne 400 diye to likh do", "agr Bilal 400 de de to khate mein likh do",
            "اگر بلال 400 دے تو لکھ دینا", "अगर बिलाल 400 दे तो लिख देना।", "यदि बिलाल 400 दे तो लिख दो", "if Bilal pays 400 then write it",
            "যদি বিলাল 400 টাকা দেয় তাহলে লিখে দিও", "jika Bilal bayar 400 tulis", "jaise hi Bilal 400 de, likh dena")) {
            val a = read(s)
            assertFalse("[$s] $a", drafts(a))
        }
    }

    @Test fun `a sum that must or should be paid drafts nothing`() {
        for (s in listOf("Bilal must pay 400", "Bilal should pay 400", "Bilal has to pay 400", "Bilal ko 400 dene chahiye",
            "Bilal ko 400 dena padega", "बिलाल को 400 देना पड़ेगा।", "बिलाल को 400 देने चाहिए", "بلال کو 400 دینا پڑے گا", "বিলালকে 400 দিতে হবে।")) {
            val a = read(s)
            assertFalse("[$s] $a", drafts(a))
        }
    }

    @Test fun `a plain payment and a polite if still draft`() {
        assertTrue(drafts(read("Bilal ne 400 diye")))
        assertTrue(drafts(read("बिलाल को 400 दिए")))
        assertFalse(VoiceQuestion.saysCondition("agar ho sake to Bilal ka hisaab dikha do"))
        assertTrue(VoiceQuestion.saysCondition("अगर बिलाल 400 दे"))
    }
}
