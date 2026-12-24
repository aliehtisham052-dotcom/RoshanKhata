package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** BC-3104 (R2a-07, R2a-37): 1000/3 on a cash sale, "change both": the sale stood at 333.33 and its cash at 333.3333333. */
class PairAmountToTheCoinTest {
    @Test fun `the other half is kept to the coin and he owes nothing`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); val sale = dao.gave(hina, 600.0); val got = dao.recordCashForSale(sale)!!
        dao.updateEntryWithItemsAudited(dao.getEntry(sale)!!.copy(amount = 1000.0 / 3), emptyList())
        assertTrue(dao.setPairAmount(got, sale, 1000.0 / 3))
        assertEquals(333.33, dao.getEntry(got)!!.amount, 0.0)
        assertEquals("not a hair left", 0.0, dao.liveBalance(hina), 0.0)
    }

    @Test fun `a minus or no number is refused and nothing is written`() = moneyBook { dao, _ ->
        val hina = dao.party("Hina Test"); val sale = dao.gave(hina, 600.0); val got = dao.recordCashForSale(sale)!!
        for (bad in listOf(-5.0, Double.NaN, Double.POSITIVE_INFINITY)) assertTrue("$bad", runCatching { dao.setPairAmount(got, sale, bad) }.isFailure)
        assertEquals(600.0, dao.getEntry(got)!!.amount, 0.0)
    }
}
