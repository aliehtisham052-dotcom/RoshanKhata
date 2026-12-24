package com.innovation313.roshankhata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-200: a seal's marks and the calculator's signs have words for a screen reader. */
class SymbolsSpokenTest {

    @Test fun `the calculator's signs are named`() {
        for ((id, word) in listOf("btnBack" to "calc_settled_key_delete", "btnDivide" to "cd_divide", "btnMultiply" to "cd_multiply",
            "btnMinus" to "cd_minus", "btnPlus" to "cd_plus", "btnEquals" to "cd_equals"))
            assertEquals(id, "@string/$word", BatchSource.view("activity_calculator", id).getAttribute("android:contentDescription"))
    }

    /** BC-3370 (R5b-03): the pad of every money form has the same signs as the Calculator's page. */
    @Test fun `the amount pad's signs are named too`() {
        for ((id, word) in listOf("calcBackKey" to "calc_settled_key_delete", "calcDivide" to "cd_divide", "calcTimes" to "cd_multiply",
            "calcMinus" to "cd_minus", "calcPlus" to "cd_plus"))
            assertEquals(id, "@string/$word", BatchSource.view("view_calculator", id).getAttribute("android:contentDescription"))
    }

    @Test fun `each witness is said in words`() {
        val src = BatchSource.code("SealsActivity.kt")
        val words = BatchSource.body(src, "witnessWords")
        for (w in listOf("seal_answered", "seal_waiting", "seal_gave_up")) assertTrue(w, words.contains("R.string.$w"))
        assertTrue(src.contains("contentDescription = witnessWords(row, now)"))
    }

}
