package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shop's bank and wallet numbers are the owner's to write (22 Dec 2026, H4-05): from a statement's ready dialog a cashier
 * could put his own wallet number where the customers pay the shop.
 */
class StatementDetailsOwnerOnlyTest {
    private val source = PhoneSource.kotlin("ui/StatementDetails.kt")

    @Test fun `the form opens only behind the settings permission`() {
        val show = PhoneSource.body(source, "show")
        assertTrue(show.contains("Access.Permission.SETTINGS"))
        assertTrue(show.contains("AccessUi.allowed(") && show.contains("{ ask(activity, dao, gaps, onSaved) }"))
        assertTrue("no other way in", source.contains("private fun ask("))
    }

    @Test fun `who changed which box is written, never the number`() {
        val write = source.substringAfter("fun write() {").substringBefore("\n        }\n")
        assertTrue(write.contains("dao.log(AuditAction.SHOP_DETAILS, Access.userName, detail = changed)"))
        assertTrue("the boxes' names", write.contains("joinToString(\", \") { it.first }"))
        assertFalse(write.contains("{ it.second }"))
    }
}
