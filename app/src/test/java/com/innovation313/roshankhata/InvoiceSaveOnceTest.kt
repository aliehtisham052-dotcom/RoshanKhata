package com.innovation313.roshankhata

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.InvoiceFormRules
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.get
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** RK-090 (22 Dec 2026): a double tap on Save wrote two invoices, and one on Next saved it with the design never seen. */
@RunWith(AndroidJUnit4::class)
class InvoiceSaveOnceTest {

    @Test
    fun `only a tap right after the step changed is the second half of a double tap`() {
        assertTrue(InvoiceFormRules.tapTooSoon(now = 1_100, stepShownAt = 1_000))
        assertFalse(InvoiceFormRules.tapTooSoon(now = 1_500, stepShownAt = 1_000))
        assertFalse("a screen just opened takes its first tap", InvoiceFormRules.tapTooSoon(now = 900_000, stepShownAt = 0))
        assertFalse("nor is it swallowed on a clock that has just started", InvoiceFormRules.tapTooSoon(now = 100, stepShownAt = 0))
    }

    @Test
    fun `Next twice stops at the design, and Save twice writes one document`() {
        InvoiceEditorRig.open().use { scenario ->
            var before = 0
            scenario.onActivity { a ->
                before = runBlocking { KhataDatabase.get(a).khataDao().docCount("INVOICE") }
                InvoiceEditorRig.toItems(a)
                InvoiceEditorRig.type(InvoiceEditorRig.rowsOf(a).getChildAt(0), "Urea", "2", "bag", "4500")
                InvoiceEditorRig.pause()
                a.findViewById<android.view.View>(R.id.btnNext).performClick()
                a.findViewById<android.view.View>(R.id.btnNext).performClick()
                assertTrue("the design is on show", InvoiceEditorRig.shown(a, R.id.stepDesign))
                assertFalse("and nothing was saved", a.isFinishing)
                InvoiceEditorRig.pause()
                a.findViewById<android.view.View>(R.id.btnNext).performClick()
                a.findViewById<android.view.View>(R.id.btnNext).performClick()
                repeat(500) { if (!a.isFinishing) { InvoiceEditorRig.settle(); Thread.sleep(10) } }
                assertTrue("saved and closed", a.isFinishing)
                assertEquals(before + 1, runBlocking { KhataDatabase.get(a).khataDao().docCount("INVOICE") })
            }
        }
    }
}
