package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** BC-3109 (R2a-12): "Urea" removed from the list and sold by name: tied to the removed row, it showed in no stock. Invented. */
class RemovedProductNotTiedTest {
    @Test fun `a removed product is no product of that name, and adding it brings it back`() = moneyBook { dao, _ ->
        val bag = dao.product("Demo Bag")
        assertEquals(bag, dao.liveProductByName("  demo   BAG ")?.id)
        dao.updateProduct(dao.productById(bag)!!.copy(isDeleted = true))
        assertNull(dao.liveProductByName("Demo Bag"))
        assertEquals("the old row again, not a second one", bag, dao.findOrCreateProduct("Demo Bag").id)
        assertEquals(bag, dao.liveProductByName("Demo Bag")?.id)
        assertNull(dao.liveProductByName("")); assertNull(dao.liveProductByName("Demo Ba"))
    }
}
