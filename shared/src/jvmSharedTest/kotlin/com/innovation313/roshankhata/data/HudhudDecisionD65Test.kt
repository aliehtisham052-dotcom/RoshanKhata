package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D65 (the owner's Q2, accepted 4 Dec 2026, BC-725): "sab se acha customer" leaves out anyone who pays slower than twice the shop's
 * usual pace, by the Payment Radar's own red line, so the ranking, the light line and the Radar read ONE rule. Invented names only.
 */
class HudhudDecisionD65Test {

    private val book = mapOf(
        1L to listOf(40, 45, 50), // Tariq: median 45 against a shop pace of 20: over twice, left out
        2L to listOf(8, 8, 8),    // Imran: 8 days
        3L to listOf(15, 15, 15), // Zahid: 15 days
    )
    private val buyers = listOf(HudhudRanks.Buyer(1, 180_000.0, 5, 6), HudhudRanks.Buyer(2, 120_000.0, 4, 5), HudhudRanks.Buyer(3, 60_000.0, 3, 3))

    @Test fun `a customer slower than twice the shop pace is left out and counted apart`() {
        val slow = HudhudRanks.slow(book, 20)
        assertEquals(setOf(1L), slow)
        val best = HudhudRanks.best(buyers, emptySet(), slow)
        assertEquals(listOf(2L, 3L), best.rows.map { it.id })
        assertEquals(0, best.leftOut); assertEquals(1, best.leftSlow)
    }

    @Test fun `exactly twice the pace stays in, and a pace needs three credits paid back`() {
        assertEquals(emptySet<Long>(), HudhudRanks.slow(mapOf(1L to listOf(40, 40, 40)), 20))
        assertEquals(setOf(1L), HudhudRanks.slow(mapOf(1L to listOf(41, 41, 41)), 20))
        assertEquals(emptySet<Long>(), HudhudRanks.slow(mapOf(1L to listOf(90, 90)), 20))
    }

    @Test fun `no shop pace known means nobody is called slow`() {
        assertEquals(emptySet<Long>(), HudhudRanks.slow(book, null))
        assertEquals(buyers.map { it.id }, HudhudRanks.best(buyers, emptySet(), HudhudRanks.slow(book, null)).rows.map { it.id })
    }

    @Test fun `a customer both late and slow is counted once, as late`() {
        val best = HudhudRanks.best(buyers, setOf(1L), setOf(1L))
        assertEquals(1, best.leftOut); assertEquals(0, best.leftSlow)
        assertEquals(listOf(2L, 3L), best.rows.map { it.id })
    }

    @Test fun `the ranking and the light line read the same red line for every pace`() {
        for (shop in 1..40) for (typical in 1..120) {
            val slow = 1L in HudhudRanks.slow(mapOf(1L to listOf(typical, typical, typical)), shop)
            val care = HudhudRanks.light(typical, shop, 0, 0, false) == HudhudRanks.Light.CARE
            assertTrue("typical $typical shop $shop", slow == care)
        }
    }
}
