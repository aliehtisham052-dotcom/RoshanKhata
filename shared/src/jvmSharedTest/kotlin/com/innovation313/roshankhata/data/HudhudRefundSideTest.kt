package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-893 (9 Dec 2026, an independent probe of Hindi shop sentences): "back" (wapis, واپس, वापस, ফেরত) was a word of the shop GETTING,
 * so "कामरान को हमने 700 लौटा दिए" (we returned Kamran 700), "کامران کو 700 واپس کیے", "I returned 700 to Kamran" and "কামরানকে 700
 * টাকা ফেরত দিলাম" drafted "I got" while the shop GAVE; "wapas" (not listed) left the side to the learnt sense, so "ko … wapas kiye" and
 * "ko … wapis kiye" read two ways. Now the one handed the money decides in every script; Bengali's third person ("দিয়েছে", he has
 * given) is the man giving; and a sentence read as the shop's returns that names a man ("Ali ko hamne wapis kar diye") is his account, the
 * man no longer lost. Invented names and amounts.
 */
class HudhudRefundSideTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Kamran", "Bilal", "Ali Raza", "Ali Khan").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun side(s: String): Boolean {
        val a = read(s)
        assertTrue("[$s] $a", a is Ask.Entry && a.amount == 700.0 && 1L in a.ids)
        return (a as Ask.Entry).isGiven
    }

    @Test fun `money returned to him is given`() {
        for (s in listOf("कामरान को हमने 700 लौटा दिए", "कामरान को 700 वापस किए", "कामरान को 700 वापस दिए", "Kamran ko 700 wapas kiye",
            "Kamran ko 700 wapis kiye", "maine Kamran ko 700 wapas kiye", "Kamran ko 700 wapas kar diye", "کامران کو 700 واپس کیے",
            "کامران کو 700 واپس کر دیے", "I returned 700 to Kamran", "I refunded Kamran 700", "কামরানকে 700 টাকা ফেরত দিলাম",
            "Kamran ko 700 lota diye", "कामरान को 700 लौटा दिए", "Kamran ko 700 wapas mile", "Kamran ne 700 wapas liye")) {
            assertEquals(s, true, side(s))
        }
    }

    @Test fun `money he returned is got`() {
        for (s in listOf("कामरान ने 700 वापस किए", "कामरान ने 700 वापस दिए", "Kamran ne 700 wapas kiye", "Kamran ne 700 wapas kar diye",
            "کامران نے 700 واپس کیے", "Kamran returned 700", "কামরান 700 টাকা ফেরত দিল", "Kamran ne mujhe 700 wapas kiye",
            "mujhe Kamran se 700 wapas mile", "Kamran se 700 wapas liye", "कामरान ने 700 लौटाए")) {
            assertEquals(s, false, side(s))
        }
    }

    @Test fun `bengali third person giving is the man giving`() {
        assertEquals(false, VoiceEntry.parse("কামরান 700 টাকা দিয়েছে", listOf("Kamran")).isGiven)
        assertEquals(true, VoiceEntry.parse("আমি কামরানকে 700 টাকা দিয়েছি", listOf("Kamran")).isGiven)
        assertEquals(true, VoiceEntry.parse("Ali Raza কে 500 দিলাম", listOf("Ali Raza")).isGiven)
    }

    @Test fun `a return with a man named and no amount keeps the man`() {
        for (s in listOf("अली को हमने वापस कर दिए", "Ali ko hamne wapis kar diye", "अली को लौटा दिए", "अली को वापस कर दिए")) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.Parties && a.ids.toSet() == setOf(3L, 4L))
        }
        assertTrue(read("aaj kitna maal wapas aaya") !is Ask.Parties)
    }
}
