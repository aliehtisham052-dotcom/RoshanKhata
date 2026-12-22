package com.innovation313.roshankhata

import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** The invoice editor driven by its own ids, for the tests of 22 Dec 2026. Invented names and figures only. */
internal object InvoiceEditorRig {

    fun open(): ActivityScenario<InvoiceEditorActivity> =
        ActivityScenario.launch<InvoiceEditorActivity>(
            Intent(ApplicationProvider.getApplicationContext(), InvoiceEditorActivity::class.java)
        ).also { settle() }

    fun settle() = shadowOf(Looper.getMainLooper()).idle()

    /** Longer than a double tap: the next tap is the owner's own. */
    fun pause() { ShadowSystemClock.advanceBy(Duration.ofSeconds(1)); settle() }

    fun rowsOf(a: InvoiceEditorActivity): LinearLayout = a.findViewById(R.id.itemRowsContainer)

    fun type(row: View, name: String, qty: String, unit: String, rate: String) {
        row.findViewById<EditText>(R.id.etRowName).setText(name)
        row.findViewById<EditText>(R.id.etRowQty).setText(qty)
        row.findViewById<EditText>(R.id.etRowUnit).setText(unit)
        row.findViewById<EditText>(R.id.etRowRate).setText(rate)
    }

    /** Every row's four boxes, in order. */
    fun values(a: InvoiceEditorActivity): List<List<String>> = rowsOf(a).let { box ->
        (0 until box.childCount).map { i ->
            listOf(R.id.etRowName, R.id.etRowQty, R.id.etRowUnit, R.id.etRowRate)
                .map { box.getChildAt(i).findViewById<EditText>(it).text.toString() }
        }
    }

    fun shown(a: InvoiceEditorActivity, id: Int): Boolean = a.findViewById<View>(id).visibility == View.VISIBLE
    fun text(a: InvoiceEditorActivity, id: Int): String = a.findViewById<TextView>(id).text.toString()
    fun tap(a: InvoiceEditorActivity, id: Int) { a.findViewById<View>(id).performClick(); settle() }

    /** Kamran's name written and Next tapped: the items step, and the test stops here if it is not on show. */
    fun toItems(a: InvoiceEditorActivity) {
        a.findViewById<EditText>(R.id.etInvoiceCustomer).setText("Kamran")
        tap(a, R.id.btnNext)
        check(shown(a, R.id.stepItems)) { "Next did not go on to the items" }
    }
}
