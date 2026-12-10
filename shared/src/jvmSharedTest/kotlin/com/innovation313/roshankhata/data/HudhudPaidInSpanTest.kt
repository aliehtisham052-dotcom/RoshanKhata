package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.Hudhud.Ask
import com.innovation313.roshankhata.data.VoiceQuestion.Window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BC-886 (9 Dec 2026, the independent review of f86223f): BC-884 made "Malik ne is mahine kitne diye" Malik's whole account, the span
 * dropped, while "Ali ne is mahine kitne diye" was what Ali paid this month; "Malik ko aaj kitne diye", "مالک کو اس ہفتے کتنا دیا",
 * "मालिक को इस हफ्ते कितना दिया" were the shop's whole collected figure (the wrong way, too), and "Malik ne is saal kitne diye" a choice of
 * the shop's spans. Now a book name before "ne" or "ko" on a collected reading keeps the span: what he paid in it (got), or what was paid
 * him (not got), in Roman, Urdu and Hindi. Invented names.
 */
class HudhudPaidInSpanTest {

    init { HudhudSense.use(HudhudModelTest.shippedModel()) }

    private val book = listOf("Malik", "Malik Zaheer", "Company Wala", "Ali", "Ali Raza", "مالک ظہیر", "Kamran Traders")
        .mapIndexed { i, n -> Hudhud.Name(i + 1L, n) }

    private fun read(s: String): Ask = Hudhud.understand(s, book, emptyList(), null, emptyList(), null, emptyList())

    private fun assertMoved(s: String, window: Window, got: Boolean, id: Long? = 1L) {
        val a = read(s)
        assertTrue("[$s] $a", a is Ask.Moved && a.window == window && a.got == got && (id == null || id in a.ids))
    }

    @Test fun `what a named man paid in a span keeps the span`() {
        assertMoved("Malik ne is mahine kitne diye", Window.THIS_MONTH, true)
        assertMoved("Malik ne aaj kitne diye", Window.TODAY, true)
        assertMoved("Malik ne kal kitne diye", Window.YESTERDAY, true)
        assertMoved("Malik ne is hafte kitne diye", Window.THIS_WEEK, true)
        assertMoved("Malik ne is saal kitne diye", Window.THIS_YEAR, true)
        assertMoved("Malik sahab ne is mahine kitne diye", Window.THIS_MONTH, true)
        assertMoved("मालिक ने इस हफ्ते कितना दिया", Window.THIS_WEEK, true)
        assertMoved("مالک نے اس ہفتے کتنا دیا", Window.THIS_WEEK, true, null)
        assertMoved("مالک نے آج کتنے دیے", Window.TODAY, true, null)
        // The same as any other name already was.
        assertMoved("Ali ne is mahine kitne diye", Window.THIS_MONTH, true, 4L)
    }

    @Test fun `what was paid to a named man in a span is his, not the shop's collected figure`() {
        assertMoved("Malik ko is mahine kitne diye", Window.THIS_MONTH, false)
        assertMoved("Malik ko aaj kitne diye", Window.TODAY, false)
        assertMoved("मालिक को इस हफ्ते कितना दिया", Window.THIS_WEEK, false)
        assertMoved("مالک کو اس ہفتے کتنا دیا", Window.THIS_WEEK, false, null)
        assertMoved("Malik se is mahine kitne liye", Window.THIS_MONTH, true)
    }

    @Test fun `no span is his account and nobody named stays the shop's`() {
        assertTrue(read("Malik ne kitne diye") is Ask.Parties)
        assertEquals(Ask.Collected(Window.THIS_MONTH), read("sab ne is mahine kitne diye"))
        assertTrue(read("is mahine kitne paise aaye") is Ask.Collected)
    }
}
