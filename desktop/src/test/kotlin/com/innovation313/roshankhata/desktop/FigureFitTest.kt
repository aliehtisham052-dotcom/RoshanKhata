package com.innovation313.roshankhata.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RK-226: a figure cut at its end reads as a smaller one. The table amounts step down to fit instead. */
class FigureFitTest {

    @Test
    fun `the largest size that fits is taken, the smallest when none does`() {
        assertEquals(0, firstThatFits(listOf(110, 95, 87, 80), 120))
        assertEquals(1, firstThatFits(listOf(130, 112, 103, 94), 120))
        assertEquals(3, firstThatFits(listOf(180, 160, 150, 140), 120))
    }

    @Test
    fun `the three tables' amounts are MoneyText`() {
        for (name in listOf("CashbookPane.kt", "ChequesPane.kt", "CashFlowPane.kt")) assertTrue(name, paneSource(name).contains("MoneyText("))
        assertFalse(Regex("""Modifier\.width\(120\.dp\),\s*\n\s*color""").containsMatchIn(paneSource("CashbookPane.kt")))
    }

    @Test
    fun `nothing that is read is faded`() {
        for (name in listOf("RecordsPanes.kt", "CashFlowPane.kt", "ChequesPane.kt")) assertFalse(name, paneSource(name).contains(".alpha(if"))
    }

    @Test
    fun `rows of pills scroll instead of running off the dialog`() {
        for (name in listOf("CashbookPane.kt", "CashEditDialog.kt", "InventoryPane.kt", "RecordsPanes.kt")) {
            val s = paneSource(name)
            Regex("""PaymentMethod\.ALL\.forEach|AdjustReason\.DAMAGE, AdjustReason\.EXPIRED""").findAll(s).forEach { m ->
                assertTrue("$name: ${m.value}", s.substring(0, m.range.first).lines().takeLast(3).any { it.contains("PillRow(") })
            }
        }
    }
}
