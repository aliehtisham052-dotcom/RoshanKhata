package com.innovation313.roshankhata.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The first showings are counted to their limit and no further (22 Dec 2026, MOT-09): Home, opened all day, wrote a number at each opening. */
@RunWith(RobolectricTestRunner::class)
class MotionFirstTimesTest {
    @Test fun `counted to the limit, then nothing is written`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val kept = app.getSharedPreferences("motion_counts", Context.MODE_PRIVATE)
        kept.edit().clear().commit()
        assertEquals(listOf(true, true, false, false, false), List(5) { Motion.firstTimes(app, "test_nod", 2) })
        assertEquals(2, kept.getInt("test_nod", -1))
        // Another thing's showings are its own.
        assertEquals(true, Motion.firstTimes(app, "test_other", 1))
    }
}
