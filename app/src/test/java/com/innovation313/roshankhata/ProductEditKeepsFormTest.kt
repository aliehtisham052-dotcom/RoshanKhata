package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A refused correction of a product keeps the form and everything typed (22 Dec 2026, P3-07). */
class ProductEditKeepsFormTest {
    @Test fun `the form closes only once the row is written`() {
        val save = PhoneSources.body(PhoneSources.kt("ui/ProductDetailsDialog.kt"), "saveEdit")
        // -1 of a line that had changed made this always true (23 Dec 2026).
        val written = save.indexOf("dao.editProduct(product, updated, allowedBy = allowedBy)")
        assertTrue(written >= 0 && save.indexOf("dialog.dismiss()") > written)
        assertTrue(save.contains("written -> { dialog.dismiss(); onSaved() }"))
        assertTrue(save.contains("etName.error =") && save.contains("etBarcode.error ="))
    }

    @Test fun `half a pack is said, not dropped`() {
        assertTrue(PhoneSources.body(PhoneSources.kt("ui/ProductDetailsDialog.kt"), "refused").contains("R.string.fill_both_or_clear"))
    }
}
