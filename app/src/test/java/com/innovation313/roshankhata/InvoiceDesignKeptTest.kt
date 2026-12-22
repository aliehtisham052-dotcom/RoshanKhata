package com.innovation313.roshankhata

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.viewpager2.widget.ViewPager2
import com.innovation313.roshankhata.data.Invoice
import com.innovation313.roshankhata.data.InvoiceItem
import com.innovation313.roshankhata.data.KhataDatabase
import com.innovation313.roshankhata.data.get
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** RK-165, P4-08 (22 Dec 2026): an invoice in design 7, edited and saved before its pictures were drawn, became design 1. */
@RunWith(AndroidJUnit4::class)
class InvoiceDesignKeptTest {

    @Test fun `an edited invoice saved at once keeps its design`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dao = KhataDatabase.get(context).khataDao()
        val id = runBlocking {
            dao.saveInvoiceWithItems(
                Invoice(customerName = "Hina", templateId = 7),
                listOf(InvoiceItem(invoiceId = 0, itemName = "Urea", quantity = 2.0, unit = "bag", rate = 4500.0))
            )
        }
        val intent = Intent(context, InvoiceEditorActivity::class.java).putExtra(InvoiceEditorActivity.EXTRA_INVOICE_ID, id)
        ActivityScenario.launch<InvoiceEditorActivity>(intent).use { scenario ->
            scenario.onActivity { a ->
                repeat(500) { if (InvoiceEditorRig.values(a).isEmpty()) { InvoiceEditorRig.settle(); Thread.sleep(10) } }
                InvoiceEditorRig.settle()
                InvoiceEditorRig.tap(a, R.id.btnNext)
                InvoiceEditorRig.pause()
                a.findViewById<android.view.View>(R.id.btnNext).performClick()
                assertEquals("the pager stands on design 7", 6, a.findViewById<ViewPager2>(R.id.vpTemplates).currentItem)
                InvoiceEditorRig.pause()
                a.findViewById<android.view.View>(R.id.btnNext).performClick()
                repeat(500) { if (!a.isFinishing) { InvoiceEditorRig.settle(); Thread.sleep(10) } }
                assertTrue("saved and closed", a.isFinishing)
            }
        }
        assertEquals(7, runBlocking { dao.getInvoice(id) }!!.templateId)
    }
}
