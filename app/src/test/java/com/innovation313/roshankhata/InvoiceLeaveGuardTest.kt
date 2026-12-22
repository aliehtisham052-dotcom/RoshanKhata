package com.innovation313.roshankhata

import android.content.DialogInterface
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog

/** RK-165, P4-09 (22 Dec 2026): the arrow closed the invoice from any step and threw everything typed away. */
@RunWith(AndroidJUnit4::class)
class InvoiceLeaveGuardTest {

    @Test fun `an untouched invoice closes at once`() {
        InvoiceEditorRig.open().use { s -> s.onActivity { a -> a.onSupportNavigateUp(); assertTrue(a.isFinishing) } }
    }

    @Test fun `the arrow goes back a step, then asks, and only Discard closes`() {
        InvoiceEditorRig.open().use { s ->
            s.onActivity { a ->
                InvoiceEditorRig.toItems(a)
                a.onSupportNavigateUp()
                assertTrue("back on the customer", InvoiceEditorRig.shown(a, R.id.stepCustomer))
                a.onSupportNavigateUp()
                InvoiceEditorRig.settle()
                assertFalse("it asks", a.isFinishing)
                val ask = ShadowDialog.getLatestDialog() as AlertDialog
                ask.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
                InvoiceEditorRig.settle()
                assertFalse(a.isFinishing)
                assertTrue(a.findViewById<EditText>(R.id.etInvoiceCustomer).text.toString() == "Kamran")
                a.onBackPressedDispatcher.onBackPressed()
                InvoiceEditorRig.settle()
                (ShadowDialog.getLatestDialog() as AlertDialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
                InvoiceEditorRig.settle()
                assertTrue("Discard closes it", a.isFinishing)
            }
        }
    }
}
