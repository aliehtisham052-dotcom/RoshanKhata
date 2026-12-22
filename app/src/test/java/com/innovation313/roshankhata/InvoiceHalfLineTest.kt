package com.innovation313.roshankhata

import android.widget.EditText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.InvoiceFormRules
import com.innovation313.roshankhata.data.InvoiceFormRules.Missing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** RK-161 (22 Dec 2026): "DAP, 3 bags" with no rate was left out of the invoice without a word. */
@RunWith(AndroidJUnit4::class)
class InvoiceHalfLineTest {

    @Test
    fun `the rule names the box a half-typed line lacks and lets blank and whole lines be`() {
        fun m(name: String, qty: String, unit: String, rate: String, prices: Boolean = true) =
            InvoiceFormRules.missing(name, qty, qty.toDoubleOrNull(), unit, rate, rate.toDoubleOrNull(), prices)
        assertNull(m("", "", "", ""))
        assertNull(m("Urea", "2", "", "4500"))
        assertNull("free goods", m("Bag", "1", "", "0"))
        assertEquals(Missing.RATE, m("DAP", "3", "bag", ""))
        assertEquals(Missing.QUANTITY, m("DAP", "", "", "12000"))
        assertEquals(Missing.QUANTITY, m("DAP", "0", "", "12000"))
        assertEquals(Missing.NAME, m("", "3", "", ""))
        assertEquals("a unit alone is something typed", Missing.NAME, m("", "", "kg", ""))
        assertNull("a challan has no rate to miss", m("DAP", "3", "bag", "", prices = false))
    }

    @Test
    fun `Next stays on the items, marks the empty rate, and goes on once it is filled`() {
        InvoiceEditorRig.open().use { scenario ->
            scenario.onActivity { a ->
                InvoiceEditorRig.toItems(a)
                InvoiceEditorRig.tap(a, R.id.btnAddRow)
                InvoiceEditorRig.type(InvoiceEditorRig.rowsOf(a).getChildAt(0), "Urea", "2", "", "4500")
                val half = InvoiceEditorRig.rowsOf(a).getChildAt(1)
                InvoiceEditorRig.type(half, "DAP", "3", "bag", "")
                InvoiceEditorRig.pause()
                InvoiceEditorRig.tap(a, R.id.btnNext)
                assertTrue(InvoiceEditorRig.shown(a, R.id.stepItems))
                val rate = half.findViewById<EditText>(R.id.etRowRate)
                assertNotNull("the empty box is marked", rate.error)
                rate.setText("12000")
                InvoiceEditorRig.tap(a, R.id.btnNext)
                assertTrue(InvoiceEditorRig.shown(a, R.id.stepDesign))
            }
        }
    }
}
