package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** H1-04, H1-08 (22 Dec 2026): a shop that is left sends its customers' pages too, all of one shop. */
class CustomerLinkLeftShopTest {
    private val sync = AppSource.text("data/CustomerLinkSync.kt")

    @Test fun `a switch asks for the left shop's send, by its id`() {
        val go = AppSource.body(AppSource.text("data/Businesses.kt"), "fun switchTo(")
        assertTrue(go.contains("CustomerLinkSync.soon(context, left)"))
        assertTrue("one work a shop", AppSource.body(sync, "fun soon(").contains("WORK + \"_\" + businessId"))
    }

    @Test fun `one send reads one shop`() {
        val send = AppSource.body(sync, "private suspend fun send(")
        assertEquals("only to see that it is still the open one", 1, Regex("Businesses\\.active\\(").findAll(send).count())
        assertTrue(send.contains("KhataDatabase.openOther(context, shop)") && send.contains("other?.close()"))
        assertTrue(send.contains("shop.file"))
    }
}
