package com.innovation313.roshankhata

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * RK-005 (22 Dec 2026): a turn of the phone, night mode or a restored process wrote the last row over every row of a new
 * invoice, because all rows share their boxes' ids and Android keeps a view's text by id. 23,700 became 8,100 and nothing
 * was said. EveryScreenOpensTest recreates this screen but compares no value; this one compares all twelve and the total.
 */
@RunWith(AndroidJUnit4::class)
class InvoiceEditorRecreateTest {

    private val typed = listOf(
        listOf("Urea", "2", "bag", "4500"),
        listOf("DAP", "1", "sack", "12000"),
        listOf("Seed", "3", "kg", "900")
    )

    @Test
    fun `three different rows come back as they were typed, and so does the total`() {
        InvoiceEditorRig.open().use { scenario ->
            var before = ""
            scenario.onActivity { a ->
                InvoiceEditorRig.toItems(a)
                repeat(2) { InvoiceEditorRig.tap(a, R.id.btnAddRow) }
                typed.forEachIndexed { i, r -> InvoiceEditorRig.type(InvoiceEditorRig.rowsOf(a).getChildAt(i), r[0], r[1], r[2], r[3]) }
                before = InvoiceEditorRig.text(a, R.id.tvItemsTotal)
                assertTrue("the total before the turn: $before", before.contains("23,700"))
            }
            // Twice: the second turn saves what the first put back.
            repeat(2) {
                scenario.recreate()
                InvoiceEditorRig.settle()
                scenario.onActivity { a ->
                    assertEquals("the twelve boxes", typed, InvoiceEditorRig.values(a))
                    assertEquals("the total", before, InvoiceEditorRig.text(a, R.id.tvItemsTotal))
                    assertTrue("the items step is still on show", InvoiceEditorRig.shown(a, R.id.stepItems))
                }
            }
        }
    }
}
