package com.innovation313.roshankhata.data

import java.util.Calendar
import java.util.TimeZone

/** What the phone's daily sweep leaves to the hourly automations (22 Dec 2026, audit H3-06). */
object SweepRule {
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
