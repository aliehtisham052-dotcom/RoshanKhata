package com.innovation313.roshankhata

import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.ui.ChoiceSheet
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController

/** RK-201: a tap either does something or says why not. */
@RunWith(AndroidJUnit4::class)
class SilentTapTest {

    private fun host(): ActivityController<AppCompatActivity> {
        val c = Robolectric.buildActivity(AppCompatActivity::class.java)
        c.get().setTheme(R.style.Theme_RoshanKhata)
        return c.setup()
    }

    private val two = listOf(ChoiceSheet.person("Kamran"), ChoiceSheet.person("Hina"))

    @Test fun `the deciding button waits for a choice`() {
        val sheet = ChoiceSheet.show(host().get(), "Which one stays?", two, confirm = "Next") {}
        shadowOf(Looper.getMainLooper()).idle()
        val root = sheet.window!!.decorView
        val next = root.findViewById<View>(R.id.btnChoicePrimary)
        assertFalse(next.isEnabled)
        root.findViewById<LinearLayout>(R.id.choiceList).getChildAt(1).performClick()
        assertTrue(next.isEnabled)
    }

    @Test fun `an heir with no name keeps the box open, a busy screen and an unread code are said`() {
        val src = BatchSource.code("WarisActivity.kt")
        val add = BatchSource.body(src, "addHeir")
        assertTrue(add.contains(".setPositiveButton(R.string.ok, null)") && add.contains("box.error ="))
        assertTrue(BatchSource.body(src, "act").substringAfter("if (busy)").substringBefore("}").contains("R.string.waris_working"))
        assertTrue(BatchSource.body(src, "showOwnerCode").contains("R.string.waris_code_unreadable"))
        assertTrue(BatchSource.body(src, "showHeirCode").contains("R.string.waris_code_unreadable"))
    }

}
