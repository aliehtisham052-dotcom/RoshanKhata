package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A sideways row goes back to where it is read from, not to its left edge (23 Dec 2026, BC-2743). */
class RowStartTest {

    @Test
    fun `the start is the left edge in English and the right edge in Urdu`() {
        assertEquals(0, RowStart.at(rtl = false, content = 1500, window = 984))
        assertEquals(516, RowStart.at(rtl = true, content = 1500, window = 984))
        assertEquals("a set that fits does not move", 0, RowStart.at(rtl = true, content = 600, window = 984))
    }

    @Test
    fun `no sideways row is sent to its left edge`() {
        val main = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val bad = Regex("""HorizontalScrollView\)?\??\)?\s*\??\.(smoothS|s)crollTo\(0""")
        assertTrue("the check finds the fault it is for", bad.containsMatchIn("(chips.parent as? android.widget.HorizontalScrollView)?.scrollTo(0, 0)"))
        val rows = main.walkTopDown().filter { it.extension == "kt" }.filter { bad.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), rows)
        val sheet = File(main, "com/innovation313/roshankhata/ui/HudhudSheet.kt").readText()
        assertEquals("new chips, the Stop chip, and the row moved", 3, Regex("RowStart\\.show\\(it\\)").findAll(sheet).count())
    }
}
