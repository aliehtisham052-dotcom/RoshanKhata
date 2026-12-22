package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A product import that cannot be written says so; leaving the screen does not cancel it (22 Dec 2026, G-14). */
class ProductImportFailTest {
    @Test fun `the import runs on AppScope and says a refusal`() {
        val s = PhoneSources.code(PhoneSources.kt("ProductsActivity.kt"))
        val at = s.indexOf("dao.importProducts(plan)")
        assertTrue(at > 0)
        assertTrue(s.lastIndexOf("AppScope.launch", at) > s.lastIndexOf("lifecycleScope.launch", at))
        assertTrue(s.substring(at - 40, at).contains("runCatching"))
        assertTrue(s.substring(at, at + 700).contains("R.string.save_failed_not_saved"))
    }
}
