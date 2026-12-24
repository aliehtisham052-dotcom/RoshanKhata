package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** The review of 23 Dec 2026, group R5a: the small rules both devices share (BC-3371 to BC-3373). */
class ReviewR5aSmallTest {

    @Test fun `a number typed with its country's code only lacks the plus`() {
        assertEquals("+923001234567", DialledPhone.full("923001234567", "92"))
        assertEquals("+92 300 1234567", DialledPhone.full("92 300 1234567", "92"))
        assertEquals("+92 300 1234567", DialledPhone.full("0300 1234567", "92"))
        assertEquals("+92 3001234567", DialledPhone.full("3001234567", "92"))
        assertEquals("+971 501234567", DialledPhone.full("0501234567", "971"))
        assertEquals("+971501234567", DialledPhone.full("971501234567", "971"))
        assertEquals("+6281234567890", DialledPhone.full("6281234567890", "62"))
        assertEquals("an Indian mobile that starts with 91 is a mobile", "+91 9123456789", DialledPhone.full("9123456789", "91"))
        assertEquals("+973 39123456", DialledPhone.full("39123456", "973"))
        assertNull(DialledPhone.full("0", "92"))
    }

    private fun sent(vararg m: SentMark) = mapOf("marks" to "s:" + HudhudSendLog.encode(m.toList()))
    private fun marks(m: Map<String, String>) = HudhudSendLog.decode(ShopHabits.decode(m.getValue("marks")) as String)

    @Test fun `a copy of the same book keeps what both phones sent`() {
        val a = SentMark(7, SentKind.values()[0], 1_000L); val b = SentMark(9, SentKind.values()[0], 2_000L); val c = SentMark(7, SentKind.values()[0], 3_000L)
        assertEquals(listOf(a, b, c), marks(ShopHabits.laid(sent(a, c), sent(a, b))))
        assertEquals(listOf(b), marks(ShopHabits.laid(emptyMap(), sent(b))))
        assertEquals(listOf(a), marks(ShopHabits.laid(sent(a), sent())))
        val many = (1..HudhudSendLog.MAX_MARKS).map { SentMark(it.toLong(), a.kind, it.toLong()) }.toTypedArray()
        val both = marks(ShopHabits.laid(sent(*many), sent(SentMark(1, a.kind, 999_999L))))
        assertEquals(HudhudSendLog.MAX_MARKS, both.size); assertEquals(999_999L, both.last().at)
    }

    @Test fun `the later reminder of each customer still stays`() {
        val here = mapOf("5" to "l:20", "6" to "l:10"); val copy = mapOf("5" to "l:15", "6" to "l:30", "8" to "l:1")
        assertEquals(mapOf("5" to "l:20", "6" to "l:30", "8" to "l:1"), ShopHabits.laid(here, copy))
    }

    @Test fun `a unit saved with a capital is counted too`() {
        assertEquals("Bags", UnitWords.counted("Bag", 24.0, Locale.ENGLISH).replaceFirstChar { it.uppercase() })
        assertEquals("bags", UnitWords.counted("bag", 5.0, Locale.ENGLISH))
        assertEquals("kg", UnitWords.counted("kg", 5.0, Locale.ENGLISH))
        assertEquals("Crate", UnitWords.counted("Crate", 5.0, Locale.ENGLISH))
    }

    @Test fun `the licence of the computer's Java is there in full`() {
        val gpl = OpenSourceParts.texts(computer = true).toMap().getValue(OpenSourceParts.GPL)
        assertTrue(gpl.any { it.startsWith("0. This License applies") } && gpl.any { it.startsWith("12. IN NO EVENT") })
        assertTrue(gpl.last().endsWith("delete this exception statement from your version."))
        assertTrue(OpenSourceParts.texts(computer = false).none { it.first == OpenSourceParts.GPL })
    }
}
