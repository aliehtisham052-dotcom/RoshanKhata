package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudMoments.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where Hudhud comes by himself, and how often ([HudhudMoments], 31 Dec 2026). */
class HudhudMomentsTest {
    private fun comes(p: Place, on: Boolean = true, less: Boolean = false, last: Long = 0L) = HudhudMoments.comes(p, on, less, TODAY, last)

    @Test fun `each place has its own act`() = assertEquals(
        mapOf(
            Place.EMPTY to HudhudActing.Act.SHOW, Place.CLEARED to HudhudActing.Act.JOY, Place.MORNING to HudhudActing.Act.SALAAM,
            Place.GUIDE to HudhudActing.Act.SHOW, Place.DUE to HudhudActing.Act.WARN, Place.BACKUP to HudhudActing.Act.NOD, Place.HELP to HudhudActing.Act.SIT
        ),
        Place.entries.associateWith { it.act }
    )

    @Test fun `he comes to every place when he is wanted, and to none when he is not`() {
        for (p in Place.entries) {
            assertTrue(p.name, comes(p))
            assertFalse(p.name, comes(p, on = false))
        }
    }

    @Test fun `asked for less of him, he keeps to the places he is a part of`() =
        assertEquals(setOf(Place.EMPTY, Place.GUIDE, Place.HELP), Place.entries.filter { comes(it, less = true) }.toSet())

    @Test fun `the morning and a day that falls due have him once a day`() {
        assertEquals(setOf(Place.MORNING, Place.DUE), Place.entries.filter { !comes(it, last = TODAY) }.toSet())
        for (p in listOf(Place.MORNING, Place.DUE)) {
            assertTrue(comes(p, last = TODAY - 1))
            // A clock put back is another day too: he is not lost until it catches up.
            assertTrue(comes(p, last = TODAY + 1))
        }
    }

    @Test fun `the day turns at the shop's own midnight, as the rest of the app's does`() {
        val karachi = java.util.TimeZone.getTimeZone("Asia/Karachi")
        val midnight = 20_000L * DayMath.DAY - 5 * 3_600_000L
        assertEquals(19_999L, HudhudMoments.day(midnight - 1, karachi))
        assertEquals(20_000L, HudhudMoments.day(midnight, karachi))
    }

    @Test fun `an account is cleared only when what was owed is exactly nought, and nobody took it back`() {
        assertTrue(HudhudMoments.cleared(150_000L, 0L, undone = false))
        assertTrue(HudhudMoments.cleared(-150_000L, 0L, undone = false))
        assertFalse("still owed", HudhudMoments.cleared(150_000L, 1L, undone = false))
        assertFalse("paid past it", HudhudMoments.cleared(150_000L, -1L, undone = false))
        assertFalse("nothing was owed", HudhudMoments.cleared(0L, 0L, undone = false))
        assertFalse("an entry taken back", HudhudMoments.cleared(150_000L, 0L, undone = true))
    }

    private companion object { const val TODAY = 20_818L }
}
