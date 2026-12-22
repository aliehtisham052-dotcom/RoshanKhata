package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hudhud's movements stay small and calm (22 Dec 2026, BC-1593). The seven tests that stood here held the three perches and the arcs between
 * them; he has one perch now and never flies across, so what they measured is gone.
 */
class HudhudMotionTest {

    @Test fun breathStaysWithin1_8Percent() {
        for (every in listOf(HudhudMotion.REST_EVERY_MS, HudhudMotion.SPEAK_EVERY_MS)) {
            var most = 1f
            for (t in 0L..30_000L step 20) {
                val s = HudhudMotion.breathScale(t, every)
                assertTrue("$s at $t", s in 1f..1.0181f)
                most = maxOf(most, s)
            }
            assertEquals(1.018f, most, 0.0005f)
            // Still between breaths, and a new breath starts from where the last one ended.
            assertEquals(1f, HudhudMotion.breathScale(HudhudMotion.BREATH_MS + 100, every), 0f)
            assertEquals(1f, HudhudMotion.breathScale(every, every), 0.0001f)
        }
        assertEquals("a clock set back moves nothing", 1f, HudhudMotion.breathScale(-500), 0f)
    }

    @Test fun swayStaysWithin1_5Degrees() {
        assertEquals("upright when it starts", 0f, HudhudMotion.swayDegrees(0), 0f)
        for (t in 0L..20_000L step 20) assertTrue(HudhudMotion.swayDegrees(t) in -1.501f..1.501f)
    }

    @Test fun leanFollowsTheVoiceAndStopsAtSixDegrees() {
        assertEquals(0f, HudhudMotion.leanDegrees(0f), 0f)
        assertEquals(6f, HudhudMotion.leanDegrees(1f), 0f)
        assertEquals(6f, HudhudMotion.leanDegrees(9f), 0f)
        assertEquals(0f, HudhudMotion.leanDegrees(-1f), 0f)
    }

    @Test
    fun noActLongerThan2000msAndNoneRisesAboveItsLimit() {
        for (act in HudhudMotion.Act.values()) {
            assertTrue("$act lasts ${act.millis}", act.millis <= HudhudMotion.MAX_ACT_MS)
            for (t in 0..act.millis) {
                val p = HudhudMotion.at(act, t)
                assertTrue("$act at $t rises ${p.riseDp}", p.riseDp in 0f..HudhudMotion.MAX_RISE_DP)
                assertTrue("$act at $t goes aside ${p.xDp}", kotlin.math.abs(p.xDp) <= 12f)
                assertTrue("$act at $t turns ${p.turn}", kotlin.math.abs(p.turn) <= 8f)
            }
        }
    }

    @Test
    fun everyActStartsAndEndsOnHisPerchWithoutAJump() {
        for (act in HudhudMotion.Act.values()) {
            var last = HudhudMotion.at(act, 0L)
            assertEquals(HudhudMotion.Place(0f, 0f, 0f, 1f, null), last)
            assertEquals(last, HudhudMotion.at(act, act.millis))
            assertEquals(last, HudhudMotion.at(act, act.millis + 500L))
            for (t in 16..act.millis + 16 step 16) {
                val p = HudhudMotion.at(act, t)
                assertTrue("$act jumps at $t", kotlin.math.abs(p.riseDp - last.riseDp) < 6f && kotlin.math.abs(p.xDp - last.xDp) < 6f)
                last = p
            }
        }
    }

    @Test
    fun askedToFlyHeBeatsHisWingsInHisPlace() {
        val seen = (0..HudhudMotion.Act.FLAP.millis step 16).map { HudhudMotion.at(HudhudMotion.Act.FLAP, it) }
        assertTrue(seen.all { it.xDp == 0f })
        assertTrue("wings up and down", seen.map { it.wingsUp }.toSet().containsAll(listOf(true, false)))
    }
}
