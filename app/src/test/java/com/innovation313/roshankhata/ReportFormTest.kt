package com.innovation313.roshankhata

import android.view.View
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** RK-207: the report box has a limit, a label and room to grow, says what is missing, and asks before it is thrown away. */
@RunWith(AndroidJUnit4::class)
class ReportFormTest {

    @Test fun `the box`() {
        val box = BatchSource.view("activity_report_problem", "etDescription")
        assertEquals("4000", box.getAttribute("android:maxLength"))
        assertEquals("wrap_content", box.getAttribute("android:layout_height"))
        assertEquals("160dp", box.getAttribute("android:minHeight"))
        assertTrue(box.getAttribute("android:inputType").contains("textCapSentences"))
        assertTrue(BatchSource.views(BatchSource.layout("activity_report_problem")).any { it.getAttribute("android:labelFor").endsWith("/etDescription") })
    }

    @Test fun `empty is said on the box, and Back asks while there is something to lose`() {
        ActivityScenario.launch(ReportProblemActivity::class.java).use { s ->
            s.onActivity { a ->
                val box = a.findViewById<EditText>(R.id.etDescription)
                a.findViewById<View>(R.id.btnSendReport).performClick()
                assertEquals(a.getString(R.string.report_empty), box.error?.toString())
                box.setText("The total on Hina's page looks wrong")
                a.onBackPressedDispatcher.onBackPressed()
                assertFalse("asked first", a.isFinishing)
                box.setText("")
                a.onBackPressedDispatcher.onBackPressed()
                assertTrue("nothing to lose", a.isFinishing)
            }
        }
    }

}
