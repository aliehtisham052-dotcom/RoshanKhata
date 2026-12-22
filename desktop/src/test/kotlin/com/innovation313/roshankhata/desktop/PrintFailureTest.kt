package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.print.PrinterException

/** A printer that refuses the job is told to the owner and noted (22 Dec 2026, the audit: it was dropped on its thread). */
class PrintFailureTest {

    @Test
    fun `a job that fails reaches the caller and the log`() {
        val told = ArrayList<Throwable>()
        val noted = ArrayList<Throwable>()
        StatementPrint.printAway({ throw PrinterException("offline") }, { told += it }, { noted += it }).join(5_000)
        assertEquals(listOf("offline"), told.map { it.message })
        assertEquals(listOf("offline"), noted.map { it.message })
    }

    @Test
    fun `a job that prints says nothing`() {
        val told = ArrayList<Throwable>()
        var printed = false
        StatementPrint.printAway({ printed = true }, { told += it }, { told += it }).join(5_000)
        assertTrue(printed && told.isEmpty())
    }
}
