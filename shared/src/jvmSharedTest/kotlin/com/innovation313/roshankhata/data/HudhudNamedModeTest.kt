package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-882 (9 Dec 2026, the independent review of 9a2f665): with a customer called Dar in the book, "Dar ka mode", "ڈار کا موڈ",
 * "डार का मोड" switched the app to the dark theme, though "mode" may be his payment mode. Now a garbled dark that is a book name,
 * tied to "mode" by "ka/ki", is his, unless the theme is ordered ("laga do", "kar do", "on") or "theme" itself is said; "Dar mode",
 * "ڈر کے موڈ لگا دو" and every BC-870/BC-873 sentence stay the theme. Invented names.
 */
class HudhudNamedModeTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Dar", "Ahmad Dar", "Bilal Dar", "ڈار", "Ali Raza", "Kamran Traders").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private val dark = Ask.Look(HudhudLook.Request.ThemeTo(HudhudLook.THEME_DARK))

    @Test fun `a book name's mode is never the theme`() {
        for (s in listOf("Dar ka mode", "Dar ki mode", "Dar ka mode kya hai", "ڈار کا موڈ", "डार का मोड", "Dar ka payment mode")) {
            val a = read(s)
            assertTrue("[$s] $a", a !is Ask.Look)
        }
    }

    @Test fun `the theme ordered or named is still the theme`() {
        for (s in listOf("Dar mode", "Dar ka mode laga do", "ڈر کا موڈ کر دو", "dar ke mode laga do", "ڈر کے موڈ لگا دو", "Dar ki theme"))
            assertEquals(s, dark, read(s))
        assertEquals(dark, read("Dar ka mode", emptyList()))
    }
}
