package com.innovation313.roshankhata.desktop

import com.innovation313.roshankhata.data.Access
import com.innovation313.roshankhata.data.Product
import com.innovation313.roshankhata.data.ProductCsv
import com.innovation313.roshankhata.data.ProductName
import com.innovation313.roshankhata.data.Role
import com.innovation313.roshankhata.data.Staff
import com.innovation313.roshankhata.words.W
import com.innovation313.roshankhata.words.desktopWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** RK-257, RK-035: which price changed is written by its name, and a cashier neither sees the cost nor wipes it. */
class ProductPriceAuditTest {

    private val words = desktopWords(Locale.ENGLISH)
    private val urea = Product(name = "Urea", nameKey = ProductName.key("Urea"), normalisedName = ProductName.normalised("Urea"), salePrice = 100.0, creditPrice = 120.0, costPrice = 90.0)

    @Test
    fun `a changed cost is named, old to new, and the prices that stayed are not`() {
        val said = priceChanges(urea, urea.copy(costPrice = 95.0), words)
        assertEquals(1, said.size)
        assertTrue(said[0], said[0].startsWith(words.text(W.product_cost_hint)) && said[0].contains("90") && said[0].contains("95"))
    }

    @Test
    fun `one price set or cleared says which one it is`() {
        assertTrue(priceChanges(urea.copy(creditPrice = null), urea, words).single().startsWith(words.text(W.credit_price_hint) + " –"))
        assertTrue(priceChanges(urea, urea.copy(salePrice = null), words).single().endsWith("→ –"))
        assertEquals(2, priceChanges(urea, urea.copy(packPrice = 1_150.0, taxRate = 5.0), words).size)
        assertEquals(emptyList<String>(), priceChanges(urea, urea.copy(name = "Urea 50 kg"), words))
    }

    @Test
    fun `a cashier's form holds no cost and saves the one there was`() {
        val s = paneSource("ProductEdit.kt")
        assertTrue(s.contains("costPrice = if (seesCost) typed(cost)?.let { Calc.evalPad(it) } else product.costPrice"))
        assertTrue(s.contains("mutableStateOf(product.costPrice?.takeIf { seesCost }"))
        assertFalse("the whole old row is never written back (RK-053)", s.contains("dao.updateProduct("))
        for (page in listOf("RecordsPanes.kt", "RateListPane.kt")) {
            val p = paneSource(page)
            assertTrue("$page: Edit asks as Add asks (RK-266), and hands on whose PIN it was",
                p.contains("Gates.needBy(com.innovation313.roshankhata.data.Access.Permission.EDIT_BOOK) { by -> editingBy = by; editing = p }"))
            assertTrue(page, p.contains("ProductEditDialog(dao, it, editingBy)"))
        }
        assertTrue(s.contains("dao.editProduct(product, updated, allowedBy = allowedBy, prices = "))
    }

    /** BC-2580: the rule the phone's form keeps too. */
    @Test
    fun `the PIN that opened a product opens its price boxes, and nothing else does for a cashier`() {
        try {
            assertTrue("the owner", mayPriceProduct(null))
            Access.signIn(Staff(id = 3, name = "Test Manager", role = Role.MANAGER, monthlySalary = 0.0))
            assertTrue("a manager", mayPriceProduct(null))
            Access.signIn(Staff(id = 7, name = "Test Cashier", role = Role.CASHIER, monthlySalary = 0.0))
            assertFalse("a cashier alone", mayPriceProduct(null))
            assertFalse("no name is no PIN", mayPriceProduct(" "))
            assertTrue("a cashier, the product opened by a PIN", mayPriceProduct("Test Manager"))
        } finally {
            Access.signOut()
        }
        val s = paneSource("ProductEdit.kt")
        assertTrue(s.contains("val mayPrice = mayPriceProduct(allowedBy)"))
        assertEquals("cash, credit, cost, pack price, tax, wholesale, dealer", 7, Regex("enabled = mayPrice,").findAll(s).count())
        assertTrue("what it cost stays hidden, PIN or not", s.contains("if (!seesCost) Outlined(word(W.cost_owner_only)"))
        assertTrue("the price's row names whose PIN", s.contains("set.joinToString(\", \") + com.innovation313.roshankhata.data.Access.allowedNote(allowedBy)"))
        // A new product's form carries its own PIN (R6a-40), never the last edit's.
        assertTrue(paneSource("RecordsPanes.kt").contains("normalisedName = \"\"); editingBy = by"))
    }

    @Test
    fun `an import's question shows the first six rows, what is there now beside what comes`() {
        val rows = (1..8).map { ProductCsv.Row(name = "Item $it", salePrice = it * 10.0) }
        val plan = ProductCsv.plan(rows + ProductCsv.Row(name = "Urea", salePrice = 110.0), listOf(urea))
        val sample = importSample(plan)
        assertEquals(6, sample.size)
        assertEquals(Triple("Urea", 100.0, 110.0), sample[0])
        assertEquals(Triple("Item 1", null, 10.0), sample[1])
    }
}
