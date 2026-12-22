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

    @Test fun `each witness is said in words`() {
        val src = BatchSource.code("SealsActivity.kt")
        val words = BatchSource.body(src, "witnessWords")
        for (w in listOf("seal_answered", "seal_waiting", "seal_gave_up")) assertTrue(w, words.contains("R.string.$w"))
        assertTrue(src.contains("contentDescription = witnessWords(row, now)"))
    }

}
