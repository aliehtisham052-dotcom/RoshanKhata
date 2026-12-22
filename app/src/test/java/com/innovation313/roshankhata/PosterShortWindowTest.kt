package com.innovation313.roshankhata

import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** RK-169 (22 Dec 2026): on a phone on its side the picture and the bar left no room for the design's own choices. */
@RunWith(AndroidJUnit4::class)
class PosterShortWindowTest {

    private fun previewScrolls(): Boolean {
        var scrolls = false
        ActivityScenario.launch(PosterActivity::class.java).use { s ->
            s.onActivity { a ->
                val inside = a.findViewById<ViewGroup>(R.id.posterScroll).getChildAt(0) as ViewGroup
                scrolls = inside.indexOfChild(a.findViewById<View>(R.id.previewHost)) == 0
            }
        }
        return scrolls
    }

    @Config(qualifiers = "w640dp-h360dp-land")
    @Test fun `in a short window the picture scrolls with the choices`() = assertEquals(true, previewScrolls())

    @Config(qualifiers = "w360dp-h740dp-port")
    @Test fun `in a tall one it stays above them`() = assertEquals(false, previewScrolls())
}
