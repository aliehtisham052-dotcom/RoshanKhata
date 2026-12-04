package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D71 (4 Dec 2026): the send log keeps which customer got a reminder opened, a PDF or a statement shared, and when, for 30 days, never
 * any message text. Pure rules; invented ids.
 */
class HudhudSendLogTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    @Test fun `marks older than 30 days are dropped and the 30th day is kept`() {
        val old = SentMark(1, SentKind.REMINDER, now - 30 * day - 1)
        val edge = SentMark(2, SentKind.PDF, now - 30 * day)
        val fresh = SentMark(3, SentKind.STATEMENT, now - day)
        assertEquals(listOf(edge, fresh), HudhudSendLog.prune(listOf(fresh, old, edge), now))
    }

    @Test fun `at most 500 marks are kept and they are the newest`() {
        val marks = (1..600).map { SentMark(it.toLong(), SentKind.REMINDER, now - 600 * 1000L + it * 1000L) }
        val kept = HudhudSendLog.prune(marks, now)
        assertEquals(HudhudSendLog.MAX_MARKS, kept.size)
        assertEquals(101L, kept.first().partyId)
        assertEquals(600L, kept.last().partyId)
    }

    @Test fun `encode and decode give the same marks back`() {
        val marks = listOf(SentMark(7, SentKind.REMINDER, now - 5), SentMark(9, SentKind.PDF, now - 4), SentMark(7, SentKind.STATEMENT, now - 3))
        assertEquals(marks, HudhudSendLog.decode(HudhudSendLog.encode(marks)))
        assertEquals(emptyList<SentMark>(), HudhudSendLog.decode(HudhudSendLog.encode(emptyList())))
    }

    @Test fun `a damaged line is skipped and never throws`() {
        val text = listOf("5|PDF|1000", "", "x|PDF|1000", "5|LETTER|1000", "5|PDF", "5|PDF|abc", "5|PDF|1000|extra", "|||", "6|STATEMENT|2000")
            .joinToString("\n")
        assertEquals(listOf(SentMark(5, SentKind.PDF, 1000), SentMark(6, SentKind.STATEMENT, 2000)), HudhudSendLog.decode(text))
        assertEquals(emptyList<SentMark>(), HudhudSendLog.decode("\u0000￿ garbage \r\n|"))
    }

    @Test fun `the same customer and kind within 60 seconds is one mark`() {
        val first = HudhudSendLog.add(emptyList(), SentMark(1, SentKind.REMINDER, now - 30_000), now)
        val second = HudhudSendLog.add(first, SentMark(1, SentKind.REMINDER, now), now)
        assertEquals(listOf(SentMark(1, SentKind.REMINDER, now)), second)
    }

    @Test fun `another kind, another customer, or a minute later is a new mark`() {
        var marks = HudhudSendLog.add(emptyList(), SentMark(1, SentKind.REMINDER, now - 120_000), now)
        marks = HudhudSendLog.add(marks, SentMark(1, SentKind.PDF, now - 119_000), now)
        marks = HudhudSendLog.add(marks, SentMark(2, SentKind.REMINDER, now - 118_000), now)
        marks = HudhudSendLog.add(marks, SentMark(1, SentKind.REMINDER, now - 10_000), now)
        assertEquals(4, marks.size)
    }

    @Test fun `add prunes what is old`() {
        val marks = HudhudSendLog.add(listOf(SentMark(1, SentKind.PDF, now - 31 * day)), SentMark(2, SentKind.PDF, now), now)
        assertEquals(listOf(SentMark(2, SentKind.PDF, now)), marks)
    }

    @Test fun `onDay keeps the marks of that day only`() {
        val marks = listOf(SentMark(1, SentKind.PDF, now - 1), SentMark(2, SentKind.PDF, now), SentMark(3, SentKind.PDF, now + day - 1), SentMark(4, SentKind.PDF, now + day))
        assertEquals(listOf(2L, 3L), HudhudSendLog.onDay(marks, now, now + day).map { it.partyId })
    }

    @Test fun `no message text can be stored, a line is only an id, a kind and a time`() {
        val line = HudhudSendLog.encode(listOf(SentMark(42, SentKind.STATEMENT, now)))
        assertEquals("42|STATEMENT|$now", line)
        assertTrue(SentMark::class.java.declaredFields.none { it.type == String::class.java })
    }
}
