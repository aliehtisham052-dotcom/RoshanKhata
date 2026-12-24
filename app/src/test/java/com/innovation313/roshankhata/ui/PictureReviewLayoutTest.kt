package com.innovation313.roshankhata.ui

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** What the 420 pictures showed (23 Dec 2026): a step cut through its words, uneven buttons, dots that touched the words. */
@RunWith(AndroidJUnit4::class)
class PictureReviewLayoutTest {

    private fun context(scale: Float): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        return app.createConfigurationContext(Configuration(app.resources.configuration).apply { fontScale = scale })
    }

    @Test
    fun `the restore list stops at a step's top, never inside one`() {
        val tops = listOf(8, 70, 132, 194)
        assertEquals("all of it fits", 0, RestoreSteps.stopAt(tops, 260, 0))
        assertEquals("the first step from which the note shows", 132, RestoreSteps.stopAt(tops, 260, 75))
        assertEquals("a note taller than what is left: from its own first line", 260, RestoreSteps.stopAt(tops, 260, 230))
    }

    private fun line(c: Context): LinearLayout = LinearLayout(c).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        for (words in listOf("Close", "Day report of the whole shop with every method"))
            addView(Button(c).apply { text = words }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        measure(View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
    }

    @Test
    fun `buttons that share a line are equally tall at larger text`() {
        val row = line(context(1.5f))
        TextFit.relax(row)
        row.measure(View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        assertEquals(row.getChildAt(1).measuredHeight, row.getChildAt(0).measuredHeight)
    }

    @Test
    fun `at the normal size the line is left as designed`() {
        val row = line(context(1.0f))
        TextFit.relax(row)
        assertEquals(LinearLayout.LayoutParams.WRAP_CONTENT, row.getChildAt(0).layoutParams.height)
    }

    @Test
    fun `the step's words keep their distance from the dots on their own side`() {
        val c = context(1.0f)
        val dots = LinearLayout(c)
        val words = TextView(c).apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
        StepDots.show(dots, words, 2)
        assertTrue((words.layoutParams as LinearLayout.LayoutParams).marginStart > 0)
    }

    @Test
    fun `someone with no entry yet is not counted as settled`() {
        val source = java.io.File("src/main/java/com/innovation313/roshankhata/KhataActivity.kt").readText()
        assertTrue(source.contains("p.isSettled -> settled++"))
        val new = com.innovation313.roshankhata.data.PartyWithBalance(1L, "Hina Test", null, true, null, 0.0)
        assertTrue(!new.isSettled && new.copy(lastActivity = 5L).isSettled && !new.copy(balance = 5.0, lastActivity = 5L).isSettled)
    }

    @Test
    fun `every floating add button has its plus and rests while the list is read`() {
        val code = java.io.File("src/main/java/com/innovation313/roshankhata")
        for ((screen, fab) in mapOf("bills" to "fabAddBill", "plans" to "fabAddPlan", "invoices" to "fabAddInvoice", "khata" to "fabAddParty", "cheques" to "fabAddCheque", "cashbook" to "fabAddCash", "products" to "fabAddProduct")) {
            val button = java.io.File("src/main/res/layout/activity_$screen.xml").readText().substringAfter("@+id/$fab\"").substringBefore("/>")
            assertTrue(screen, button.contains("@drawable/ic_add_plain"))
            val activity = java.io.File(code, screen.replaceFirstChar { it.uppercase() } + "Activity.kt").readText()
            assertTrue(screen, activity.contains("FabRest.on(this, R.id.$fab, "))
        }
    }
}
