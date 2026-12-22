package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A product with none left says "Out of stock" in red, as the tile above counts it (RK-157, BC-1874): a 0 stood in green. */
class ZeroStockSaysOutTest {
    @Test fun `none left is said in words and never in green`() {
        val row = PhoneSources.body(PhoneSources.kt("ui/ProductAdapter.kt"), "onBindViewHolder")
        assertTrue(row.contains("if (onHand == 0.0) ctx.getString(R.string.stat_out_of_stock)"))
        assertTrue(row.contains("onHand <= 0 -> R.color.red_gave_text"))
    }
}
