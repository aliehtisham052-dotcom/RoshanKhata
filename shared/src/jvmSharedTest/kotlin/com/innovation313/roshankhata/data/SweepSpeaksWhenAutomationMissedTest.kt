package com.innovation313.roshankhata.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** H3-06, H3-20 (22 Dec 2026): a phone asleep through the automation's hours still hears of its cheques, from the sweep. */
class SweepSpeaksWhenAutomationMissedTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val day = 20_000L * 86_400_000L
    private fun at(hour: Int) = day + hour * 3_600_000L

    private class Fixed(private val on: Boolean, private val said: Long?) : Automations.Settings {
        override fun isOn(kind: Automations.Kind) = on
        override fun hour(kind: Automations.Kind) = 9
        override fun lastSaid(kind: Automations.Kind) = said
        override fun setSaid(kind: Automations.Kind, stamp: Long) = Unit
    }

    private fun speaks(hour: Int, on: Boolean = true, said: Long? = null, canSpeak: Boolean = true) =
        SweepRule.automationSpeaks(Automations.Kind.CHEQUES, Fixed(on, said), at(hour), canSpeak, utc)

    @Test fun `the sweep is quiet while the automation can still say it, or has`() {
        assertTrue(speaks(6))
        assertTrue(speaks(21))
        assertTrue(speaks(23, said = Automations.stamp(Automations.Kind.CHEQUES, at(23), utc)))
    }

    @Test fun `the sweep speaks when the hours passed unsaid, the switch is off or the channel is blocked`() {
        assertFalse(speaks(22))
        assertFalse("yesterday's saying is not today's", speaks(23, said = Automations.stamp(Automations.Kind.CHEQUES, day - 1, utc)))
        assertFalse(speaks(10, on = false))
        assertFalse(speaks(10, canSpeak = false))
    }
}
