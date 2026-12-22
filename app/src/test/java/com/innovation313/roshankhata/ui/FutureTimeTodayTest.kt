package com.innovation313.roshankhata.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * H3-22b (22 Dec 2026): the date picker stops at today but the time picker did not, so 23:00 chosen at noon was saved.
 * A moment that has not come yet becomes now. (Part a, a plan at a month's end, is the owner's question: untouched.)
 */
class FutureTimeTodayTest {
    @Test
    fun aLaterHourTodayBecomesNowAndAnEarlierOneIsKept() {
        val now = 1_700_000_000_000L
        assertEquals(now, DateTimeField.notLater(now + 11L * 3_600_000, now))
        assertEquals(now - 5_000, DateTimeField.notLater(now - 5_000, now))
        assertEquals(now, DateTimeField.notLater(now, now))
    }

    @Test
    fun thePickedTimeGoesThroughItBeforeItIsKeptShownAndHandedOn() {
        val src = File(ThemeRes.java, "com/innovation313/roshankhata/ui/DateTimeField.kt").readText(Charsets.UTF_8)
        val at = src.indexOf("chosen = notLater(cal.timeInMillis)")
        assertTrue("chosen is clamped", at > 0)
        val tail = src.substring(at)
        assertTrue("the calendar is set back, then rendered, then handed on",
            tail.indexOf("cal.timeInMillis = chosen") in 1 until tail.indexOf("render()") && tail.indexOf("render()") < tail.indexOf("onPicked(chosen)"))
    }
}
