package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R6a-16 and R6a-17 (BC-3307, BC-3310): what stood open behind the lock comes back to its own person only. */
class PageKeepTest {
    @Test fun `a form is laid by for its own person and shown to nobody else`() {
        val keep = PageKeep()
        keep.typed("4", true)
        keep.layBy("4", mapOf("bill" to listOf("14 lines")))
        assertNull("the owner's page is his own", keep.take(""))
        assertNull(keep.take("5"))
        assertTrue("closing asks about it", keep.anyTyped)
        assertEquals(listOf("14 lines"), keep.take("4")!!["bill"])
        assertFalse(keep.anyTyped)
        assertNull("once", keep.take("4"))
    }

    @Test fun `a restored book drops what was typed on the old one`() {
        val keep = PageKeep()
        keep.layBy("", mapOf("a" to listOf(1))); keep.typed("", true)
        keep.forget()
        assertNull(keep.take("")); assertFalse(keep.anyTyped)
        assertTrue("pageKeep.forget(); entryKeep.clear()" in DeskSource.of("Main.kt"))
    }

    @Test fun `the page is still not drawn behind the lock`() {
        val m = DeskSource.part("Main.kt", "val shut = behindLock()", "backup = { file, progress")
        assertTrue(m.indexOf("if (!unlocked) LockScreen(") in 0 until m.indexOf("pageKeep.Page(person"))
        assertTrue("else if (com.innovation313.roshankhata.data.Access.locked)" in m)
    }

    @Test fun `every form that can hold typing is kept`() {
        val forms = mapOf(
            "BillForm.kt" to listOf("items", "totalText", "name", "batch"), "InvoiceForm.kt" to listOf("lines", "customer", "note"),
            "PartyForm.kt" to listOf("name", "phone"), "CashbookPane.kt" to listOf("adding", "closing", "amountText", "counted", "opening"),
            "CashEditDialog.kt" to listOf("amountText"), "ChequesPane.kt" to listOf("form", "amountText"), "ProductEdit.kt" to listOf("name", "cash"),
            "RecordsPanes.kt" to listOf("editingBill", "lineFor", "editingInvoice", "paying", "total"), "BillEdit.kt" to listOf("bill", "number", "qty"),
            "Main.kt" to listOf("section", "addParty", "editingParty", "invoiceFrom"), "SchemesPane.kt" to listOf("form", "adding", "name"),
            "StaffPane.kt" to listOf("editing", "amount"), "OrdersPane.kt" to listOf("editing", "receiving"), "InventoryPane.kt" to listOf("counting", "adjusting")
        )
        for ((file, names) in forms) for (n in names)
            assertTrue("$file $n", Regex("var $n by rememberSaveable").containsMatchIn(DeskSource.of(file)))
        assertTrue("rememberSaveable { now }" in DeskSource.of("Shell.kt"))
        assertFalse("a PIN being typed is never kept", "var pin by rememberSaveable" in DeskSource.of("StaffPane.kt"))
    }

    @Test fun `the locked window's X neither shows nor gives up the open bill`() {
        val m = DeskSource.of("Main.kt")
        assertTrue("nothingUnfinished(counterDraft.isEmpty || behindLock(), OpenDialogs.anyTyped(), kept)" in m)
        val asked = m.substringAfter("leaving?.let { go ->").substringBefore("} else LeaveQuestion(")
        assertTrue("if (shut)" in asked)
        assertFalse("counterDraft.clear()" in asked)
    }
}
