package com.innovation313.roshankhata.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** A regular's days are the shop's days (H3-12, 22 Dec 2026): in UTC a visit at 2 in the morning fell on the day before. */
class BuyingHabitLocalDaysTest {

    @Test
    fun `three visits on three local days`() = moneyBook { dao, _ ->
        val c = dao.party("Kamran Test")
        val five = 5L * 3_600_000
        val midnight = Math.floorDiv(MONEY_DAY + five, DayMath.DAY) * DayMath.DAY - five // 00:00 at +05:00
        // 02:00 on day 0, 10:00 on day 1 and 02:00 on day 2: in UTC the days are -1, 1 and 1.
        for (h in listOf(2L, 24L + 10, 48L + 2)) dao.gave(c, 10.0, midnight + h * 3_600_000)
        assertEquals(3, dao.buyingHabits(zoneOffset = five).single().days)
        assertEquals("two days in UTC are not a habit", 0, dao.buyingHabits(zoneOffset = 0L).size)
    }
}
