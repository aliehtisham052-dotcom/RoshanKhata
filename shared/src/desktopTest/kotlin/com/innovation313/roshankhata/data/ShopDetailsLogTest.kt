package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** BC-3366 (R5a-08): a changed way to be paid leaves its name in Who did what, never the number. */
class ShopDetailsLogTest {
    private val before = mapOf("name" to "Noor Traders", "iban" to null, "wallet" to "0300 1234567", "terms" to " ")

    @Test fun `only what changed is named, in order, with no value`() {
        val said = ShopDetailsLog.changed(before, mapOf("name" to "Noor Traders ", "iban" to "PK00TEST0000001234567890", "wallet" to "0300 7654321", "terms" to null))
        assertEquals("iban, wallet", said)
        assertFalse(said.any { it.isDigit() })
    }

    @Test fun `nothing changed says nothing`() = assertEquals("", ShopDetailsLog.changed(before, before))

    @Test fun `a number taken out is a change`() = assertEquals("wallet", ShopDetailsLog.changed(before, before + ("wallet" to "")))
}
