package com.innovation313.roshankhata

import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-181: with no price the Zakat due is a dash with the reason, never "Rs 0". */
class ZakatNoPriceTest {

    @Test fun `the dash comes before the due figure is ever written`() {
        val sum = BatchSource.body(BatchSource.code("ZakatActivity.kt"), "recalculate")
        val none = sum.substringAfter("if (nisab <= 0.0) {").substringBefore("return")
        assertTrue(none.contains("tvZakatDue.text = dash") && none.contains("R.string.nisab_needed_first"))
        assertTrue(sum.indexOf("if (nisab <= 0.0)") < sum.indexOf("Zakat.zakatDue("))
        assertTrue(BatchSource.dp(BatchSource.view("activity_zakat", "tvNisabStatus").getAttribute("android:textSize")) >= 14f)
    }

}
