package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Hudhud on a walk: he goes there and back, looking where he goes, evenly, each picture the whole of him. */
class HudhudGaitTest {
    private val pack = HudhudFigureTest.pack

    @Test fun `he goes there and back and ends in his place`() {
        for (reach in listOf(60f, 110f, 180f)) for (heading in listOf(1, -1)) {
            val way = HudhudGait.way(pack, reach)
            assertEquals(0f, HudhudGait.there(way, 0f, heading).x, 0.01f)
            assertEquals(heading * reach, HudhudGait.there(way, way.ms + 100f, heading).x, 0.5f)
            assertEquals(0f, HudhudGait.there(way, HudhudGait.whole(way), heading).x, 0.5f)
            var ms = 0f; var before = 0f
            while (ms < HudhudGait.whole(way)) {
                val p = HudhudGait.there(way, ms, heading)
                assertTrue("${p.picture} is not in the pack", pack.piece(p.picture) != null)
                assertTrue("a jump at $ms: $before to ${p.x}", abs(p.x - before) < 6f)
                assertEquals(if (ms < way.ms + HudhudGait.PAUSE_MS) heading else -heading, p.heading)
                assertEquals("the picture he needs is the first that is asked for", p.picture, HudhudGait.soon(way, ms)[0])
                before = p.x; ms += 16f
            }
        }
    }

    @Test fun `he begins and ends as he stands, and a foot does not slide far`() {
        val way = HudhudGait.way(pack, 180f)
        assertEquals("wTurn00", way.pictures.first()); assertEquals("wTurn00", way.pictures.last())
        // the rounds are as many as come nearest: what is made good is a small part of the way
        val own = pack.walkX[HUNDREDTH] / way.gone[pack.turnFrames + pack.joinFrames + HUNDREDTH]
        assertTrue("$own", own in 0.75f..1.33f)
    }

    private companion object { const val HUNDREDTH = 9 }
}
