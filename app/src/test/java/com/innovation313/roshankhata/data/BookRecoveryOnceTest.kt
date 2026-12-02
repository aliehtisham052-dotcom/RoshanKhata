package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * BC-507 (c), 2 Dec 2026: the open helper that saw a damaged book keeps reporting its damaged handle by the book's NAME,
 * and each report moved "the damaged book" aside, which after the rebuild is the healthy book. The callback now moves the
 * book aside at most once per helper. A SOURCE check (Room and the file system cannot be driven on the JVM).
 */
class BookRecoveryOnceTest {
    private val root: File = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
    private val text = File(root, "com/innovation313/roshankhata/data/BookRecovery.kt").readText().replace("\r\n", "\n")

    private fun callback(): String {
        val start = text.indexOf("override fun onCorruption")
        assertTrue("no onCorruption", start >= 0)
        return text.substring(start, text.indexOf("\n                }\n", start))
    }

    @Test fun theFlagIsMadePerHelper() {
        val create = text.substring(text.indexOf("override fun create("))
        assertTrue("flag made inside create()", create.indexOf("AtomicBoolean(false)") in 0 until create.indexOf("override fun onCorruption"))
    }

    @Test fun aSecondReportMovesNothing() {
        val c = callback()
        assertTrue("checks the flag first", c.indexOf("movedAside.get()") in 0 until c.indexOf("keepAside("))
        assertTrue("returns when set", c.contains("if (movedAside.get()) return"))
    }

    @Test fun theFlagIsSetOnlyWhenTheMoveWorked() {
        val c = callback()
        val keep = c.indexOf("keepAside(")
        assertTrue(c.indexOf("movedAside.set(true)") > keep)
        assertEquals("one move per callback", 1, Regex("keepAside\\(").findAll(c).count())
    }

    @Test fun theCheckAndTheMoveShareOneLock() {
        val c = callback()
        assertTrue(c.indexOf("synchronized(movedAside)") in 0 until c.indexOf("movedAside.get()"))
    }
}
