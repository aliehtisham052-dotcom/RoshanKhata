package com.innovation313.roshankhata.ui

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.chip.Chip
import com.innovation313.roshankhata.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The large-letters rule on every layout the app has (BC-2920, 23 Dec 2026). A Chip is a Button to Android, but it throws when it is
 * given more than one line: at 150% letters the first screen with one closed the app. Only the real screen on CI showed it, so the
 * rule is now run on every layout, at the sizes it speaks.
 */
@RunWith(AndroidJUnit4::class)
class LargeTextEveryLayoutTest {

    private fun themed(scale: Float): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        return ContextThemeWrapper(app.createConfigurationContext(Configuration(app.resources.configuration).apply { fontScale = scale }), R.style.Theme_RoshanKhata)
    }

    private fun chips(v: View): Int = (if (v is Chip) 1 else 0) + if (v is ViewGroup) (0 until v.childCount).sumOf { chips(v.getChildAt(it)) } else 0

    @Test
    fun `no layout breaks when its letters grow`() {
        val broke = ArrayList<String>()
        var read = 0
        var chips = 0
        for (scale in listOf(1.5f, 2f)) {
            val ctx = themed(scale)
            for (f in R.layout::class.java.fields) {
                // A layout that needs its own screen to be read (a merge, a map) is left out; what is read must bear the rule.
                val v = runCatching { LayoutInflater.from(ctx).inflate(f.getInt(null), FrameLayout(ctx), false) }.getOrNull() ?: continue
                read++
                chips += chips(v)
                runCatching { TextFit.relax(v) }.onFailure { broke += "${f.name} at $scale: $it" }
            }
        }
        assertEquals(emptyList<String>(), broke)
        assertTrue("layouts read: $read", read > 100)
        assertTrue("a layout with a chip was read", chips > 0)
    }

    @Test
    fun `a chip keeps its one line`() {
        val ctx = themed(2f)
        val box = FrameLayout(ctx)
        val chip = Chip(ctx)
        box.addView(chip)
        TextFit.relax(box)
        assertEquals(1, chip.maxLines)
    }
}
