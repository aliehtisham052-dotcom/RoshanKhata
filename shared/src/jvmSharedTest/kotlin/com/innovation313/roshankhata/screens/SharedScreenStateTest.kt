package com.innovation313.roshankhata.screens

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-126: what is typed or chosen on a shared screen outlives a turned phone. */
class SharedScreenStateTest {
    private fun saved(file: String, vararg names: String) = names.forEach { n ->
        assertTrue("$file $n", Regex("""va[lr] $n (by|=) rememberSaveable""").containsMatchIn(SharedScreenSource.all.getValue(file)))
    }

    @Test
    fun theSmallChoicesAreKept() {
        saved("ShiftScreen.kt", "chosen", "floatText", "countedText", "reason", "typedFor")
        saved("SalesReportScreen.kt", "period", "custom", "view")
        saved("AgingScreen.kt", "owedToMe")
        saved("CounterSaleScreen.kt", "ownStep", "grid")
        saved("OrdersScreen.kt", "handedOver")
    }

    @Test
    fun receivedGoodsAreKeptAsAnOrderIs() =
        assertTrue(SharedScreenSource.all.getValue("OrdersScreen.kt").contains("else goods.snapshot() }.collect { keep.write(it) }"))
}
