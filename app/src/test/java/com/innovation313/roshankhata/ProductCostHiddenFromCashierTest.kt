package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A cashier does not see what the shop paid, and his save leaves it as it was (22 Dec 2026, C-03). */
class ProductCostHiddenFromCashierTest {
    @Test fun `the cost box is filled only for who may see reports`() {
        val form = PhoneSources.code(PhoneSources.kt("ui/ProductDetailsDialog.kt"))
        assertTrue(form.contains("Access.Permission.REPORTS"))
        assertTrue(form.contains("if (maySeeCost) setText(product.costPrice"))
        assertTrue(form.contains("R.string.cost_owner_only"))
        assertTrue("a form put back after a rebuild clears it too", form.contains("if (!maySeeCost) etCostPrice.setText(\"\")"))
    }

    @Test fun `a save by a cashier keeps the cost`() {
        assertTrue(PhoneSources.kt("ui/ProductDetailsDialog.kt").contains("costPrice = if (maySeeCost) Digits.parse(typed(etCostPrice)) else product.costPrice"))
    }

    @Test fun `the stock value asks for reports`() {
        assertTrue(Regex("4 -> com\\.innovation313\\.roshankhata\\.data\\.Access\\.Permission\\.REPORTS").containsMatchIn(PhoneSources.kt("ProductsActivity.kt")))
    }
}
