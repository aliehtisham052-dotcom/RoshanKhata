package com.innovation313.roshankhata

import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.ui.ChoiceSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController

/** RK-202: a sheet goes with its screen, and that is not the owner's "no". */
@RunWith(AndroidJUnit4::class)
class SheetLifeGuardTest {

    private fun host(): ActivityController<AppCompatActivity> {
        val c = Robolectric.buildActivity(AppCompatActivity::class.java)
        c.get().setTheme(R.style.Theme_RoshanKhata)
        return c.setup()
    }

    private val two = listOf(ChoiceSheet.person("Kamran"), ChoiceSheet.person("Hina"))

    @Test fun `every shared sheet is tied to its screen`() {
        for (f in listOf("ChoiceSheet", "SettingSheet", "MoreSheet", "ShopSheet"))
            assertTrue(f, BatchSource.code("ui/$f.kt").contains("DialogLife.bind("))
    }

    @Test fun `the screen's end closes it without calling onCancel`() {
        var cancelled = 0
        val c = host()
        val sheet = ChoiceSheet.show(c.get(), "Which?", two, onCancel = { cancelled++ }) {}
        shadowOf(Looper.getMainLooper()).idle()
        c.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(sheet.isShowing)
        assertEquals(0, cancelled)
    }

    @Test fun `closed by the owner it does`() {
        var cancelled = 0
        val sheet = ChoiceSheet.show(host().get(), "Which?", two, onCancel = { cancelled++ }) {}
        shadowOf(Looper.getMainLooper()).idle()
        sheet.dismiss()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, cancelled)
    }

}
