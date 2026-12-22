package com.innovation313.roshankhata.desktop

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-239, RK-271, RK-034: copied is said only when it is, a file gets its ending once, a failed export leaves the old file, a refused export shows nothing. */
class DeskFilesTest {

    @Test
    fun `the clipboard is tried three times and a failure is told`() {
        var tries = 0
        assertFalse(copyText("x", 0) { tries++; error("busy") })
        assertEquals(3, tries)
        tries = 0
        assertTrue(copyText("x", 0) { if (++tries < 2) error("busy") })
        assertEquals(2, tries)
    }

    @Test
    fun `an ending is added once`() {
        assertEquals("dues.csv", withEnding("dues", "csv"))
        assertEquals("dues.CSV", withEnding("dues.CSV", ".csv"))
        assertEquals("dues.v2.png", withEnding("dues.v2", "png"))
    }

    @Test
    fun `a write that fails half-way leaves the file that was there and nothing beside it`() {
        val dir = Files.createTempDirectory("rk-whole").toFile()
        try {
            val f = File(dir, "dues.csv").apply { writeText("old") }
            runCatching { writeWhole(f) { it.writeText("ne"); error("disk full") } }
            assertEquals("old", f.readText())
            writeWhole(f) { it.writeText("new") }
            assertEquals("new", f.readText())
            assertEquals(listOf("dues.csv"), dir.list()!!.toList())
        } finally { dir.deleteRecursively() }
    }

    @Test
    fun `a sheet is gated, then written down, then shown`() {
        val f = DeskSource.function("DeskKit.kt", "suspend fun exportSheet(")
        val order = listOf("Gates.await(Access.Permission.EXPORT)", "AuditAction.EXPORT", "    show()").map { f.indexOf(it) }
        assertTrue(order.all { it >= 0 })
        assertEquals(order.sorted(), order)
    }
}
