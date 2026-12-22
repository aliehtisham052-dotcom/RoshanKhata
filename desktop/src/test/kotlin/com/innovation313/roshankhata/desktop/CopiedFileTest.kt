package com.innovation313.roshankhata.desktop

import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The saved PDF on the clipboard as a file, and as nothing else. */
class CopiedFileTest {
    @Test
    fun `it is the file, never its path as words`() {
        val f = File("Test Invoice INV-1.pdf").absoluteFile
        val c = CopiedFile(f)
        assertEquals(listOf(f), c.getTransferData(DataFlavor.javaFileListFlavor))
        assertEquals(1, c.transferDataFlavors.size)
        assertFalse(c.isDataFlavorSupported(DataFlavor.stringFlavor))
        try { c.getTransferData(DataFlavor.stringFlavor); fail("words") } catch (e: UnsupportedFlavorException) { }
    }

    @Test
    fun `a file that is gone is not called copied`() {
        assertFalse(copyFile(File("no such folder/none.pdf")))
    }

    @Test
    fun `the message promises the paste only when it was copied, and keeps the sure way`() {
        val s = paneSource("RecordsPanes.kt").between("fun sendOnWhatsApp(", "fun convert(")
        assertTrue(s.contains("if (copied)") && s.contains("showInFolder(file)") && s.contains("W.invoice_whatsapp_pc"))
    }
}
