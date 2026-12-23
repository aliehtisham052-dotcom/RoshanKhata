package com.innovation313.roshankhata.desktop

import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The counter on a laptop (25 Oct 2026, the audit): a six-digit total lost
 * its last digits at 26 sp in the 300 dp column. The figure shrinks instead.
 */
class CounterFitTest {

    @Test
    fun `a long total gets a smaller size instead of being cut`() {
        assertEquals(26.sp, totalSize("Rs 12,850"))
        assertEquals(22.sp, totalSize("Rs 1,234,567"))
        assertEquals(18.sp, totalSize("Rs 12,345,678.50"))
    }

    @Test
    fun `where large text leaves no room the total steps down from its own size`() {
        for (f in listOf("Rs 12,850", "Rs 1,234,567", "Rs 12,345,678.50")) assertEquals(f, totalSize(f), totalSizes(f).first().sp)
        assertEquals(listOf(26, 22, 18, 16, 14, 12), totalSizes("Rs 12,850"))
        assertEquals(listOf(18, 16, 14, 12), totalSizes("Rs 12,345,678.50"))
    }

    /** BC-2584: the look of the owner's laptop and of a full screen stays; only where a figure could not be read does it change. */
    @Test
    fun `a ticket line stands on one line at the normal size, on two at the Largest text or in a small window`() {
        for (scale in listOf(1f, 1.15f)) assertFalse("the laptop at $scale", ticketStacks(537f, scale))
        for (scale in listOf(1f, 1.15f, 1.3f)) assertFalse("1366 dp at $scale", ticketStacks(730f, scale))
        for (scale in listOf(1.3f, 2f)) assertTrue("the laptop at $scale", ticketStacks(537f, scale))
        assertTrue("1366 dp at 200%", ticketStacks(730f, 2f))
        assertTrue("the smallest window", ticketStacks(344f, 1f))
    }
}
