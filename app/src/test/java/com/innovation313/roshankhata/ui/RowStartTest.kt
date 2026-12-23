package com.innovation313.roshankhata.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A sideways row goes back to where it is read from, not to its left edge (23 Dec 2026, BC-2743). */
class RowStartTest {

    @Test
    fun `no sideways row is sent to its left edge`() {
        val main = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val bad = Regex("""HorizontalScrollView\)?\??\)?\s*\??\.(smoothS|s)crollTo\(0""")
        assertTrue("the check finds the fault it is for", bad.containsMatchIn("(chips.parent as? android.widget.HorizontalScrollView)?.scrollTo(0, 0)"))
        val rows = main.walkTopDown().filter { it.extension == "kt" }.filter { bad.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), rows)
        val sheet = File(main, "com/innovation313/roshankhata/ui/HudhudSheet.kt").readText()
        assertTrue("his chips wrap (BC-2951), so none stands out of sight sideways", sheet.contains("ChipRows.pick(") && !sheet.contains("HorizontalScrollView"))
        // 40 dp drawn in 48 without an inset, which would take the words' own padding.
        for (n in listOf("bg_hudhud_chip", "bg_hudhud_leave")) assertTrue(n, File(ThemeRes.res, "drawable/$n.xml").readText().contains("<layer-list"))
    }

    /** The list helper's last argument is what is shown: Invoices gives it after the brackets, and one more argument put last took its place (BC-2950). */
    @Test
    fun `a growing list is told what it shows last`() {
        val main = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val helper = File(main, "com/innovation313/roshankhata/ui/GrowingList.kt").readText()
        assertTrue(Regex("""ahead: \(\) -> Int = \{ 0 \}, shown: \(\) -> Int\) \{""").containsMatchIn(helper))
    }
}
