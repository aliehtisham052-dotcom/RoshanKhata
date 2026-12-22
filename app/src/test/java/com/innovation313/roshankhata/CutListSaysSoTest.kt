package com.innovation313.roshankhata

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A list cut short says so and gives the rest (22 Dec 2026, H5-14). */
class CutListSaysSoTest {
    @Test fun `stock value names how many it shows`() {
        val s = PhoneSources.body(PhoneSources.kt("ProductsActivity.kt"), "showValuation")
        assertTrue(s.contains("R.string.showing_some") && s.contains("R.string.show_more"))
        assertFalse(s.contains("take(40)"))
    }

    @Test fun `the price list preview does too`() {
        assertTrue(PhoneSources.body(PhoneSources.kt("RateListActivity.kt"), "previewList").contains("R.string.showing_some"))
    }
}
