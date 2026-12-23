package com.innovation313.roshankhata.desktop

import java.util.Calendar
import java.util.TimeZone

/**
 * One fixed "now" for the picture tests (23 Dec 2026, BC-2642). The proof pictures were drawn from the real clock, so
 * "Backed up Today 12:45 AM" and every entry's time of day changed with the minute a run started, and two runs of the same
 * code differed on every Windows page. The screen_diff tool (scripts/screen_diff.py) can only tell a real change from this
 * noise if the made-up shop is seeded at the same time of day each run.
 *
 * The anchor is 12:00 of the run's own local day (not later than the real clock). A run that starts before noon takes the
 * whole hour it started in instead, so no seeded time lies ahead of the screens' own clock. The date itself is still the
 * run's own: the app reads the real clock in about 290 places, so a date of another day would put every entry in the
 * past. Pictures of two runs on different days differ in the dates they print, nowhere else.
 *
 * ScreenProofKit.kt (the phone's proof tests) holds the same function; ProofClockTest holds this one.
 */
object ProofClock {
    /** [real]'s local day at 12:00, or, before that, the start of [real]'s hour. */
    fun anchor(real: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val c = Calendar.getInstance(zone).apply {
            timeInMillis = real
            set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val hourStart = c.timeInMillis
        c.set(Calendar.HOUR_OF_DAY, 12)
        val noon = c.timeInMillis
        return if (real >= noon) noon else hourStart
    }

    /** Taken once, so a run that crosses an hour still has one clock. */
    val now: Long by lazy { anchor(System.currentTimeMillis()) }
}
