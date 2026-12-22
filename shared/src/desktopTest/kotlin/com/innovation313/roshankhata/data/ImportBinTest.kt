package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A product file names one that is in the bin: it comes back with what the file says (H2-16, 22 Dec 2026). */
class ImportBinTest {

    @Test
    fun `it comes back, once`() = moneyBook { dao, _ ->
        val id = dao.product("Demo Oil", 80.0)
        dao.updateProduct(dao.productById(id)!!.copy(isDeleted = true, deletedAt = 5, note = "kept"))
        val plan = ProductCsv.plan(ProductCsv.parse("name,price\nDemo Oil,120\n"), dao.productsOnce())
        assertEquals(1 to 0, dao.importProducts(plan))
        val back = dao.productsOnce().single()
        assertEquals(listOf<Any?>(id, 120.0, 80.0, "kept"), listOf(back.id, back.salePrice, back.costPrice, back.note))
    }
}
