package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3 Nov 2026 audit, L25: a crash record keeps the kind of failure and where, never what was typed. */
class LogTextTest {

    @Test
    fun `a logged error keeps its kind and place but not what was typed`() {
        val trace = LogText.trace(IllegalStateException("save failed", NumberFormatException("For input string: \"0300 1234567\"")))
        assertTrue(trace.startsWith("java.lang.IllegalStateException: save failed"))
        assertTrue(trace.contains("Caused by: java.lang.NumberFormatException"))
        assertTrue(trace.contains("\tat "))
        assertFalse(trace.contains("1234567"))
    }

    @Test
    fun `short figures stay, long ones and codes go`() {
        assertEquals("HTTP 503 from port 47313", LogText.clean("HTTP 503 from port 47313"))
        assertEquals("phone #", LogText.clean("phone 03001234567"))
        assertEquals("key …", LogText.clean("key a1B2c3D4e5F6g7H8i9"))
    }

    @Test
    fun `a file path or name with a customer in it goes`() {
        assertEquals("cannot write <file> now", LogText.clean("cannot write /home/u/Documents/Roshan Khata/Statement_Test Traders.pdf now"))
        assertEquals("cannot write <file> now", LogText.clean("cannot write C:\\Users\\u\\Documents\\Statement_Test Traders.pdf now"))
        assertEquals("HTTP 503 from port 47313", LogText.clean("HTTP 503 from port 47313"))
    }

    /** BC-3212 (23 Dec 2026): commas and spaces inside a figure hid it from "six digits in a row". */
    @Test
    fun `an amount or a number written with commas, spaces or dashes goes too`() {
        for (book in listOf("1,250,000", "0300 1234567", "+92 300 1234567", "0300-1234567", "(042) 3578 1234", "12,50,000", "1,250", "1250.75", "Rs 4500", "Rs. 90",
            "PKR 25000", "\u20a8 800", "\u06f1\u06f2\u066c\u06f5\u06f0\u06f0", "35201-2345671-1", "1,250,000.50"))
            assertEquals(book, "owes # to Ali", LogText.clean("owes $book to Ali"))
        for (plain in listOf("HTTP 503 from port 47313", "code 1299 at row 12", "version 2.1.0", "schema 48, table 3", "exit 137 after 20 s"))
            assertEquals(plain, LogText.clean(plain))
    }

}
