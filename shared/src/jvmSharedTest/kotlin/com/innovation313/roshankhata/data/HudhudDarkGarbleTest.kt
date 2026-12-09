package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-870 (9 Dec 2026): the recogniser writes "dark" as "ڈر کے", "ڈرک", "ڈار", "dar ke", "डर के"; with a customer called Dar in the
 * book, "ڈر کے موڈ لگا دو" opened his account (or a picker of every Dar) instead of the dark theme. The look reader now knows these
 * garbles as "dark" — only in a sentence whose every other word is the look's own, so Dar the customer keeps his account.
 * Invented names only; through Hudhud.understand with the shipped sense.
 */
class HudhudDarkGarbleTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val darBook = listOf("Ahmad Dar", "Bilal Dar", "Ali Raza", "احمد ڈار", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String, book: List<Hudhud.Name> = darBook): Ask =
        Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private val dark = Ask.Look(HudhudLook.Request.ThemeTo(HudhudLook.THEME_DARK))
    private val light = Ask.Look(HudhudLook.Request.ThemeTo(HudhudLook.THEME_LIGHT))

    @Test fun `a garbled dark beside mode, screen or theme is the dark theme, in every script and with or without a Dar`() {
        val said = listOf(
            "ڈر کے موڈ", "ڈر کے موڈ لگا دو", "ڈر کے موڈ کر دو", "ڈر کا موڈ کر دو", "سکرین ڈر کے کر دو", "ڈر کے تھیم لگاؤ",
            "ڈرک موڈ", "ڈار موڈ لگا دو", "ڈاک موڈ لگا دو", "ڈرکے موڈ",
            "dar ke mode laga do", "dar ke mode on karo", "daark mode", "dar mode kar do",
            "डर के मोड लगा दो", "डार मोड", "डर्क मोड"
        )
        for (s in said) {
            assertEquals(s, dark, read(s))
            assertEquals("$s (empty book)", dark, read(s, emptyList()))
        }
    }

    @Test fun `a garbled dark mode turned off is the light theme`() {
        for (s in listOf("ڈر کے موڈ بند کر دو", "dar ke mode band karo", "डर के मोड बंद करो")) assertEquals(s, light, read(s))
    }

    @Test fun `Dar the customer keeps his account when the sentence asks the book`() {
        for (s in listOf("Dar ka khata", "ڈار کا کھاتہ", "ڈار نے کتنے دینے ہیں", "ڈار صاحب کا نمبر")) {
            val a = read(s)
            val ids = (a as? Ask.Parties)?.ids ?: (a as? Ask.Person)?.ids
            assertTrue("[$s] $a", ids != null && 1L in ids && 2L in ids)
        }
        val one = read("Ahmad Dar ne kitne dene hain")
        assertTrue("$one", one is Ask.Parties && one.ids == listOf(1L))
        for (s in listOf("Dar ka khata", "ڈر کے مارے", "dar ka rate", "ڈار صاحب کا نمبر")) assertTrue(s, read(s) !is Ask.Look)
    }
}
