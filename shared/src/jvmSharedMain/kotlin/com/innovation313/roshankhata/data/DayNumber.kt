package com.innovation313.roshankhata.data

import java.util.Calendar

/**
 * A plain date kept as one number, 20270115 (schema 47): a warranty's last day, the day a job was promised for. It names
 * the same day in every time zone, so a phone in Karachi and a computer in Riyadh never read two ([PlainDay], [DueDays]
 * mend the older columns that keep a moment).
 */
object DayNumber {
    /** The date [millis] falls on here. */
    fun of(millis: Long): Int = Calendar.getInstance().apply { timeInMillis = millis }.let {
        it.get(Calendar.YEAR) * 10_000 + (it.get(Calendar.MONTH) + 1) * 100 + it.get(Calendar.DAY_OF_MONTH)
    }

    /** The first moment of [day] here; null when it is no date at all (a row another device wrote badly). */
    fun millis(day: Int): Long? {
        val (y, m, d) = Triple(day / 10_000, day / 100 % 100, day % 100)
        if (y !in 1970..9999 || m !in 1..12 || d !in 1..31) return null
        val at = DayMath.startOfDay(Calendar.getInstance().apply { clear(); set(y, m - 1, d, 12, 0) }.timeInMillis)
        return at.takeIf { of(it) == day }
    }

    /** How many months after [from] a warranty ending on [till] was given for: the months [plusMonths] was asked for, read back. Null: none, or past [most]. */
    fun monthsTo(from: Int, till: Int, most: Int = 600): Int? =
        if (till <= from) null else (1..most).firstOrNull { m -> (plusMonths(from, m) ?: return null) >= till }

    /** [months] after [day]; the 31st goes to the last day of a shorter month. */
    fun plusMonths(day: Int, months: Int): Int? = millis(day)?.let { at ->
        of(Calendar.getInstance().apply { timeInMillis = at; add(Calendar.MONTH, months) }.timeInMillis)
    }
}
