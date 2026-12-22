package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-170, P4-17 (22 Dec 2026): a slow PDF showed nothing, and a second tap made and opened it twice. */
class InvoiceOpenOnceTest {
    private val screen = PhoneDSource.kt("InvoicesActivity.kt")

    @Test fun `every way to a document's PDF goes through the one gate`() {
        for (door in listOf("sendPdfToCustomer", "sharePdf")) assertTrue(door, PhoneDSource.body(screen, door).contains("withDoc {"))
        assertTrue(screen.contains("private fun openPdf(id: Long) = withDoc {"))
        val made = Regex("""buildPdf(File|Uri)\(""").findAll(screen).count()
        val declared = Regex("""fun buildPdf(File|Uri)\(""").findAll(screen).count()
        assertEquals("two declarations, one inside the other, and the three doors", declared + 1 + 3, made)
    }

    @Test fun `the gate takes one at a time, shows it is working, and always opens again`() {
        val gate = PhoneDSource.body(screen, "withDoc")
        assertTrue(gate.indexOf("if (busyDoc) return") in 0 until gate.indexOf("busyDoc = true"))
        assertTrue(gate.contains("PdfMaking.start("))
        assertEquals("let go when refused and when opened", 2, Regex("busyDoc = false").findAll(gate).count())
        assertTrue(gate.contains("finally"))
    }
}
