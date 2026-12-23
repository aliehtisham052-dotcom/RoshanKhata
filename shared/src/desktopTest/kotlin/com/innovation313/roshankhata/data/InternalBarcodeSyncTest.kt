package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shop's own labels on two computers of one shop (H7-10, 23 Dec 2026): the code comes from the product, not from the row's number. */
class InternalBarcodeSyncTest {

    private suspend fun KhataDao.label(id: Long): String = assignInternalBarcodes(listOf(id)).single().barcode!!

    @Test fun `two devices never give two products one code, and one product gets one code on both`() = moneyBook { a, _ ->
        moneyBook { b, _ ->
            val urea = a.product("Urea"); val dap = b.product("DAP")
            assertEquals("the same row number on both", urea, dap)
            assertNotEquals(a.label(urea), b.label(dap))
            // The same product, come to the other computer under another row number.
            b.insertProduct(a.productById(urea)!!.copy(id = 0, barcode = null))
            val there = b.productsOnce().single { it.name == "Urea" }
            assertNotEquals(urea, there.id)
            assertEquals(a.productById(urea)!!.barcode, b.label(there.id))
        }
    }

    @Test fun `a code already on another product is passed over for the next, and an old label stays`() = moneyBook { dao, _ ->
        val zinc = dao.product("Zinc")
        val first = Barcodes.internalEan13(dao.productById(zinc)!!.uid!!)
        val old = dao.product("Sulphur")
        dao.updateProduct(dao.productById(old)!!.copy(barcode = first))
        val given = dao.label(zinc)
        assertEquals("never left without one", Barcodes.internalEan13(dao.productById(zinc)!!.uid!!, 1), given)
        assertEquals(first, dao.label(old))
        val noUid = dao.insertProduct(Product(name = "Potash", nameKey = "potash", normalisedName = "potash", uid = null))
        assertTrue(Barcodes.isValidEan(dao.label(noUid)))
    }

    @Test fun `no own code is read as a scale's label or carried to another shop`() {
        for (i in 1..2_000) {
            val code = Barcodes.internalEan13("product-$i")
            assertTrue(code, Barcodes.isValidEan(code) && StockTransfer.isOwnLabel(code))
            assertNull(code, ScaleCode.read(code, ScaleCode.rule(null, null)))
        }
    }
}
