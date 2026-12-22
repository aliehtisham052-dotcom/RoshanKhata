package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.PartyWhen
import java.util.TimeZone

/**
 * The register's period, asked again each time the screen comes back (22 Dec 2026, BC-1870). "This month" was the first of the
 * month to the minute the screen opened, so a sale made on the counter meanwhile was not in it. A named period is worked
 * out afresh and runs to the end of today; the owner's own two days stay as he picked them.
 *
 * Plain Kotlin (no Android type), so it is tested on the computer (RegisterRangeRefreshTest).
 */
object RegisterWindow {

    /** The named periods the register offers, by the word it is kept under when the screen is rebuilt. */
    enum class Kind { TODAY, YESTERDAY, WEEK, MONTH, CUSTOM }

    /** From and to, both included; [from] and [to] are the owner's own days, used only for [Kind.CUSTOM]. */
    fun of(kind: Kind, from: Long, to: Long, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): LongRange {
        val today = PartyWhen.TODAY.window(now, tz)!!
        return when (kind) {
            Kind.TODAY -> today
            Kind.YESTERDAY -> PartyWhen.YESTERDAY.window(now, tz)!!
            Kind.WEEK -> PartyWhen.THIS_WEEK.window(now, tz)!!.first..today.last
            Kind.MONTH -> PartyWhen.THIS_MONTH.window(now, tz)!!.first..today.last
            Kind.CUSTOM -> from..to
        }
    }
}
