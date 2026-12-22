package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Best sellers keep one product one row after a rename (H5-15b, 22 Dec 2026), units apart, and a loan is no sale. */
class TopProductsRenameTest {

    @Test
    fun `renamed between two sales`() = moneyBook { dao, _ ->
        val c = dao.party("Kamran Test")
        val id = dao.product("Demo Oil")
        dao.gave(c, 300.0, items = listOf(goods("Demo Oil", 3.0, 100.0, id), goods("demo tea", 1.0, 5.0)))
        dao.productById(id)!!.let { dao.editProduct(it, it.copy(name = "Demo Oil 1L")) }
        dao.gave(c, 400.0, items = listOf(goods("Demo Oil 1L", 4.0, 100.0, id), goods("Demo Tea ", 1.0, 5.0), goods("Demo Oil 1L", 1.0, 900.0, id, "carton")))
        val loan = dao.insertEntry(LedgerEntry(partyId = c, amount = 1.0, isGiven = true, entryNumber = "RK-9", timestamp = MONEY_DAY, isQarzeHasna = true))
        dao.insertEntryItems(listOf(goods("Demo Oil 1L", 50.0, 1.0, id).copy(entryId = loan)))
        val top = dao.topProductsBetween(MONEY_DAY - 1, MONEY_DAY + 1, 10)
        assertEquals(listOf(7.0, 2.0, 1.0), top.map { it.qty })
        assertEquals(listOf("Demo Oil 1L" to "bag", "Demo Oil 1L" to "carton"), top.filter { it.name.startsWith("Demo Oil") }.map { it.name to it.unit })
    }
}
