package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.TimeZone

/** What the phone's daily sweep leaves to the hourly automations (22 Dec 2026, audit H3-06). */
object SweepRule {
    /** How long from [now] to the next 09:30: a phone set up at 23:00 swept at midnight, every night from then on (H3-10). */
    fun firstDelay(now: Long, tz: TimeZone = TimeZone.getDefault()): Long {
        val c = Calendar.getInstance(tz).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 30); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
        }
        return c.timeInMillis - now
    }

    /** From 22:00 to 08:00 the sweep's notices come without a sound: they wait in the shade for the morning. */
    fun quiet(now: Long, tz: TimeZone = TimeZone.getDefault()): Boolean {
        val hour = Calendar.getInstance(tz).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return hour >= Automations.QUIET_FROM || hour < 8
    }

    /**
     * Whether the automation [kind] says it today, so the sweep keeps quiet: it has already, or its hours are not over
     * yet ([Automations.lastHour]). A phone asleep all through them used to hear neither: the sweep was silent whenever
     * the switch was on. [canSpeak] false (its channel is blocked) is the same as off.
     */
    fun automationSpeaks(
        kind: Automations.Kind, settings: Automations.Settings, now: Long, canSpeak: Boolean = true, tz: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!canSpeak || !settings.isOn(kind)) return false
        if (settings.lastSaid(kind) == Automations.stamp(kind, now, tz)) return true
        val hour = Calendar.getInstance(tz).apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        return hour < Automations.lastHour(settings.hour(kind).coerceIn(0, 23))
    }
}
