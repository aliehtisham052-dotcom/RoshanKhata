package com.innovation313.roshankhata

import android.content.Context
import android.view.View
import android.widget.Switch
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.data.InvoiceFeatureSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** RK-006 (22 Dec 2026): a turn put the last switch's "off" on all six invoice switches, and their listener saved it. */
@RunWith(AndroidJUnit4::class)
class InvoiceSettingsRecreateTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun saved() = listOf(
        InvoiceFeatureSettings.discountEnabled(context), InvoiceFeatureSettings.taxEnabled(context),
        InvoiceFeatureSettings.extraChargeEnabled(context), InvoiceFeatureSettings.receivedEnabled(context),
        InvoiceFeatureSettings.noteEnabled(context), InvoiceFeatureSettings.dueDateEnabled(context)
    )

    @Test
    fun `one switch off stays the only one off after a turn`() {
        InvoiceFeatureSettings.setDiscountEnabled(context, true)
        InvoiceFeatureSettings.setTaxEnabled(context, true)
        InvoiceFeatureSettings.setExtraChargeEnabled(context, true)
        InvoiceFeatureSettings.setReceivedEnabled(context, true)
        InvoiceFeatureSettings.setNoteEnabled(context, true)
        InvoiceFeatureSettings.setDueDateEnabled(context, false)
        val expected = listOf(true, true, true, true, true, false)
        ActivityScenario.launch(InvoiceSettingsActivity::class.java).use { scenario ->
            scenario.recreate()
            scenario.onActivity { a ->
                val shown = listOf(R.id.rowDiscount, R.id.rowTax, R.id.rowExtraCharge, R.id.rowReceived, R.id.rowNote, R.id.rowDueDate)
                    .map { a.findViewById<View>(it).findViewById<Switch>(R.id.switchFeature).isChecked }
                assertEquals("on the screen", expected, shown)
            }
        }
        assertEquals("saved", expected, saved())
    }
}
