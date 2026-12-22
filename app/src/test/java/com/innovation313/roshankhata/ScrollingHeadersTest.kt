package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The band over a list scrolls away with it (22 Dec 2026, RK-122): fixed, Cashbook's took the whole height of a phone turned on
 * its side and left no room for an entry. Only the title (and the figures it opens for) stays.
 */
class ScrollingHeadersTest {
    @Test fun `each band is an app bar over its list`() {
        val screens = mapOf(
            "activity_cashbook" to ("btnCloseDay" to "rvCash"),
            "activity_report" to ("totalsBar" to "rvReport"),
            "activity_ledger_report" to ("lrSummary" to "rvLedgerReport"),
            "activity_followup" to ("btnRemindAll" to "rvFollowUp")
        )
        for ((name, ids) in screens) {
            val xml = PhoneSource.layout(name)
            val bar = xml.substringAfter("<com.google.android.material.appbar.AppBarLayout").substringBefore("</com.google.android.material.appbar.AppBarLayout>")
            assertTrue(name, bar.contains("app:layout_scrollFlags=\"scroll|enterAlways\""))
            assertTrue("$name: ${ids.first} moves", bar.contains("@+id/${ids.first}\""))
            val list = xml.substringAfter("@string/appbar_scrolling_view_behavior")
            assertTrue("$name: the list follows the bar", list.contains("@+id/${ids.second}\""))
            assertEquals("$name has one header", 1, Regex("@\\+id/header\"").findAll(xml).count())
        }
    }
}
