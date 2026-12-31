package com.innovation313.roshankhata

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.innovation313.roshankhata.ui.HudhudFeet
import com.innovation313.roshankhata.ui.HudhudPuppetView
import com.innovation313.roshankhata.ui.HudhudSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** BC-2954: the feet [HudhudFeet] gives are where he is drawn with them on a real phone, so a new drawing cannot leave him in the air. */
@RunWith(AndroidJUnit4::class)
class HudhudFeetOnDeviceTest {
    @Test fun theFeetAreWhereHeIsDrawnWithThem() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val home = Intent(instrumentation.targetContext, MainActivity::class.java).putExtra(MainActivity.EXTRA_UNLOCKED, true)
        ActivityScenario.launch<Activity>(home).use { scenario ->
            // He stands there at once: his flight in is not what is looked at here.
            HudhudSheet.arrived = true
            var him: HudhudPuppetView? = null
            scenario.onActivity { a -> him = HudhudSheet.open(a, speak = false)?.findViewById(R.id.hudPuppet) }
            val side = HudhudFeet.DRAWING.toInt()
            val picture = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            fun sole(f: HudhudFeet.Foot): Int? = (side - 1 downTo 0).firstOrNull { y -> (f.left.toInt()..f.right.toInt()).any { x -> picture.getPixel(x, y) ushr 24 > 60 } }
            // His parts are read off the main thread, and he greets first: his feet stay where they are through it.
            val end = SystemClock.uptimeMillis() + 10_000
            while (sole(HudhudFeet.BOTH[0]) == null && SystemClock.uptimeMillis() < end) {
                SystemClock.sleep(200)
                instrumentation.runOnMainSync {
                    val v = him!!
                    picture.eraseColor(0)
                    val c = Canvas(picture)
                    c.scale(side.toFloat() / v.width, side.toFloat() / v.height)
                    v.draw(c)
                }
            }
            for (f in HudhudFeet.BOTH) {
                val at = sole(f)
                assertTrue("he was not drawn", at != null)
                assertEquals("the foot at ${f.middle}", f.sole, at!!.toFloat(), 4f)
            }
            instrumentation.runOnMainSync { HudhudSheet.current()?.dismiss() }
        }
    }
}
