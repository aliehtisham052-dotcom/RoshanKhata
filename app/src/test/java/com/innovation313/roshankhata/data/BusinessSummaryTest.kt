package com.innovation313.roshankhata.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** B-05 (22 Dec 2026): asking a shop's figures never lets Android delete its damaged book. */
class BusinessSummaryTest {
    @Test fun `the figures are read through the opener that keeps a damaged file`() {
        val sum = AppSource.body(AppSource.text("data/Businesses.kt"), "suspend fun summaryOf(")
        assertTrue(sum.contains("KhataDatabase.openOther(context, business)"))
        assertTrue("a book set aside is unknown, not nought", sum.contains("if (BookRecovery.waits(context, business.file)) error("))
    }

    @Test fun `every opener of a book on the phone keeps a damaged file`() {
        val dir = listOf("src/main/java", "app/src/main/java").map(::File).first { it.isDirectory }
        var seen = 0
        dir.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            val text = f.readText()
            Regex("Room\\.databaseBuilder\\(").findAll(text).forEach { m ->
                seen++
                assertTrue(f.name, text.substring(m.range.first, text.indexOf(".build()", m.range.first)).contains(".openHelperFactory(BookRecovery.SafeFactory("))
            }
        }
        assertTrue(seen >= 2)
    }
}
