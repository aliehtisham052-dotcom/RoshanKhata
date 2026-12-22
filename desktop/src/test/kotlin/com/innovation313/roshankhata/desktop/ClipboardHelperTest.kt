package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** "Copied" is said only when the clipboard took it: another program can hold it for a moment (22 Dec 2026, the audit). */
class ClipboardHelperTest {

    @Test
    fun `a clipboard busy for a moment is tried again`() {
        var tries = 0
        assertTrue(copyText("3400", pauseMs = 0) { if (++tries < 3) error("busy") })
        assertEquals(3, tries)
    }

    @Test
    fun `one that stays busy is not called copied`() {
        var tries = 0
        assertFalse(copyText("3400", pauseMs = 0) { tries++; error("busy") })
        assertEquals("three short tries, then it is said", 3, tries)
    }

    @Test
    fun `the calculator and the report go through it`() {
        val rel = "src/main/kotlin/com/innovation313/roshankhata/desktop"
        val dir = listOf(File(rel), File("desktop/$rel")).first { it.isDirectory }
        for (page in listOf("CalculatorPane.kt", "ReportProblem.kt")) {
            val src = dir.resolve(page).readText()
            assertFalse("$page writes the clipboard itself", src.contains("systemClipboard"))
            assertTrue("$page says when it could not", src.contains("W.copy_failed_clip"))
        }
    }
}
