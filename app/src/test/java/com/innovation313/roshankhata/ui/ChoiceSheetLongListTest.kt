package com.innovation313.roshankhata.ui

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.innovation313.roshankhata.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/**
 * The ANR audit of 2 Dec 2026, C1: the one chooser inflated a card per choice on the main thread, and the Khata
 * microphone's "which customer?" offers the whole book — 10,000 cards on a wholesaler's book before the sheet showed,
 * and every tap walked them all. A long list is now a RecyclerView that makes only the cards in sight; a short one is
 * the plain column it always was. Invented names and numbers (0300 000000x).
 */
@RunWith(AndroidJUnit4::class)
class ChoiceSheetLongListTest {

    private fun host(): AppCompatActivity {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(R.style.Theme_RoshanKhata)
        return controller.setup().get()
    }

    private fun options(n: Int) = List(n) { i -> ChoiceSheet.person("Test Customer ${i + 1}", "0300000000${i % 10}") }

    /** How many views in [root] carry [id]. */
    private fun count(root: View, id: Int): Int {
        var n = if (root.id == id) 1 else 0
        if (root is ViewGroup) for (i in 0 until root.childCount) n += count(root.getChildAt(i), id)
        return n
    }

    private fun recyclerIn(root: View): RecyclerView? {
        if (root is RecyclerView) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) recyclerIn(root.getChildAt(i))?.let { return it }
        return null
    }

    /** A layout pass at a 360 x 640 dp phone's size, whether or not the test's window has run one. */
    private fun layOut(root: View) {
        val density = root.resources.displayMetrics.density
        val w = (360 * density).toInt()
        val h = (640 * density).toInt()
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
    }

    @Test fun `ten thousand choices make only the cards in sight, and a tap still picks its own`() {
        val activity = host()
        var picked = -1
        val sheet = ChoiceSheet.show(activity, "Which customer?", options(10_000)) { picked = it }
        shadowOf(Looper.getMainLooper()).idle()
        val root = sheet.window!!.decorView
        layOut(root)

        val list = recyclerIn(root)
        assertNotNull("a long list is a RecyclerView", list)
        assertEquals(10_000, list!!.adapter!!.itemCount)
        val cards = count(root, R.id.tvChoiceRowTitle)
        assertTrue("cards made for 10,000 choices: $cards", cards in 1..50)

        list.getChildAt(0).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        assertEquals("the first card is choice 0", 0, picked)
    }

    @Test fun `a short list is the plain column, one card per choice`() {
        val activity = host()
        val n = ChoiceSheet.ROWS_AT_ONCE
        val sheet = ChoiceSheet.show(activity, "Which customer?", options(n)) {}
        shadowOf(Looper.getMainLooper()).idle()
        val root = sheet.window!!.decorView
        assertNull("no RecyclerView for $n choices", recyclerIn(root))
        assertEquals(n, root.findViewById<LinearLayout>(R.id.choiceList).childCount)
    }

    @Test fun `a long list with a confirm button brings the marked choice and decides by the button`() {
        val activity = host()
        var picked = -1
        val sheet = ChoiceSheet.show(activity, "Which customer survives?", options(500), selected = 0, confirm = "Next") { picked = it }
        shadowOf(Looper.getMainLooper()).idle()
        val root = sheet.window!!.decorView
        layOut(root)
        val list = recyclerIn(root)!!
        assertTrue("cards made for 500 choices", count(root, R.id.tvChoiceRowTitle) in 1..50)
        // The first card wears the tick; nothing is decided by a tap alone.
        assertEquals(View.VISIBLE, list.getChildAt(0).findViewById<View>(R.id.choiceTick).visibility)
        list.getChildAt(1).performClick()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(400))
        assertEquals("a tap only marks", -1, picked)
        root.findViewById<View>(R.id.btnChoicePrimary).performClick()
        assertEquals("the button decides the marked card", 1, picked)
    }
}
