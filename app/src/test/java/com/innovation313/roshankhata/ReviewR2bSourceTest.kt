package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules of review R2b (24 Dec 2026) that only the phone's wiring can break. */
class ReviewR2bSourceTest {

    private fun code(name: String) = PhoneSource.kotlin(name)

    @Test fun `out of stock leaves out what was never traded`() =
        assertTrue(code("ProductsActivity.kt").contains("allStock.count { !it.isUntouched && (it.onHand ?: 1.0) <= 0.0 }"))

    @Test fun `what is due is asked again at each return`() {
        val s = code("ChequesActivity.kt")
        assertTrue(s.contains("dueAsOf.flatMapLatest { dao.observeDueCheques(it) }"))
        assertTrue(PhoneSource.body(s, "onStart").contains("dueAsOf.value = System.currentTimeMillis()"))
    }

    @Test fun `Home's total is a dash until it is read, and again for another shop`() {
        val s = code("MainActivity.kt")
        assertTrue(PhoneSource.body(s, "renderBalance").contains("} else if (!totalsRead) {\n            tvNetBalance.text = \"\\u2013\""))
        val read = PhoneSource.body(s, "observeTotals")
        assertTrue(read.contains("totalsRead = false\n            renderBalance()"))
        assertTrue(read.indexOf("totalsRead = true") > read.indexOf("observePartiesWithBalance().collectLatest"))
    }

    @Test fun `a contact stands under the letter the list is in order by`() =
        assertTrue(code("ui/ContactAdapter.kt").contains("firstOrNull { it.isLetterOrDigit() }?.takeIf { it.isLetter() } ?: return \"#\""))

    @Test fun `a price that cannot be read is said, not saved as no price`() {
        val refused = PhoneSource.body(code("ui/ProductDetailsDialog.kt"), "refused")
        for (box in listOf("etSalePrice", "etCreditPrice", "etCostPrice", "etLowStock", "etPackPrice")) assertTrue(box, refused.substringAfter("for (box in listOf(").substringBefore(")").contains(box))
        assertTrue(refused.contains("Digits.parse(typed(box)) == null"))
    }

    @Test fun `what a pasted order leaves out is shown`() =
        assertTrue(PhoneSource.body(code("InvoiceEditorActivity.kt"), "loadFromPaste").contains("R.string.order_paste_left_out"))
}
