package com.innovation313.roshankhata.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** BC-3106 (R2a-06): a sum of goods never adds bags to kilos. Four old sums did, called by tests alone, and one was named as what counts stock. */
class StockSumsKeepUnitsTest {
    @Test fun `every sum of goods per product is per unit too`() {
        val root = generateSequence(File(".").absoluteFile) { it.parentFile }.firstOrNull { File(it, "app/src/main").isDirectory }
        assumeTrue("the sources are not beside this module", root != null)
        val dao = File(root, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt").readText().replace("\r\n", "\n")
        val sums = Regex("@Query\\((?:[^@]*?)\\)\\s+suspend fun (\\w+)\\([^)]*\\): List<Stock\\.ProductQty>").findAll(dao).toList()
        assertTrue("found ${sums.size}", sums.size >= 6)
        assertEquals("one figure under one of two units", emptyList<String>(),
            sums.filter { Regex("(?i)(MIN|MAX)\\([a-z.]*unit\\)").containsMatchIn(it.value) || !Regex("GROUP BY [^\"]*unit").containsMatchIn(it.value) }.map { it.groupValues[1] })
    }
}
