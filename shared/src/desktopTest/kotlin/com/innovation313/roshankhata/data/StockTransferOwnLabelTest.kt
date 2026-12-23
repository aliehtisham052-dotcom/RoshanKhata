package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Goods sent to the owner's other shop land on the same goods there (H4-02, 22 Dec 2026). Both shops printed their own labels, made
 * from each book's own row numbers, so DAP here and Urea there carry one code. */
class StockTransferOwnLabelTest {

    private suspend fun shop(dao: KhataDao, vararg names: String) = names.associateWith { dao.product(it) }.also { dao.assignInternalBarcodes(it.values.toList()) }

    @Test
    fun `a label the shop printed itself is not a match`() = moneyBook { a, _ ->
        moneyBook { b, _ ->
            val here = shop(a, "DAP", "Urea")
            val there = shop(b, "Urea", "DAP")
            // Labels printed before 23 Dec 2026 were made from the row's number (BC-2523); they stay in books and on shelves.
            a.updateProduct(a.productById(here.getValue("DAP"))!!.copy(barcode = "2000000000015"))
            b.updateProduct(b.productById(there.getValue("Urea"))!!.copy(barcode = "2000000000015"))
            assertEquals("one code, two goods", a.productById(here.getValue("DAP"))!!.barcode, b.productById(there.getValue("Urea"))!!.barcode)
            StockTransfer.send(a, b, listOf(StockTransfer.Line(a.productById(here.getValue("DAP"))!!, 10.0)), "A", "B")
            assertEquals(listOf(there.getValue("DAP") to 10.0), b.allAdjustmentsForBackup().map { it.productId to it.quantity })
            assertEquals(listOf(here.getValue("DAP") to -10.0), a.allAdjustmentsForBackup().map { it.productId to it.quantity })
        }
    }

    @Test
    fun `a company's code still matches first, and a new product does not bring our label`() = moneyBook { a, _ ->
        moneyBook { b, _ ->
            val named = a.product("Demo Oil").also { a.updateProduct(a.productById(it)!!.copy(barcode = "8961234567890")) }
            val same = b.product("Oil, other name").also { b.updateProduct(b.productById(it)!!.copy(barcode = "8961234567890")) }
            val fresh = shop(a, "Only Here").values.single()
            assertEquals(same, b.productsForTransfer(listOf(a.productById(named)!!)).single())
            assertNull(b.productById(b.productsForTransfer(listOf(a.productById(fresh)!!)).single())!!.barcode)
        }
    }
}
