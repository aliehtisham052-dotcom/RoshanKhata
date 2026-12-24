package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rate list's picture holds every digit of its prices (BC-3275). */
class RateListFiguresTest {
    /** Two price columns and a unit, their width in proportion to their size: 674 at 34, in the 576 there is. */
    private val wide = { size: Float -> 674f * size / 34f }

    @Test fun `long prices come down in size until they stand in their room`() {
        val size = RateList.figureSize(34f, 576f, wide)
        assertTrue("$size", size < 34f && wide(size) <= 576f)
        assertTrue("no smaller than it must be", wide(size + 1f) > 576f)
    }

    @Test fun `prices that fit keep their size, and none goes under the least`() {
        assertEquals(34f, RateList.figureSize(34f, 700f, wide), 0f)
        assertEquals(RateList.LEAST, RateList.figureSize(34f, 10f, wide), 0f)
    }
}
