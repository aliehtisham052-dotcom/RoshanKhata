package com.innovation313.roshankhata.desktop

import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-079 and D-07: closing or switching shop asks about a ticket or typing, and a copy that hangs does not hold the window. */
class CloseAsksDeskTest {

    @Test
    fun `a ticket, typing on screen and a form kept behind the lock are each asked about`() {
        assertTrue(nothingUnfinished(ticketEmpty = true, typed = false, kept = false))
        assertFalse(nothingUnfinished(ticketEmpty = false, typed = false, kept = false))
        assertFalse(nothingUnfinished(ticketEmpty = true, typed = true, kept = false))
        assertFalse(nothingUnfinished(ticketEmpty = true, typed = false, kept = true))
    }

    @Test
    fun `an open dialog counts only while something is typed in it`() {
        val form = CloseGuard()
        OpenDialogs.watch(form)
        try {
            assertFalse(OpenDialogs.anyTyped())
            form.typed = { true }
            assertTrue(OpenDialogs.anyTyped())
        } finally { OpenDialogs.unwatch(form) }
        assertFalse(OpenDialogs.anyTyped())
    }

    @Test
    fun `closing and switching both go through the question`() {
        val main = DeskSource.of("Main.kt")
        assertTrue("leaveAsked { closing = true }" in main)
        assertTrue("leaveAsked { Reminders.forgetClick(); switchingTo = id }" in main)
        assertEquals(1, Regex("closing = true").findAll(main).count())
    }

    @Test(timeout = 10_000)
    fun `a folder that never answers is waited for only so long`() {
        val never = CountDownLatch(1)
        try {
            assertFalse(runBlocking { waitAtMost(200) { never.await() } })
            assertTrue(runBlocking { waitAtMost(5_000) { } })
            // A copy that fails is a copy that is over.
            assertTrue(runBlocking { waitAtMost(5_000) { error("no stick") } })
        } finally { never.countDown() }
    }
}
