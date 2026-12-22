package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** With no price in the shop the price list still offers a way to add one (22 Dec 2026, P3-18). */
class RateListAllUnpricedTest {
    @Test fun `the empty page has the button`() {
        val l = PhoneSources.layout("activity_rate_list")
        val empty = l.substring(l.indexOf("@+id/rateListEmpty"), l.indexOf("@+id/rateListBar\"", l.indexOf("@+id/rateListEmpty")))
        assertTrue(empty.contains("@+id/btnRateAddPrices") && empty.contains("@string/add_prices"))
        assertTrue(PhoneSources.code(PhoneSources.kt("RateListActivity.kt")).contains("R.id.btnRateAddPrices).setOnClickListener { showUnpriced() }"))
    }
}
