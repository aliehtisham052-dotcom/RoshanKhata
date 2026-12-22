package com.innovation313.roshankhata

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.InvoicePdfExport
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** H2-10 (22 Dec 2026): the slash in "2026/27-15" was read as a folder that is not there, so that bill never printed. */
@RunWith(AndroidJUnit4::class)
class InvoiceFileNameTest {
    @Test fun aSlashInTheNumberStillPrints() {
        assertEquals("2026-27-15", InvoicePdfExport.numberInFileName("2026/27-15"))
        assertEquals("---x", InvoicePdfExport.numberInFileName("../x"))
        assertEquals("INV-000013", InvoicePdfExport.numberInFileName("INV-000013"))
        assertEquals("doc", InvoicePdfExport.numberInFileName("  "))
    }
}
