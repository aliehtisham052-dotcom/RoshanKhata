package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** BC-3069: a receipt printed again says what its points were worth on its own day. Made-up customer. */
class LoyaltyWorthKeptTest : AnswerFigureBase() {

    @Test
    fun `the point's value changed or switched off changes no old receipt`() = blocking {
        val dao = book("loyalty-worth")
        dao.setSetting(BookSettings.LOYALTY_POINTS_PER_100, "2")
        dao.setSetting(BookSettings.LOYALTY_POINT_VALUE, "0.5")
        val tariq = dao.insertParty(party("Tariq Store", "0300 0000001"))
        dao.insertLoyalty(LoyaltyEntry(partyId = tariq, points = 50.0, timestamp = dayStart, note = "Old ticket"))
        val id = dao.postSale(
            // before the value is changed below, also in the first hour after midnight
            Sale(partyId = tariq, timestamp = minOf(dayStart + hour, System.currentTimeMillis() - 1_000L), subtotal = 0.0, grandTotal = 0.0, paidTotal = 0.0, discountAmount = 25.0),
            listOf(SaleItem(saleId = 0, itemName = "Soap", quantity = 1.0, rate = 800.0)), emptyList(), pointsUsed = 10.0
        )
        suspend fun worth() = Loyalty.onReceipt(dao, dao.getSale(id)!!)!!.usedValue
        assertEquals(5.0, worth(), 0.0)
        dao.setSetting(BookSettings.LOYALTY_POINT_VALUE, "2")
        assertEquals("10 points were 5.00 that day, not 20.00", 5.0, worth(), 0.0)
        dao.setSetting(BookSettings.LOYALTY_POINTS_PER_100, null)
        dao.setSetting(BookSettings.LOYALTY_POINT_VALUE, null)
        assertEquals("points switched off", 5.0, worth(), 0.0)
    }
}
