package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.words.desktopWords
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.print.Printable
import java.util.Locale

/** A sheet that cannot be drawn ends the preview's wait with words, never an endless ring (22 Dec 2026, the audit). */
class PreviewFailureTest {

    @Test
    fun `a sheet that throws, or runs out of memory, is a failed one`() = runBlocking {
        assertEquals(LoadState.Failed, sheetsOf(Printable { _, _, _ -> error("no such font") }))
        assertEquals(LoadState.Failed, sheetsOf(Printable { _, _, _ -> throw OutOfMemoryError("page") }))
    }

    @Test
    fun `a sound sheet is read`() = runBlocking {
        val made = sheetsOf(ReportPrint(desktopWords(Locale.ENGLISH), false, "Noor Traders", "All", emptyList()))
        assertTrue(made is LoadState.Ready && made.value.count == 1)
    }
}
