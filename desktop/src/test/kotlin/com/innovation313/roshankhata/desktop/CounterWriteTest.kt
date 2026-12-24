package com.innovation313.roshankhata.desktop

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R6a-01 to 06 (BC-3300, BC-3301): only the write decides whether a sale happened, and a page that is left cuts nothing in half. */
class CounterWriteTest {
    @Test fun `a sale in the book whose receipt cannot be read is still a sale, and the till lets it go`() = runBlocking {
        var cleared = 0
        val r = writtenThenRead<String>({ 7L }, { cleared++ }) { error("held by another program") }
        assertTrue(r.isSuccess)
        assertNull(r.getOrThrow())
        assertEquals(1, cleared)
        assertEquals("S-7", writtenThenRead({ 7L }, { cleared++ }) { "S-$it" }.getOrThrow())
    }

    @Test fun `a sale that was not written stays on the till and nothing is read`() = runBlocking {
        var cleared = 0; var read = 0
        val r = writtenThenRead({ error("disk full") }, { cleared++ }) { read++ }
        assertTrue(r.isFailure)
        assertEquals(0, cleared + read)
    }

    @Test fun `the counter's writes and what follows them are not the page's`() {
        val s = DeskSource.of("CounterSalePane.kt")
        val post = DeskSource.part("CounterSalePane.kt", "val ticket = draft.snapshot(notes = notes)", "fun reprint()")
        assertTrue("AppScope.launch(Dispatchers.IO)" in post && "scope.launch {\n            try {\n                val result" !in post)
        for (w in listOf("onReceipt(", "onDrawer()", "onChanged()", "sayFailed(why)")) assertTrue(w, w in post)
        assertTrue("onHeldOnly", s.split("parkTicket(dao, draft,").size == 3)
        assertFalse("a hold outside the one way", "Counter.hold(" in s || "Counter.hold(" in DeskSource.of("Main.kt"))
        val leave = DeskSource.part("Main.kt", "private fun LeaveQuestion(", "private fun TicketFoundQuestion(")
        assertTrue("NonCancellable" in leave && "if (!holding.busy) onStay()" in leave)
    }

    @Test fun `the number pad's Enter, a typed 12-digit code and a stock that cannot be read`() {
        val s = DeskSource.of("CounterSalePane.kt")
        assertTrue("e.key == Key.Enter || e.key == Key.NumPadEnter) { enterQuery(); true }" in s)
        assertTrue("val exact = ScanBurst.product(products, q)" in s)
        assertTrue("\n            onHand = Counter.onHand(dao)\n" in s)
        assertTrue("else fail(words.text(W.pos_ticket_not_posted))" in s)
    }

    @Test fun `a printed receipt is a line on the page, never a window over the next scan`() {
        val m = DeskSource.of("Main.kt")
        assertTrue("if (ok && job.direct) counterPrinted++ else told =" in m)
        assertEquals("every print goes by the one way", 1, m.split("W.print_done").size - 1)
        assertTrue("if (slow && !job.direct) TellDialog(" in m)
        assertTrue("SaidLine(word(W.print_done))" in DeskSource.of("CounterSalePane.kt"))
        // The drawer opens for a cash sale whose receipt is left, kept as a picture, or whose printer is in trouble.
        assertEquals(5, m.split("drawerOnly(job").size)
    }

    @Test fun `one sale opens the drawer once, and only for cash`() {
        val paid = ThermalReceipt.Job(emptyList(), cash = true, direct = true)
        assertEquals("Esc, a click and Print anyway", listOf(true, false, false), List(3) { paid.takeDrawer() })
        assertFalse(ThermalReceipt.Job(emptyList(), cash = false).takeDrawer())
        val m = DeskSource.of("Main.kt")
        assertFalse("a way to the drawer that does not ask the job", "job.cash" in m)
        assertEquals("printed, printed anyway, not printed", 3, m.split("job.takeDrawer()").size - 1)
    }
}
