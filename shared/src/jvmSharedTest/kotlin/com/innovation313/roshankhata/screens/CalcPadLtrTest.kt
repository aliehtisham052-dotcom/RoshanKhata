package com.innovation313.roshankhata.screens

import com.innovation313.roshankhata.data.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-215, RK-020: the pad keeps a calculator's order in every language, and money settles to the shop's own coin. */
class CalcPadLtrTest {
    private val pad = SharedScreenSource.all.getValue("CalcBox.kt").let { SharedScreenSource.between(it, "fun CalcPadDialog(", "private fun padKeyWord") }

    @Test
    fun theKeysRunLeftToRightAndTheButtonsDoNot() {
        val ltr = SharedScreenSource.between(pad, "LocalLayoutDirection provides LayoutDirection.Ltr", "TextButton(onDismiss)")
        assertTrue(ltr.contains("PadKey(") && ltr.contains("calcLine(text, kind)"))
        assertFalse(ltr.contains("W.cancel"))
        assertTrue("two lines for the sentence, always", pad.contains("minLines = 2, maxLines = 2"))
        assertTrue(pad.contains("verticalScroll("))
    }

    @Test
    fun moneySettlesToTheShopsCoin() {
        val before = Currency.symbol
        try {
            Currency.symbol = "KWD"
            assertEquals("0.125", CalcText.settled("1/8", CalcKind.MONEY))
            Currency.symbol = "Rs"
            assertEquals("0.13", CalcText.settled("1/8", CalcKind.MONEY))
        } finally { Currency.symbol = before }
    }
}
