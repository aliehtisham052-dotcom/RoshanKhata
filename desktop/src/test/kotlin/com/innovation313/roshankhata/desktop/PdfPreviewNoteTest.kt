package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** After one good save, a failed second one was green and a click opened the first file (22 Dec 2026, the audit). */
class PdfPreviewNoteTest {

    @Test
    fun `a failure after a good save is red and opens nothing`() {
        val note = PreviewNote()
        note.saved(File("INV-000001.pdf"), "Saved")
        assertFalse(note.bad)
        assertEquals("INV-000001.pdf", note.file?.name)
        note.failed("Could not save")
        assertTrue(note.bad)
        assertNull("the first file is not what the failure is about", note.file)
        assertEquals("Could not save", note.text)
    }

    @Test
    fun `a new try starts with nothing said`() {
        val note = PreviewNote()
        note.failed("Could not save")
        note.clear()
        assertNull(note.text)
        assertFalse(note.bad)
    }
}
