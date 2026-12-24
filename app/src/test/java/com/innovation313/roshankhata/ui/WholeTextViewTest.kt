package com.innovation313.roshankhata.ui

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import android.view.View.MeasureSpec
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** BC-2563 on the real views: whatever the width and the text size, every line of the text is laid out and none is hidden. */
@RunWith(AndroidJUnit4::class)
class WholeTextViewTest {

    private fun themed(scale: Float): Context {
        val app = ApplicationProvider.getApplicationContext<Context>()
        return ContextThemeWrapper(app.createConfigurationContext(Configuration(app.resources.configuration).apply { fontScale = scale }), R.style.Theme_RoshanKhata)
    }

    private fun laidOut(v: TextView, width: Int) {
        v.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
    }

    private fun assertWhole(what: String, v: TextView, width: Int) {
        laidOut(v, width)
        val l = v.layout
        assertTrue("$what: ${l.lineCount} lines, ${v.maxLines} shown", l.lineCount <= v.maxLines)
        assertEquals(what, v.text.length, l.getLineEnd(l.lineCount - 1))
        for (i in 0 until l.lineCount) {
            assertEquals("$what: no ellipsis", 0, l.getEllipsisCount(i))
            val end = l.getLineEnd(i)
            // A line ends at a space or at the end: never inside a figure.
            assertTrue("$what: parted at $end", end == v.text.length || v.text[end - 1] == ' ')
        }
    }

    @Test
    fun `an amount is whole at every width and size`() {
        for (scale in listOf(0.85f, 1f, 1.5f, 2f)) for (width in listOf(75, 110, 160, 300)) for (a in listOf("Rs 0", "Rs 1,238,067", "Rs 99,99,99,999.99"))
            assertWhole("$a at $scale in $width", WholeTextView(themed(scale)).apply { textSize = 15f; text = a }, width)
    }

    @Test
    fun `the button that says which way money moved keeps both its words`() {
        for (scale in listOf(1f, 1.5f, 2f)) for (width in listOf(138, 158, 300))
            assertWhole("SAYA TERIMA at $scale in $width", WholeButton(themed(scale)).apply { textSize = 14f; text = "SAYA TERIMA" }, width)
    }

    @Test
    fun `where it fits it is the size it was given, and a shorter text grows back`() {
        val v = WholeTextView(themed(1f)).apply { textSize = 15f; text = "Rs 99,99,99,999.99"; layoutParams = android.view.ViewGroup.LayoutParams(-2, -2) }
        val designed = v.textSize
        laidOut(v, 10) // the test paint measures about a pixel a letter
        assertTrue(v.textSize < designed || v.maxLines > 1)
        v.text = "Rs 0"
        laidOut(v, 600)
        assertEquals(designed, v.textSize, 0f)
        assertEquals(1, v.maxLines)
    }
}
