package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-881 (9 Dec 2026, the independent review of 9a2f665): a book name with "ki screen" read differently by script — "Dar ki screen"
 * opened his details, "ڈار کی سکرین" gave the day he pays, "डार की स्क्रीन" his limit (the learnt sense's guesses). Now a name,
 * "ka/ki" and a page word (screen, page, سکرین, صفحہ, स्क्रीन, পেজ) with at most "dikhao/kholo" is his page in every script.
 * Invented names.
 */
class HudhudNamedPageTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Ahmad Dar", "Bilal Dar", "Dar", "Darakhshan Bibi", "Malik Zaheer", "Ali Raza", "Kamran Traders", "ڈار")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `a name's screen is his page in every script`() {
        for (s in listOf("Dar ki screen", "Dar ki screen dikhao", "ڈار کی سکرین", "ڈار کی سکرین دکھاؤ", "डार की स्क्रीन",
                "डार की स्क्रीन दिखाओ", "Dar ka page kholo", "Dar sahab ki screen dikhao")) {
            val a = read(s)
            assertTrue("[$s] $a", a is Ask.Person && a.facet == Hudhud.Facet.DETAILS && 3L in a.ids && 4L !in a.ids)
        }
        assertEquals(Ask.Person(listOf(5L), Hudhud.Facet.DETAILS), read("Malik Zaheer ki screen"))
    }

    @Test fun `the theme said with screen is still the theme`() {
        assertTrue(read("screen dark kar do") is Ask.Look)
    }
}
