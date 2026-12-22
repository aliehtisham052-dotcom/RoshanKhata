package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** H1-04 and H4-03: what a shop switch does with the shop being left, and with a phone's book meant for another shop. */
class KhataLinkDeskSwitchTest {
    private val main = DeskSource.of("Main.kt")

    @Test
    fun `the customers' pages are sent once more on a switch and on closing, for five seconds at most`() {
        val leave = main.substringAfter("suspend fun leaveBook() {").substringBefore("\n    }\n")
        val sent = leave.substringAfter("waitAtMost(5_000) {", "")
        assertTrue("if (KhataLinkDesk.used(place))" in sent && "KhataLinkDesk.flush(" in sent)
        assertEquals("the switch and the close", 2, Regex("\\{ leaveBook\\(\\) \\}").findAll(main).count())
    }

    @Test
    fun `a phone's book goes only into the empty shop made for it`() {
        assertTrue("LiveDesk.keepPending(offer, p.data, forBusiness = b.id)" in main)
        val take = main.substringAfter("LiveDesk.takePending(active)?.let").substringBefore("LiveDesk.join(")
        assertTrue(take.indexOf("if (!empty) { pendingNotTaken = true; return@let }") in 0 until take.indexOf("restore("))
    }
}
