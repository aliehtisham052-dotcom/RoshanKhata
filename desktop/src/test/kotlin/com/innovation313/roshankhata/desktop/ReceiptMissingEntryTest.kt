package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-243: a receipt whose entry is gone says so, where the bar ran for ever. */
class ReceiptMissingEntryTest {

    @Test
    fun `gone and unreadable each have an end`() {
        val t = DeskSource.text("EntryReceipt.kt")
        assertTrue(t.contains("unread = found.isFailure"))
        assertTrue(t.contains("looked = true"))
        assertTrue(t.contains("if (e == null && looked) {") && t.contains("if (unread) W.read_failed else W.entry_removed"))
        assertTrue("and a way out", t.contains("if (e == null && looked) FluentButton(word(W.close), onClose"))
    }
}
