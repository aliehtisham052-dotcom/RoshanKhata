package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** A big shelf is searched and put in order off the main thread (23 Dec 2026, BC-3157). */
class ProductsOffMainTest {
    private fun body(name: String) = PhoneSources.body(PhoneSources.kt("ProductsActivity.kt"), name)

    @Test fun `the search filters on the newest asking's own thread`() {
        val s = body("show")
        assertTrue(s.indexOf("searching.show(") in 0 until s.indexOf("ProductFind.matches("))
    }

    @Test fun `the list, the count and the adjust list are sorted on Default`() {
        for (name in listOf("refresh", "countStock", "adjustStock")) assertTrue(name, body(name).contains("withContext(Dispatchers.Default)"))
    }
}
