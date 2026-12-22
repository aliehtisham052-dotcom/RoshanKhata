package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** H3-01 (22 Dec 2026): a copy dated after today never comes first when a damaged book is rebuilt. */
class FutureDatedCopyIsNotNewestTest {
    private data class Copy(val day: String, val newestEntry: Long)

    private fun order(today: String, copies: List<Copy>, asked: MutableList<String> = ArrayList()) =
        DeviceClock.rebuildOrder(copies.sortedByDescending { it.day }, today, { it.day }) { asked += it.day; it.newestEntry }.map { it.day }

    @Test fun `one day with the clock in 2030 does not become the copy the book is rebuilt from`() {
        val asked = ArrayList<String>()
        val got = order("20270322", listOf(Copy("20270320", 300), Copy("20270321", 310), Copy("20300101", 100)), asked)
        assertEquals(listOf("20270321", "20270320", "20300101"), got)
        assertEquals("only the odd one is opened", listOf("20300101"), asked)
    }

    @Test fun `with the clock set back the copies dated after today go by what they hold`() {
        val got = order("20150101", listOf(Copy("20261221", 210), Copy("20300101", 100), Copy("20261222", 220)))
        assertEquals(listOf("20261222", "20261221", "20300101"), got)
    }

    @Test fun `a right clock changes nothing`() {
        val got = order("20261222", listOf(Copy("20261222", 3), Copy("20261221", 2)))
        assertEquals(listOf("20261222", "20261221"), got)
    }
}
