package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.DesktopDatabase
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

/** RK-253: a link to a document older than the page read so far opened the newest one instead, with Delete beside it. */
class DocOpenOldTest {

    @Test
    fun `the document asked for is shown, or none, never another`() {
        val dir = Files.createTempDirectory("rk-docold").toFile()
        val db = DesktopDatabase.open(dir.resolve("khata.db"))
        try {
            runBlocking {
                val dao = db.khataDao()
                fun line(rate: Double) = listOf(InvoiceItem(invoiceId = 0, itemName = "Urea", quantity = 2.0, rate = rate))
                val old = dao.saveInvoiceWithItems(Invoice(customerName = "Kamran", invoiceDate = 1_700_000_000_000), line(100.0))
                val new = dao.saveInvoiceWithItems(Invoice(customerName = "Hina", invoiceDate = 1_760_000_000_000), line(300.0))
                val page = listOf(documentSummary(dao, new)!!)
                val outside = documentSummary(dao, old)!!
                assertEquals(200.0, outside.grandTotal, 0.001)
                assertEquals("nothing chosen: the newest", new, openDocument(page, null, null)?.id)
                assertEquals(old, openDocument(page, old, outside)?.id)
                assertNull("still being read: not Hina's", openDocument(page, old, null))
                assertNull("the last one read is not the one asked for now", openDocument(page, 999L, outside))
                dao.deleteDocument(old)
                assertNull("gone", documentSummary(dao, old))
            }
        } finally {
            db.close(); dir.deleteRecursively()
        }
    }
}
