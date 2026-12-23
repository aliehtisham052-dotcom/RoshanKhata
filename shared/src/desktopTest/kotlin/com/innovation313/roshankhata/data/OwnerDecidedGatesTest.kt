package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The owner's decision of 22 Dec 2026 (BC-2200): what nobody was asked about on the computer needs a PIN, and leaves a name. */
class OwnerDecidedGatesTest {

    @After fun out() = Access.signOut()

    private fun cashier() = Access.signIn(Staff(id = 7, name = "Test Cashier", role = Role.CASHIER, monthlySalary = 0.0))

    private inline fun refused(what: String, write: () -> Unit) {
        try { write() } catch (e: CounterRefused) { assertEquals(CounterRefused.Why.NOT_ALLOWED, e.why); return }
        fail("$what was written with no PIN")
    }

    private suspend fun rows(dao: KhataDao, vararg actions: String) = dao.auditInOrder().filter { it.action in actions }

    @Test
    fun `a held bill is removed with a PIN and a name, once`() = moneyBook { dao, _ ->
        val held = dao.holdSale(Sale(customerName = "Hina Test", subtotal = 450.0, grandTotal = 450.0, paidTotal = 0.0),
            listOf(SaleItem(saleId = 0, itemName = "Test Item", quantity = 1.0, rate = 450.0)))
        cashier()
        refused("a held bill") { dao.dropHeldSaleAudited(held) }
        assertFalse(dao.getSale(held)!!.isDeleted)
        assertTrue(dao.dropHeldSaleAudited(held, "Test Manager"))
        assertTrue(dao.getSale(held)!!.isDeleted)
        assertFalse("not twice", dao.dropHeldSaleAudited(held, "Test Manager"))
        val row = rows(dao, AuditAction.HELD_DROPPED).single()
        assertEquals("Test Cashier", row.user)
        assertEquals("Hina Test \u00b7 450.00 \u00b7 Test Manager", row.detail)
    }

    @Test
    fun `a product is changed with a PIN and a name, and an unchanged one writes no row`() = moneyBook { dao, _ ->
        val id = dao.product("Test Spray")
        val was = dao.productById(id)!!
        cashier()
        refused("a product") { dao.editProduct(was, was.copy(company = "Test Company")) }
        assertEquals("nothing written", was, dao.productById(id))
        assertTrue(dao.editProduct(was, was, allowedBy = "Test Manager"))
        assertTrue(rows(dao, AuditAction.PRODUCT_EDITED).isEmpty())
        assertTrue(dao.editProduct(was, was.copy(company = "Test Company"), allowedBy = "Test Manager"))
        assertEquals("Test Company", dao.productById(id)!!.company)
        Access.signOut()
        val now = dao.productById(id)!!
        assertTrue("the owner is not asked", dao.editProduct(now, now.copy(name = "Test Spray 1L")))
        assertEquals(listOf("Test Cashier" to "Test Spray \u00b7 Test Manager", null to "Test Spray 1L"),
            rows(dao, AuditAction.PRODUCT_EDITED).map { it.user to it.detail })
        assertTrue(rows(dao, AuditAction.PRODUCT_EDITED).all { it.refTable == "products" && it.refId == id })
    }

    @Test
    fun `a price typed after the PIN is kept, and a new product says whose PIN added it`() = moneyBook { dao, _ ->
        val id = dao.product("Test Spray")
        val was = dao.productById(id)!!
        cashier()
        assertTrue(dao.editProduct(was, was.copy(salePrice = 1_850.0), allowedBy = "Test Manager"))
        assertEquals(1_850.0, dao.productById(id)!!.salePrice!!, 0.0)
        fun fresh(name: String) = Product(name = name, nameKey = ProductName.key(name), normalisedName = ProductName.normalised(name), salePrice = 90.0)
        val made = dao.addProduct(fresh("Test Seed"), "Test Manager") as ProductAdd.Added
        assertEquals("Test Seed \u00b7 Test Manager", rows(dao, AuditAction.PRODUCT_ADDED).single { it.refId == made.id }.detail)
        Access.signOut()
        val own = dao.addProduct(fresh("Test Feed")) as ProductAdd.Added
        assertEquals("the owner's own row as before", "Test Feed", rows(dao, AuditAction.PRODUCT_ADDED).single { it.refId == own.id }.detail)
    }

    @Test
    fun `own barcodes - only the ones given are counted`() = moneyBook { dao, _ ->
        val bare = dao.product("Test Spray"); val coded = dao.product("Test Seed")
        dao.assignInternalBarcodes(listOf(coded))
        cashier()
        refused("barcodes") { dao.assignInternalBarcodesAudited(listOf(bare)) }
        assertNull(dao.productById(bare)!!.barcode)
        assertEquals(2, dao.assignInternalBarcodesAudited(listOf(bare, coded, bare), Access.OWNER).distinctBy { it.id }.size)
        dao.assignInternalBarcodesAudited(listOf(bare, coded), Access.OWNER)
        assertEquals("nothing given, nothing written", "1 \u00b7 owner", rows(dao, AuditAction.BARCODES_GIVEN).single().detail)
    }

    @Test
    fun `an order saved, sent and closed leaves three rows, and a closed one is not sent again`() = moneyBook { dao, _ ->
        val supplier = dao.party("Test Supplier", customer = false)
        val id = dao.saveOrderAudited(PurchaseOrder(partyId = supplier), listOf(PurchaseOrderItem(orderId = 0, itemName = "Test Item", quantity = 3.0)))
        assertTrue(dao.setOrderStatusAudited(id, OrderStatus.SENT))
        assertFalse("already sent", dao.setOrderStatusAudited(id, OrderStatus.SENT))
        assertTrue(dao.setOrderStatusAudited(id, OrderStatus.CLOSED, "Test Manager"))
        assertFalse(dao.setOrderStatusAudited(id, OrderStatus.SENT))
        assertEquals(OrderStatus.CLOSED, dao.getOrder(id)!!.status)
        val number = dao.getOrder(id)!!.orderNumber
        assertEquals(listOf(AuditAction.ORDER_SAVED to number, AuditAction.ORDER_SENT to number, AuditAction.ORDER_CLOSED to "$number \u00b7 Test Manager"),
            dao.auditInOrder().filter { it.refTable == "purchase_orders" }.map { it.action to it.detail })
        try { dao.setOrderStatusAudited(id, OrderStatus.RECEIVED); fail("received has its own write") } catch (e: IllegalArgumentException) { }
    }

    @Test
    fun `a scheme's claim, marked and unmarked`() = moneyBook { dao, _ ->
        val id = dao.saveScheme(Scheme(name = "Test Scheme", startDate = 1_000L, endDate = 2_000L, measure = SchemeMath.BY_VALUE,
            rewardKind = SchemeMath.PERCENT, target1 = 100_000.0, reward1 = 2.0))
        suspend fun now() = dao.allSchemesForBackup().single { it.id == id }
        dao.setSchemeClaimAudited(id, "Test Scheme", 1_500.0, at = 9L)
        assertEquals(1_500.0, now().claimedAmount!!, 0.0)
        dao.setSchemeClaimAudited(id, "Test Scheme", null, allowedBy = "Test Manager")
        assertNull(now().claimedAmount); assertNull(now().claimedAt)
        assertEquals(listOf("Test Scheme \u00b7 1,500.00", "Test Scheme \u00b7 Test Manager"),
            rows(dao, AuditAction.SCHEME_CLAIMED, AuditAction.SCHEME_UNCLAIMED).map { it.detail })
    }

    @Test
    fun `a document's design - with a PIN, only when it changes, never once settled`() = moneyBook { dao, _ ->
        val id = dao.saveInvoiceWithItems(Invoice(customerName = "Hina Test", templateId = 1),
            listOf(InvoiceItem(invoiceId = 0, itemName = "Test Item", quantity = 1.0, rate = 250.0)))
        cashier()
        refused("a design") { dao.setInvoiceTemplateAudited(id, 7) }
        assertFalse("the same one", dao.setInvoiceTemplateAudited(id, 1, "Test Manager"))
        assertTrue(dao.setInvoiceTemplateAudited(id, 7, "Test Manager"))
        Access.signOut()
        dao.cancelDocument(id)
        assertFalse(dao.setInvoiceTemplateAudited(id, 3))
        assertEquals(7, dao.getInvoice(id)!!.templateId)
        assertEquals(dao.getInvoice(id)!!.invoiceNumber + " \u00b7 Test Manager", rows(dao, AuditAction.DOC_DESIGN).single().detail)
    }
}
