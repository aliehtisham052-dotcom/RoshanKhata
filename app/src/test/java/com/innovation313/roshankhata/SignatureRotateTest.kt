package com.innovation313.roshankhata

import android.content.DialogInterface
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.ui.SignaturePad
import com.innovation313.roshankhata.ui.SignatureSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** RK-168 (22 Dec 2026): a turn dropped the customer's strokes, the cross threw them away, and on its side the pad was a sliver. */
@RunWith(AndroidJUnit4::class)
class SignatureRotateTest {

    private var saved: Bitmap? = null

    private fun open(): Pair<AppCompatActivity, android.app.Dialog> {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(R.style.Theme_RoshanKhata)
        val a = controller.setup().get()
        SignatureSheet.show(a, SignatureSheet.About("Kamran", true, 500.0, 0L)) { saved = it }
        shadowOf(Looper.getMainLooper()).idle()
        return a to ShadowDialog.getLatestDialog()
    }

    private fun sign(pad: SignaturePad) {
        for ((what, x) in listOf(MotionEvent.ACTION_DOWN to 20f, MotionEvent.ACTION_MOVE to 60f, MotionEvent.ACTION_UP to 90f))
            pad.dispatchTouchEvent(MotionEvent.obtain(0L, 10L, what, x, 40f, 0))
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun `the screen is held while the pad is open and let go after`() {
        val (a, d) = open()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_LOCKED, a.requestedOrientation)
        d.findViewById<View>(R.id.btnSigClose).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse("an empty pad closes at once", d.isShowing)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, a.requestedOrientation)
    }

    @Test fun `leaving with ink asks, and only Discard lets it go`() {
        val (_, d) = open()
        val pad = d.findViewById<SignaturePad>(R.id.sigPad)
        sign(pad)
        assertTrue(pad.hasInk)
        d.findViewById<View>(R.id.btnSigCancel).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        val ask = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue("the pad waits", d.isShowing)
        ask.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(d.isShowing)
        assertNull("nothing was saved", saved)
    }

    @Config(qualifiers = "w640dp-h360dp-land")
    @Test fun `on its side the pad stands beside what is signed for`() {
        val (_, d) = open()
        val summary = d.findViewById<View>(R.id.sigSummary)
        val card = d.findViewById<View>(R.id.sigPadCard)
        assertTrue("one row", summary.parent.parent === card.parent)
        assertEquals(View.GONE, d.findViewById<View>(R.id.tvSigHint).visibility)
    }
}
