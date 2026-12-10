package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-870 (amended) and BC-873 (9 Dec 2026, the independent review of d37d8eb). BC-870's first fix took "dar" for dark beside any of
 * the look's words, and the look's words held "screen", "display", "background", "colour", "rang": "Dar ki screen dikhao", "Dar ka
 * color", "ڈار کی سکرین دکھاؤ" switched the app to the dark theme instead of opening the customer Dar. And the recogniser's other
 * garbles were not known at all: "dark mood laga do" was a hop, "darak mood" the customer Darakhshan Bibi, "drak mode"/"daak mode" the
 * expiring figure, "lite mode"/"lait mode"/"لاٹ موڈ"/"لائیٹ موڈ" the unpaid figure, Bengali "ডার মোড" the Dar picker. Now a garbled dark
 * or light is that theme only beside "mode" ("mood", "موڈ", "मोड", "মোড") or "theme"; beside "screen" or "colour" it is a name.
 * Invented names only; through Hudhud.understand with the shipped sense.
 */
class HudhudThemeGarbleTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Dar", "Malik", "Malik Zaheer", "Company Wala", "Kuchi Khan", "Darakhshan Bibi", "Ahmad Dar", "Kamran Traders",
        "Ali Raza", "Sajid Mehmood", "Javed Gondal", "Nasir Ali", "Imran Khokhar", "Shahid Butt", "Arif Hussain", "Zahid Rana", "Fahad Malik",
        "Tanveer Ahmad", "Waqas Ali", "Naveed Akhtar", "ڈار", "Lite Khan").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, names: List<Hudhud.Name> = book): Ask =
        Hudhud.understand(s, names, emptyList(), null, emptyList(), null, emptyList())

    private val dark = Ask.Look(HudhudLook.Request.ThemeTo(HudhudLook.THEME_DARK))
    private val light = Ask.Look(HudhudLook.Request.ThemeTo(HudhudLook.THEME_LIGHT))

    private fun ids(a: Ask): List<Long>? = (a as? Ask.Parties)?.ids ?: (a as? Ask.Person)?.ids

    @Test fun `Dar's screen, colour, background or display is the customer Dar, never the dark theme`() {
        val said = listOf("Dar ki screen dikhao", "ڈار کی سکرین دکھاؤ", "Dar sahab ki screen dikhao", "Dar ka color", "Dar ka colour",
            "Dar ka background dikhao", "Dar ki display", "Dar ka rang", "डार की स्क्रीन दिखाओ", "سکرین ڈر کے کر دو")
        for (s in said) {
            val a = read(s)
            assertTrue("[$s] $a", a !is Ask.Look)
        }
        for (s in said.take(8)) {
            val a = read(s)
            assertTrue("[$s] opens Dar: $a", ids(a)?.contains(1L) == true)
        }
        for (s in said) assertTrue("[$s] empty book", read(s, emptyList()) !is Ask.Look)
    }

    @Test fun `a garbled dark beside mode, mood or theme is the dark theme, in every script and every book`() {
        val said = listOf("darak mood", "dark mood", "dark mood laga do", "drak mode", "daak mode", "dar mode laga do", "dar theme",
            "ڈار موڈ", "ڈر کے موڈ لگا دو", "डार मोड", "ডার মোড", "ডার্ক মোড", "dark screen kar do", "screen dark kar do")
        for (s in said) {
            assertEquals(s, dark, read(s))
            assertEquals("$s (empty book)", dark, read(s, emptyList()))
        }
    }

    @Test fun `a garbled light beside mode is the light theme, never the unpaid figure or Lite Khan`() {
        for (s in listOf("lite mode", "lait mode", "لاٹ موڈ", "لائیٹ موڈ", "lite mode laga do", "light mood")) {
            assertEquals(s, light, read(s))
            assertEquals("$s (empty book)", light, read(s, emptyList()))
        }
        assertEquals(light, read("dark mood band karo"))
    }

    @Test fun `the names keep their accounts`() {
        assertEquals(listOf(6L), ids(read("Darakhshan Bibi ka khata")))
        assertEquals(listOf(7L), ids(read("Ahmad Dar ne kitne dene hain")))
        assertTrue(ids(read("Lite Khan ka khata"))?.contains(22L) == true)
        assertTrue(read("لاٹ نمبر") !is Ask.Look)
    }
}
