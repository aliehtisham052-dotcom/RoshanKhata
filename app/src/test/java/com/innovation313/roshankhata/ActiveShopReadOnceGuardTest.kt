package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A payment heard is matched and kept for ONE shop (22 Dec 2026, H1-08): the open shop was asked for again at each step, so one
 * changed in between put a customer of the first on a ticket of the second.
 */
class ActiveShopReadOnceGuardTest {
    private val voice = PhoneSource.kotlin("PaymentVoice.kt")

    @Test fun `the shop and its book are read once and handed down`() {
        val handle = PhoneSource.body(voice, "handle")
        assertEquals(1, Regex("Businesses\\.active\\(").findAll(handle).count())
        assertEquals(1, Regex("KhataDatabase\\.get\\(").findAll(handle).count())
        assertTrue(handle.contains("issue(app, shop, dao,"))
        assertEquals("no book of its own", 0, Regex("KhataDatabase\\.get\\(").findAll(PhoneSource.body(voice, "issue")).count())
    }

    @Test fun `a shop changed meanwhile stops the ticket before it is kept`() {
        val issue = PhoneSource.body(voice, "issue")
        assertTrue(issue.contains("business = shop"))
        assertTrue(issue.indexOf("if (Businesses.active(ctx).id != shop) return null") in 0 until issue.indexOf(".issue(key, ticket)"))
    }
}
