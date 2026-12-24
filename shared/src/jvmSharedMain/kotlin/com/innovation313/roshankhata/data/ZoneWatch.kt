package com.innovation313.roshankhata.data

import java.util.TimeZone

/**
 * Whether this device's time zone is still the one the book's days were written in (H3-11, the owner's yes 22 Dec 2026). A
 * day is kept as its local midnight, so a phone taken to Riyadh, or a computer left on another country's zone, shows
 * 25 December as the 24th. Due days follow the device since 24 Dec ([DueDays]) and attendance since 22 Dec ([PlainDay]);
 * the date on a bill or an invoice stands with a khata entry's time and does not, so the owner is still told. In Pakistan, on a clock set right, this never speaks.
 *
 * Plain Kotlin, for the phone's Home and the computer's. The platform keeps one word for the open shop on this device (the
 * zone it was last used in, [Check.keep]) and shows [Check.change] until the owner puts the clock right or says it is.
 */
object ZoneWatch {

    /** What to do with the zone: [keep] to store it now (null: leave what is stored), [change] to tell the owner. */
    class Check(val keep: String?, val change: Change?)

    /** "Karachi (GMT+5)" and "Riyadh (GMT+3)": what the days were written in, and what the device is set to. */
    data class Change(val expected: String, val now: String)

    /**
     * [stored]: the zone this device last used the book in, null when never kept. Then the shop's own [country] is asked,
     * where it has one clock: a new computer is often left on the zone it was sold with. Two zones that read the same time
     * now (Karachi and Tashkent) are no change: no day moves.
     */
    fun check(stored: String?, country: ShopCountry, now: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Check {
        val before = known(stored) ?: known(ZONES[country]) ?: return Check(tz.id, null)
        return if (before.getOffset(now) == tz.getOffset(now)) Check(tz.id.takeIf { it != stored }, null)
        else Check(null, Change(label(before, now), label(tz, now)))
    }

    /** The zone's town and its distance from Greenwich at [now]: "Karachi (GMT+5)", "Kolkata (GMT+5:30)". */
    fun label(tz: TimeZone, now: Long): String {
        val minutes = tz.getOffset(now) / 60_000
        val abs = kotlin.math.abs(minutes)
        val offset = "GMT" + (if (minutes < 0) "-" else "+") + abs / 60 + (if (abs % 60 == 0) "" else ":%02d".format(java.util.Locale.ROOT, abs % 60))
        val town = tz.id.substringAfterLast('/').replace('_', ' ')
        return if ('/' in tz.id && !tz.id.startsWith("Etc/")) "$town ($offset)" else offset
    }

    /** A zone id Java knows; TimeZone answers GMT for one it does not, which would be a false alarm. */
    private fun known(id: String?): TimeZone? =
        id?.takeIf { it.isNotBlank() }?.let { TimeZone.getTimeZone(it) }?.takeIf { it.id == id }

    /** The countries with one clock for the whole land; the others (the USA, Indonesia) are asked nothing on a first use. */
    private val ZONES = mapOf(
        ShopCountry.PAKISTAN to "Asia/Karachi", ShopCountry.INDIA to "Asia/Kolkata", ShopCountry.BANGLADESH to "Asia/Dhaka",
        ShopCountry.SAUDI_ARABIA to "Asia/Riyadh", ShopCountry.UAE to "Asia/Dubai", ShopCountry.QATAR to "Asia/Qatar",
        ShopCountry.OMAN to "Asia/Muscat", ShopCountry.KUWAIT to "Asia/Kuwait", ShopCountry.BAHRAIN to "Asia/Bahrain",
        ShopCountry.AFGHANISTAN to "Asia/Kabul", ShopCountry.NEPAL to "Asia/Kathmandu", ShopCountry.IRAN to "Asia/Tehran"
    )
}
