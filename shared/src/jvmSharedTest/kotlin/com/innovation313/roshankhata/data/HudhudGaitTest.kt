package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** His walk (28 Dec 2026): the legs take turns, a foot on the ground does not slide, he faces the way he goes and ends where he began. */
class HudhudGaitTest {

    @Test fun `he goes there looking there and comes back looking back and ends in his place`() {
        for (reach in listOf(150f, -150f, 900f)) {
            val way = if (reach < 0f) -1 else 1
            val whole = HudhudGait.whole(reach)
            val there = HudhudGait.leg(reach) + HudhudGait.PAUSE_MS / 2f
            assertEquals(way, HudhudGait.at(there / 2f, reach).heading)
            assertEquals(way * minOf(abs(reach), HudhudGait.MOST), HudhudGait.at(there, reach).x, 0.1f)
            assertEquals(-way, HudhudGait.at(whole - 300f, reach).heading)
            assertEquals(0f, HudhudGait.at(whole, reach).x, 0.1f)
        }
    }

    @Test fun `a foot on the ground stays where it was put and one foot is always down`() {
        val reach = 180f
        var before = HudhudGait.at(400f, reach)
        var ms = 410f
        while (ms < HudhudGait.leg(reach) - 300f) {
            val now = HudhudGait.at(ms, reach)
            val down = listOf(before.near to now.near, before.far to now.far)
                .filter { (a, b) -> a.ankleY >= HudhudGait.NEAR.ankleY - 2.5f && b.ankleY >= a.ankleY && b.ankleX < a.ankleX }
            for ((a, b) in down) if (b.toes == 0f && a.toes == 0f) assertEquals("slides at $ms", a.ankleX + before.x, b.ankleX + now.x, 0.3f)
            val nearUp = HudhudGait.NEAR.ankleY - now.near.ankleY
            val farUp = HudhudGait.FAR.ankleY - now.far.ankleY
            assertTrue("both feet in the air at $ms", nearUp < 0.1f || farUp < 0.1f)
            before = now
            ms += 10f
        }
    }

    @Test fun `standing at the far end both legs are as he is drawn`() {
        val p = HudhudGait.at(HudhudGait.leg(180f) + 100f, 180f)
        assertEquals(HudhudGait.NEAR.ankleX, p.near.ankleX, 0.01f)
        assertEquals(HudhudGait.FAR.ankleX, p.far.ankleX, 0.01f)
        assertEquals(0f, p.dip, 0.01f)
    }
}
