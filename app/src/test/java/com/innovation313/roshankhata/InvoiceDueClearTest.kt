package com.innovation313.roshankhata

import android.app.DatePickerDialog
import android.content.DialogInterface
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.InvoiceFormRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog

/** RK-165, P4-10 (22 Dec 2026): a due date once picked could not be taken off, and one before the bill was accepted. */
@RunWith(AndroidJUnit4::class)
class InvoiceDueClearTest {
    private val day = 24L * 60 * 60 * 1000

    @Test fun `a day before the bill is refused, the same day is not`() {
        val bill = java.util.Calendar.getInstance().apply { clear(); set(2026, 0, 10, 15, 0) }.timeInMillis
        val sameMorning = java.util.Calendar.getInstance().apply { clear(); set(2026, 0, 10) }.timeInMillis
        assertFalse(InvoiceFormRules.dueBeforeBill(null, bill))
        assertFalse(InvoiceFormRules.dueBeforeBill(sameMorning, bill))
        assertFalse(InvoiceFormRules.dueBeforeBill(bill + 5 * day, bill))
        assertTrue(InvoiceFormRules.dueBeforeBill(sameMorning - 1, bill))
    }

    @Test fun `the picker's third button takes the date off`() {
        InvoiceEditorRig.open().use { scenario ->
            scenario.onActivity { a ->
                val none = InvoiceEditorRig.text(a, R.id.btnInvoiceDueDate)
                InvoiceEditorRig.tap(a, R.id.btnInvoiceDueDate)
                (ShadowDialog.getLatestDialog() as DatePickerDialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
                InvoiceEditorRig.settle()
                assertNotEquals("a date is set", none, InvoiceEditorRig.text(a, R.id.btnInvoiceDueDate))
                InvoiceEditorRig.tap(a, R.id.btnInvoiceDueDate)
                (ShadowDialog.getLatestDialog() as DatePickerDialog).getButton(DialogInterface.BUTTON_NEUTRAL).performClick()
                InvoiceEditorRig.settle()
                assertEquals(none, InvoiceEditorRig.text(a, R.id.btnInvoiceDueDate))
            }
        }
    }
}
