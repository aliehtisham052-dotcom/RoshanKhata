package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-1585, BC-1586 (22 Dec 2026): everyday Urdu words, and the "rahi" of a verb in either script, opened a customer's account (Rahi, Sona,
 * Jana saved in Latin letters). The words name nobody now; the people themselves are still found. Invented names.
 */
class HudhudUrduPlainWordTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Sabir Rahi", "Kamran", "Hina", "Sona Bibi", "Jana Khan", "Khushi").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), "ur-PK", emptyList(), null, emptyList())
    private fun ids(a: Ask): List<Long> = HudhudDialogue.peopleOf(if (a is Ask.Guessed) a.ask else a).orEmpty()

    @Test fun `plain words and the verb's rahi name nobody`() {
        for (s in listOf(
            "بجلی نہیں آ رہی", "گاڑی آ رہی ہے", "پانی آ رہا ہے", "دکان چل رہی ہے", "موٹر چل رہی ہے", "گھر جانا ہے", "رات کو سونے جا رہا ہوں",
            "bijli nahi aa rahi", "gari aa rahi hai", "dukaan chal rahi hai", "motor chal rahi thi", "awaaz aa rahi hai", "samajh nahi aa rahi"
        )) assertTrue("[$s] ${read(s)}", ids(read(s)).isEmpty())
    }

    @Test fun `the people themselves are still met`() {
        for (s in listOf("rahi", "rahi ka balance", "rahi ko 500 diye", "rahi ne kitna diya", "راہی کا بیلنس", "رہی کا بیلنس", "صابر راہی کا حساب"))
            assertEquals(s, listOf(1L), ids(read(s)))
        for (s in listOf("kamran", "کامران", "کامران کا بیلنس")) assertEquals(s, listOf(2L), ids(read(s)))
        for (s in listOf("hina", "حنا", "حنا کو 500 دیے")) assertEquals(s, listOf(3L), ids(read(s)))
        assertEquals(listOf(4L), ids(read("sona bibi ka hisaab")))
        assertEquals(listOf(6L), ids(read("خوشی کا بیلنس")))
    }

    @Test fun `the one grammar rule, word by word`() {
        fun aux(s: String): List<String> = s.split(' ').let { w -> w.indices.filter { Hudhud.auxRah(w, it) }.map { w[it] } }
        assertEquals(listOf("rahi"), aux("neend aa rahi hai"))
        assertEquals(listOf("rahi"), aux("bijli nahi aa rahi"))
        assertEquals(emptyList<String>(), aux("rahi hai kya"))
        assertEquals(emptyList<String>(), aux("sabir rahi ka hisaab"))
        assertEquals("both of him: the first the man, the second the verb", 1, aux("rahi ja rahi hai").size)
        assertFalse(Hudhud.auxRah(listOf("rahi"), 0))
    }
}
