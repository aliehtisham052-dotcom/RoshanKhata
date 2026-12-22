package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * The money totals on Windows (25 Oct 2026, the audit): they opened on show
 * and the eye forgot its choice; the phone keeps them as dots until the owner
 * opens them, and remembers (BalancePrivacy). A customer at the counter sees
 * dots, not the shop's position.
 */
class TotalsHiddenTest {

    @Test
    fun `totals start hidden and the eye's choice survives a restart`() {
        val dir = Files.createTempDirectory("rk-totals").toFile()
        try {
            val file = dir.resolve("app.properties")
            assertTrue("hidden on a computer that never chose", AppPrefs(file).balancesHidden())
            AppPrefs(file).setBalancesHidden(false)
            assertFalse("opened stays opened", AppPrefs(file).balancesHidden())
            AppPrefs(file).setBalancesHidden(true)
            assertTrue(AppPrefs(file).balancesHidden())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `the mask gives nothing of the figure away`() {
        assertFalse(TOTALS_MASK.any { it.isDigit() })
    }

    @Test
    fun `the eye hides the amounts in Home's notices too`() {
        // RK-240: a cheque's row read "Hina \u00b7 Rs 45,000" beside totals shown as dots.
        assertEquals("Hina \u00b7 $TOTALS_MASK", hideMoney("Hina \u00b7 Rs 45,000", "Rs"))
        assertEquals("Kamran \u00b7 $TOTALS_MASK", hideMoney("Kamran \u00b7 Rs 1.250,50", "Rs"))
        assertEquals("Short by $TOTALS_MASK, 12 Jan.", hideMoney("Short by Rs 3,751.00, 12 Jan.", "Rs"))
        assertEquals("counts, days and names stay", "3 batches, 12 Jan, Hina", hideMoney("3 batches, 12 Jan, Hina", "Rs"))
        assertEquals("a sign with marks of its own", "x $TOTALS_MASK", hideMoney("x $ 20", "$"))
    }
}
