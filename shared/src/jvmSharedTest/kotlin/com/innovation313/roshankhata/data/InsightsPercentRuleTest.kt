package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * BC-1230 (15 Dec 2026): the ONE rule for a change shown as a whole percent, [Insights.wholePercent], read by the Sale Insights page
 * (phone and computer, through [SaleInsights.changePercent]) and by the assistant's trend card. Rounded to the nearest whole percent,
 * a half away from nought. Plain Kotlin: no book. Figures are invented; the two spans of the class are this month 1,129.00 against
 * 1,000.00 so far (12.9%), which the page used to cut to 12 and the card rounded to 13.
 */
class InsightsPercentRuleTest {

    @Test fun `12 point 9 is 13 and minus 12 point 9 is minus 13, never cut toward nought`() {
        assertEquals(13, Insights.wholePercent(12.9))
        assertEquals(-13, Insights.wholePercent(-12.9))
    }

    @Test fun `below the half goes down, a half goes away from nought on both sides`() {
        assertEquals(12, Insights.wholePercent(12.49))
        assertEquals(13, Insights.wholePercent(12.5))
        assertEquals(-12, Insights.wholePercent(-12.49))
        assertEquals(-13, Insights.wholePercent(-12.5))
        assertEquals(1, Insights.wholePercent(0.5))
        assertEquals(0, Insights.wholePercent(0.49))
        assertEquals(0, Insights.wholePercent(-0.49))
    }

    @Test fun `arithmetic noise cannot tip a true half the wrong way`() {
        // 1,125.00 against 1,000.00 is exactly 12.5%; a value one step below it in the double is still a half.
        assertEquals(13, Insights.wholePercent(12.499999999999998))
        assertEquals(-13, Insights.wholePercent(-12.499999999999998))
        assertEquals(13, Insights.wholePercent((1_125.0 - 1_000.0) / 1_000.0 * 100.0))
    }

    @Test fun `the page's percent is this rule on its own two figures`() {
        fun page(now: Double, soFar: Double) = SaleInsights(
            thisMonthTotal = now, lastMonthTotal = soFar, lastMonthSoFar = soFar, salesCount = 1, topProducts = emptyList(), topCustomers = emptyList()
        ).changePercent
        assertEquals(13, page(1_129.0, 1_000.0))
        assertEquals(-13, page(871.0, 1_000.0))
        assertEquals(0, page(1_000.0, 1_000.0))
        assertEquals(null, page(500.0, 0.0))
    }

    @Test fun `no number at all reads nought`() {
        assertEquals(0, Insights.wholePercent(Double.NaN))
        assertEquals(0, Insights.wholePercent(Double.POSITIVE_INFINITY))
    }
}
