package com.innovation313.roshankhata.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-2201: nine actions had words in every language, and Who did what still showed their codes ("plan_closed"): nobody asked for them. */
class AuditActionWordsTest {
    @Test
    fun everyActionHasItsWords() {
        val dir = generateSequence(File(".").absoluteFile) { it.parentFile }
            .map { File(it, "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data") }.first { it.isDirectory }
        val actions = Regex("""const val ([A-Z_]+) = """").findAll(File(dir, "Sale.kt").readText().substringAfter("object AuditAction {")).map { it.groupValues[1] }.toList()
        assertTrue("the list was not read", actions.size > 80)
        val said = SharedScreenSource.all.getValue("AuditScreen.kt").substringAfter("fun auditActionName(")
        assertEquals(emptyList<String>(), actions.filterNot { said.contains("AuditAction.$it ->") })
    }
}
