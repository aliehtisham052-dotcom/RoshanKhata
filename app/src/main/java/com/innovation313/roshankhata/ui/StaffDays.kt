package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.Payroll

/**
 * Which month and which day Staff & salary may show, mark and pay on (22 Dec 2026, RK-175, RK-184, RK-185). Attendance
 * is a record of days that have come: Next stops at this month and a mark stops at today. A payment is filed on the
 * day it was handed over, never on one ahead. Plain Kotlin, so the rule is tested without a screen.
 */
object StaffDays {

    /** The month to open on: the one kept over a rotation, never one that has not come; else this month. */
    fun shown(kept: Long?, now: Long): Long = kept?.coerceAtMost(now) ?: now

    /** Whether a month after the one holding [shown] has come. */
    fun hasNext(shown: Long, now: Long): Boolean = Payroll.monthRange(shown).first < Payroll.monthRange(now).first

    /** The last moment that may be marked in the month [from, to): today, or the month's own end once it is over. */
    fun lastMarkable(from: Long, to: Long, now: Long): Long = minOf(now, to - 1).coerceAtLeast(from)

    /** When a payment was handed over: the day the owner picked, never one ahead of now; now when he picked none. */
    fun paidAt(picked: Long?, now: Long): Long = picked?.coerceAtMost(now) ?: now
}
