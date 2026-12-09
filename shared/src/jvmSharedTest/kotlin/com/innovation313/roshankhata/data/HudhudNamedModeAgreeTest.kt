package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BC-887 (9 Dec 2026, the independent review of f86223f): with Dar in the book "Dar ka mode" opened the Dar choice but "Dar ki mode"
 * their details, and "ڈار کا موڈ", "dar ka mood" added the customer Mood Ali, whose name meets "موڈ"/"mood" only by the fold. Now a book
 * name, "ka"/"ki" and a mode word (at most "kya hai" after it) is the account of only the men the name names, in Roman, Urdu and Hindi;
 * "ke" stays the dark theme (BC-870: "ڈر کے" is how dark is heard), and an order or "theme" stays the look. Invented names.
 */
class HudhudNamedModeAgreeTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Dar", "Ahmad Dar", "Bilal Dar", "ڈار", "Mood Ali", "Ali Raza").mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    @Test fun `ka and ki read alike and bring no Mood Ali`() {
        val dars = Ask.Parties(listOf(1L, 2L, 3L, 4L))
        for (s in listOf("Dar ka mode", "Dar ki mode", "Dar ka mode kya hai", "dar ka mood", "dar ki mood", "ڈار کا موڈ", "ڈار کی موڈ", "डार का मोड", "डार की मोड")) {
            val a = read(s)
            assertEquals(s, dars.ids.toSet(), (a as? Ask.Parties)?.ids?.toSet())
        }
    }

    @Test fun `ke, an order and theme stay the look`() {
        val dark = Ask.Look(HudhudLook.Request.ThemeTo(HudhudLook.THEME_DARK))
        for (s in listOf("Dar ke mode", "Dar ka mode laga do", "Dar mode", "Dar ki theme")) assertEquals(s, dark, read(s))
    }
}
