package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hudhud's breath (22 Dec 2026, BC-1593); what he does besides it is held by HudhudActingTest. */
class HudhudMotionTest {

    @Test fun aBreathBeginsAndEndsAtNothingAndHeRestsBetween() {
        for (every in listOf(HudhudMotion.REST_EVERY_MS, HudhudMotion.SPEAK_EVERY_MS)) {
            var most = 0f; var last = 0f
            for (t in 0L..30_000L step 20) {
                val s = HudhudMotion.breath(t, every)
                assertTrue("$s at $t", s in 0f..1f)
                assertTrue("a jump at $t", kotlin.math.abs(s - last) < 0.03f)
                most = maxOf(most, s); last = s
            }
            assertEquals(1f, most, 0.001f)
            assertEquals(0f, HudhudMotion.breath(HudhudMotion.BREATH_MS + 100, every), 0f)
            assertEquals(0f, HudhudMotion.breath(every, every), 0.0001f)
        }
        assertEquals("a clock set back moves nothing", 0f, HudhudMotion.breath(-500), 0f)
    }
}
